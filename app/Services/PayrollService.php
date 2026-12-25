<?php

namespace App\Services;

use App\Models\Attendance;
use App\Models\Payroll;
use App\Models\TransactionItem;
use App\Models\User;
use Carbon\Carbon;
use Illuminate\Support\Collection;

class PayrollService extends BaseService
{
    /**
     * Kolom ringan yang dibutuhkan dari tabel attendances (tanpa menarik kolom foto Base64 / JSON besar).
     *
     * @var array<int, string>
     */
    private const ATTENDANCE_SELECT_COLUMNS = [
        'id',
        'user_id',
        'branch_id',
        'date',
        'late_minutes',
        'clock_in_at',
        'clock_in_on_time',
        'status',
    ];

    /**
     * Calculate payroll data for a single user within a date range.
     * Menggunakan pipeline bulk secara internal agar rumus selalu konsisten (1 sumber kebenaran).
     */
    public function calculateUserPayroll(User $user, string $startDate, string $endDate): array
    {
        $bulk = $this->calculateBulkUserPayrolls(collect([$user]), $startDate, $endDate);

        return $bulk[$user->id];
    }

    /**
     * Hitung data payroll lengkap untuk banyak pegawai sekaligus hanya dalam 4 query terindeks (mengeliminasi ~100+ query N+1).
     *
     * @param  Collection<int, User>  $users
     * @return array<int, array<string, mixed>> Keyed by user_id
     */
    public function calculateBulkUserPayrolls(Collection $users, string $startDate, string $endDate): array
    {
        if ($users->isEmpty()) {
            return [];
        }

        $users->loadMissing('branch');
        $userIds = $users->pluck('id')->all();
        $dateTimeRange = [$startDate . ' 00:00:00', $endDate . ' 23:59:59'];

        // 1. Bulk sum barber commissions (SARGable whereBetween)
        $barberCommissions = TransactionItem::query()
            ->whereIn('barber_id', $userIds)
            ->whereBetween('created_at', $dateTimeRange)
            ->groupBy('barber_id')
            ->selectRaw('barber_id, COALESCE(SUM(commission_amount), 0) as total')
            ->pluck('total', 'barber_id');

        // 2. Bulk sum nail technician commissions (SARGable whereBetween)
        $nailCommissions = TransactionItem::query()
            ->whereIn('nail_technician_id', $userIds)
            ->whereBetween('created_at', $dateTimeRange)
            ->groupBy('nail_technician_id')
            ->selectRaw('nail_technician_id, COALESCE(SUM(nail_commission_amount), 0) as total')
            ->pluck('total', 'nail_technician_id');

        // 3. Bulk load lightweight attendance columns only (0 bytes Base64 photo loaded)
        $attendancesByUser = Attendance::query()
            ->select(self::ATTENDANCE_SELECT_COLUMNS)
            ->whereIn('user_id', $userIds)
            ->whereBetween('date', [$startDate, $endDate])
            ->orderBy('date')
            ->get()
            ->groupBy('user_id');

        // 4. Bulk check existing processed payrolls if full month
        $startCarbon = Carbon::parse($startDate);
        $endCarbon = Carbon::parse($endDate);
        $period = $startCarbon->format('Y-m');

        $isFullMonth = $startCarbon->copy()->startOfMonth()->equalTo($startCarbon)
            && $endCarbon->copy()->endOfMonth()->startOfDay()->equalTo($endCarbon->copy()->startOfDay());

        $existingPayrolls = collect();
        if ($isFullMonth) {
            $existingPayrolls = Payroll::query()
                ->whereIn('user_id', $userIds)
                ->where('period', $period)
                ->get()
                ->keyBy('user_id');
        }

        $results = [];

        foreach ($users as $user) {
            $baseSalary = (float) ($user->monthly_salary ?? 0);
            $barberCommission = (float) ($barberCommissions[$user->id] ?? 0);
            $nailCommission = (float) ($nailCommissions[$user->id] ?? 0);
            $totalCommission = $barberCommission + $nailCommission;

            $deductionData = $this->computeAttendanceDeductionsForUser(
                $user,
                $attendancesByUser->get($user->id, collect())
            );

            $totalDeduction = $deductionData['late_deduction'] + $deductionData['absent_deduction'];
            $netSalary = $baseSalary + $totalCommission - $totalDeduction;

            /** @var Payroll|null $existing */
            $existing = $existingPayrolls->get($user->id);

            $results[$user->id] = [
                'user'                   => $user,
                'period'                 => $period,
                'start_date'             => $startDate,
                'end_date'               => $endDate,
                'base_salary'            => $baseSalary,
                'total_commission'       => $totalCommission,
                // Denda telat
                'late_count'             => $deductionData['late_count'],
                'late_total_minutes'     => $deductionData['late_total_minutes'],
                'late_deduction'         => (float) $deductionData['late_deduction'],
                'late_deduction_items'   => $deductionData['late_deduction_items'],
                // Denda alpha
                'absent_count'           => $deductionData['absent_count'],
                'absent_deduction'       => (float) $deductionData['absent_deduction'],
                'absent_deduction_items' => $deductionData['absent_deduction_items'],
                // Total
                'total_deduction'        => (float) $totalDeduction,
                'net_salary'             => (float) $netSalary,
                'status'                 => $existing ? $existing->status : 'pending',
                'processed_at'           => $existing ? $existing->processed_at : null,
            ];
        }

        return $results;
    }

