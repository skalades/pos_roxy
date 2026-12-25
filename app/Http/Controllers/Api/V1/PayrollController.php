<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Attendance;
use App\Models\Branch;
use App\Models\Setting;
use App\Models\TransactionItem;
use App\Models\User;
use App\Services\PayrollService;
use Barryvdh\DomPDF\Facade\Pdf;
use Carbon\Carbon;
use Illuminate\Http\Request;

class PayrollController extends ApiController
{
    public function __construct(
        private PayrollService $payrollService
    ) {}

    public function index(Request $request)
    {
        $startDate = $request->get('start_date');
        $endDate = $request->get('end_date');
        $period = $request->get('period');

        if ($period && !$startDate) {
            $startDate = Carbon::parse($period)->startOfMonth()->format('Y-m-d');
            $endDate = Carbon::parse($period)->endOfMonth()->format('Y-m-d');
        } elseif (!$startDate) {
            $startDate = Carbon::now()->startOfMonth()->format('Y-m-d');
            $endDate = Carbon::now()->endOfMonth()->format('Y-m-d');
            $period = Carbon::now()->format('Y-m');
        }

        $branchId = $request->get('branch_id');

        $users = User::with(['profile', 'branch'])
            ->when($branchId, fn ($q) => $q->where('branch_id', $branchId))
            ->whereIn('role', ['barber', 'nail_technician', 'cashier', 'manager'])
            ->where(function ($q) use ($endDate) {
                $q->where(function ($sub) use ($endDate) {
                    $sub->whereNotNull('hire_date')
                        ->where('hire_date', '<=', $endDate);
                })->orWhere(function ($sub) use ($endDate) {
                    $sub->whereNull('hire_date')
                        ->where('created_at', '<=', $endDate . ' 23:59:59');
                });
            })
            ->get();

        $payrollData = array_values(
            $this->payrollService->calculateBulkUserPayrolls($users, $startDate, $endDate)
        );

        return $this->successResponse([
            'payroll_data' => $payrollData,
            'branches' => Branch::orderBy('name')->get(['id', 'name']),
            'filters' => [
                'period' => $period,
                'start_date' => $startDate,
                'end_date' => $endDate,
                'branch_id' => $branchId,
            ],
        ]);
    }

    public function show(Request $request, User $user)
    {
        $startDate = $request->get('start_date');
        $endDate = $request->get('end_date');
        $period = $request->get('period');

        if ($period && !$startDate) {
            $startDate = Carbon::parse($period)->startOfMonth()->format('Y-m-d');
            $endDate = Carbon::parse($period)->endOfMonth()->format('Y-m-d');
        } elseif (!$startDate) {
            $startDate = Carbon::now()->startOfMonth()->format('Y-m-d');
            $endDate = Carbon::now()->endOfMonth()->format('Y-m-d');
            $period = Carbon::now()->format('Y-m');
        }

        $data = $this->payrollService->calculateUserPayroll($user, $startDate, $endDate);

        $commissions = TransactionItem::where(function ($q) use ($user) {
                $q->where('barber_id', $user->id)
                  ->orWhere('nail_technician_id', $user->id);
            })
            ->whereBetween('created_at', [$startDate . ' 00:00:00', $endDate . ' 23:59:59'])
            ->with('transaction:id,transaction_number,created_at,status')
            ->get()
            ->map(function ($item) use ($user) {
                $item->commission_amount = ($item->barber_id == $user->id ? (float) $item->commission_amount : 0)
                    + ($item->nail_technician_id == $user->id ? (float) $item->nail_commission_amount : 0);
                return $item;
            });

        $applyFrom = $user->branch?->late_penalty_apply_from
            ? Carbon::parse($user->branch->late_penalty_apply_from)->toDateString()
            : null;
        $effectiveStart = ($applyFrom && $applyFrom > $startDate) ? $applyFrom : $startDate;

        $attendanceColumns = [
            'id', 'user_id', 'branch_id', 'date',
            'clock_in_at', 'clock_out_at', 'clock_in_on_time',
            'late_minutes', 'status',
        ];

        $lates = $effectiveStart <= $endDate
            ? Attendance::select($attendanceColumns)
                ->where('user_id', $user->id)
                ->whereBetween('date', [$effectiveStart, $endDate])
                ->where('clock_in_on_time', false)
                ->whereNotNull('clock_in_at')
                ->orderBy('date')
                ->get()
            : collect();

        $absents = $effectiveStart <= $endDate
            ? Attendance::select($attendanceColumns)
                ->where('user_id', $user->id)
                ->whereBetween('date', [$effectiveStart, $endDate])
                ->where('status', 'absent')
                ->whereNull('clock_in_at')
                ->orderBy('date')
                ->get()
            : collect();

        return $this->successResponse([
            'payroll' => $data,
            'commissions' => $commissions,
            'lates' => $lates,
            'absents' => $absents,
            'filters' => [
                'period' => $period,
                'start_date' => $startDate,
                'end_date' => $endDate,
            ],
        ]);
    }

    public function generate(Request $request)
    {
        $validated = $request->validate([
            'user_id' => 'required|exists:users,id',
            'period' => 'required|string',
        ]);

        $user = User::findOrFail($validated['user_id']);
        $record = $this->payrollService->generatePayrollRecord($user, $validated['period']);

        return $this->successResponse(['payroll' => $record], 'Payroll berhasil diproses.');
    }

    public function exportPdf(Request $request)
    {
        ini_set('memory_limit', '256M');
        set_time_limit(120);

        $startDate = $request->get('start_date', Carbon::now()->startOfMonth()->format('Y-m-d'));
        $endDate = $request->get('end_date', Carbon::now()->endOfMonth()->format('Y-m-d'));
        $branchId = $request->get('branch_id');

        $users = User::with(['branch'])
            ->when($branchId, fn ($q) => $q->where('branch_id', $branchId))
            ->whereIn('role', ['barber', 'nail_technician', 'cashier', 'manager', 'admin'])
            ->where('role', '!=', 'super_admin')
            ->get();

        $payrollData = collect(array_values(
            $this->payrollService->calculateBulkUserPayrolls($users, $startDate, $endDate)
        ));

        $branch = $branchId ? Branch::find($branchId) : null;
        $logoUrl = Setting::get('app_logo');
        $logoPath = null;
        if ($logoUrl) {
            $parsedUrl = parse_url($logoUrl, PHP_URL_PATH);
            $relativePath = str_replace('/storage/', '', $parsedUrl);
            $logoPath = storage_path('app/public/' . $relativePath);
        }

        $data = [
            'app_name' => Setting::get('app_name', 'Roxy POS'),
            'app_logo' => $logoPath,
            'report_date' => now()->format('d M Y H:i'),
            'period_label' => Carbon::parse($startDate)->format('d M Y') . ' - ' . Carbon::parse($endDate)->format('d M Y'),
            'branch_name' => $branch ? $branch->name : 'Semua Cabang',
            'payroll_data' => $payrollData,
            'total_net_payroll' => $payrollData->sum('net_salary'),
        ];

        $pdf = Pdf::loadView('pdf.payroll_report', $data);
        return $pdf->download('Laporan_Payroll_' . now()->format('Ymd') . '.pdf');
    }
}