    /**
     * Generate and save payroll record.
     */
    public function generatePayrollRecord(User $user, string $period): Payroll
    {
        $startDate = Carbon::parse($period)->startOfMonth()->format('Y-m-d');
        $endDate = Carbon::parse($period)->endOfMonth()->format('Y-m-d');

        $data = $this->calculateUserPayroll($user, $startDate, $endDate);

        return Payroll::updateOrCreate(
            ['user_id' => $user->id, 'period' => $period],
            [
                'branch_id'        => $user->branch_id,
                'base_salary'      => $data['base_salary'],
                'total_commission' => $data['total_commission'],
                'total_deduction'  => $data['total_deduction'],
                'net_salary'       => $data['net_salary'],
                'status'           => 'paid',
                'processed_at'     => now(),
                'processed_by'     => auth()->id(),
            ]
        );
    }

    /**
     * Calculate deductions for multiple users efficiently without pulling heavy photo columns.
     */
    public function calculateBulkAttendanceDeductions(Collection $users, string $startDate, string $endDate): array
    {
        if ($users->isEmpty()) {
            return [];
        }

        $users->loadMissing('branch');
        $userIds = $users->pluck('id')->all();
        $results = [];

        $attendancesByUser = Attendance::query()
            ->select(self::ATTENDANCE_SELECT_COLUMNS)
            ->whereIn('user_id', $userIds)
            ->whereBetween('date', [$startDate, $endDate])
            ->get()
            ->groupBy('user_id');

        foreach ($users as $user) {
            $deductionData = $this->computeAttendanceDeductionsForUser(
                $user,
                $attendancesByUser->get($user->id, collect()),
                false
            );

            $results[$user->id] = [
                'late_count'         => $deductionData['late_count'],
                'late_total_minutes' => $deductionData['late_total_minutes'],
                'total_deduction'    => $deductionData['late_deduction'] + $deductionData['absent_deduction'],
            ];
        }

        return $results;
    }

    /**
     * Hitung rincian denda telat dan alpha seorang pegawai dari koleksi Attendance yang sudah dipreload.
     *
     * @param  Collection<int, Attendance>  $userAttendances
     * @return array<string, mixed>
     */
    private function computeAttendanceDeductionsForUser(
        User $user,
        Collection $userAttendances,
        bool $includeItems = true
    ): array {
        $lateDeduction = 0.0;
        $lateCount = 0;
        $lateTotalMinutes = 0;
        $lateDeductionItems = [];

        $absentDeduction = 0.0;
        $absentCount = 0;
        $absentDeductionItems = [];

        if ($user->branch) {
            $branch = $user->branch;
            $applyFrom = $branch->late_penalty_apply_from
                ? Carbon::parse($branch->late_penalty_apply_from)->startOfDay()
                : null;

            $penaltyEnabled = (bool) ($branch->enable_attendance_deduction ?? false);
            $perMinute = $penaltyEnabled ? (float) ($branch->late_penalty_per_minute ?? 0) : 0.0;
            $interval = max(1, (int) ($branch->late_penalty_interval ?? 5));
            $penaltyPerInterval = ($penaltyEnabled && $perMinute <= 0)
                ? (float) ($branch->late_penalty_per_interval ?? 0)
                : 0.0;
            $gracePeriod = (int) ($branch->late_grace_period_minutes ?? 0);

            foreach ($userAttendances as $attendance) {
                if ($attendance->clock_in_on_time !== false || $attendance->clock_in_at === null) {
                    continue;
                }

                if ($applyFrom && Carbon::parse($attendance->date)->startOfDay()->lt($applyFrom)) {
                    continue;
                }

                $minutes = (int) ($attendance->late_minutes ?? 0);

                if ($minutes === 0 && $attendance->clock_in_at && $user->work_start_time) {
                    $scheduledStart = Carbon::parse($attendance->date)
                        ->setTimeFromTimeString($user->work_start_time);
                    $rawLate = (int) $scheduledStart->diffInMinutes($attendance->clock_in_at, false);
                    $minutes = max(0, $rawLate - $gracePeriod);
                } elseif ($minutes === 0) {
                    continue;
                }

                if ($minutes <= 0) {
                    continue;
                }

                if ($perMinute > 0) {
                    $deduction = $minutes * $perMinute;
                    $intervals = $minutes;
                } else {
                    $intervals = (int) floor($minutes / $interval);
                    $deduction = $intervals * $penaltyPerInterval;
                }

                $lateCount++;
                $lateTotalMinutes += $minutes;
                $lateDeduction += $deduction;

                if ($includeItems) {
                    $lateDeductionItems[] = [
                        'date'      => $attendance->date?->format('Y-m-d'),
                        'clock_in'  => $attendance->clock_in_at?->format('H:i'),
                        'minutes'   => $minutes,
                        'intervals' => $perMinute > 0 ? $minutes : $intervals,
                        'deduction' => $deduction,
                        'mode'      => $perMinute > 0 ? 'per_minute' : 'per_interval',
                    ];
                }
            }

            $absentPenaltyEnabled = (bool) ($branch->enable_absent_penalty ?? false);
            $absentPenaltyAmount = $absentPenaltyEnabled
                ? (float) ($branch->absent_penalty_amount ?? 0)
                : 0.0;

            if ($absentPenaltyEnabled && $absentPenaltyAmount > 0) {
                foreach ($userAttendances as $absentRecord) {
                    if ($absentRecord->status !== 'absent' || $absentRecord->clock_in_at !== null) {
                        continue;
                    }

                    if ($applyFrom && Carbon::parse($absentRecord->date)->startOfDay()->lt($applyFrom)) {
                        continue;
                    }

                    $absentCount++;
                    $absentDeduction += $absentPenaltyAmount;

                    if ($includeItems) {
                        $absentDeductionItems[] = [
                            'date'      => Carbon::parse($absentRecord->date)->format('Y-m-d'),
                            'deduction' => $absentPenaltyAmount,
                        ];
                    }
                }
            }
        }

        return [
            'late_count'             => $lateCount,
            'late_total_minutes'     => $lateTotalMinutes,
            'late_deduction'         => $lateDeduction,
            'late_deduction_items'   => $lateDeductionItems,
            'absent_count'           => $absentCount,
            'absent_deduction'       => $absentDeduction,
            'absent_deduction_items' => $absentDeductionItems,
        ];
    }
}
