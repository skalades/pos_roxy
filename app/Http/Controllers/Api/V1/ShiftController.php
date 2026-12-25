<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Requests\CloseShiftRequest;
use App\Http\Requests\OpenShiftRequest;
use App\Models\Attendance;
use App\Models\Shift;
use App\Services\ShiftService;
use Illuminate\Http\Request;

class ShiftController extends ApiController
{
    public function __construct(
        private ShiftService $shiftService
    ) {}

    public function index(Request $request)
    {
        $user = $request->user();
        $shift = $this->shiftService->getActiveShift($user->id);

        $metrics = [
            'cash_sales' => 0,
            'cash_expenses' => 0,
            'expected_balance' => 0,
            'payment_summary' => [],
            'barber_commissions' => [],
            'services_total' => 0,
            'products_total' => 0,
            'services_breakdown' => [],
            'products_breakdown' => [],
            'total_discount' => 0,
            'discount_breakdown' => [],
        ];

        if ($shift) {
            $metrics = $this->shiftService->getFullShiftMetrics($shift);
        }

        $lastClosedShift = null;
        $lastClosedData = null;

        if (!$shift) {
            $lastClosedShift = Shift::with(['user:id,name', 'branch:id,name'])
                ->where('user_id', $user->id)
                ->where('branch_id', $user->branch_id)
                ->where('status', 'closed')
                ->orderBy('closed_at', 'desc')
                ->first();

            if ($lastClosedShift) {
                $closedMetrics = $this->shiftService->getFullShiftMetrics($lastClosedShift);
                $lastClosedData = array_merge($closedMetrics, [
                    'id' => $lastClosedShift->id,
                    'opening_balance' => $lastClosedShift->opening_balance,
                    'closing_balance' => $lastClosedShift->closing_balance,
                    'difference' => $lastClosedShift->difference,
                    'notes' => $lastClosedShift->notes,
                    'opened_at' => $lastClosedShift->opened_at,
                    'closed_at' => $lastClosedShift->closed_at,
                    'cashier_name' => $lastClosedShift->user->name ?? '',
                    'branch_name' => $lastClosedShift->branch->name ?? '',
                ]);
            }
        }

        return $this->successResponse(array_merge([
            'current_shift' => $shift,
            'last_closed_shift' => $lastClosedShift,
            'last_closed_data' => $lastClosedData,
        ], $metrics));
    }

    public function current(Request $request)
    {
        $shift = $this->shiftService->getActiveShift($request->user()->id);

        return $this->successResponse([
            'shift' => $shift,
            'is_open' => (bool) $shift,
        ]);
    }

    public function open(OpenShiftRequest $request)
    {
        $validated = $request->validated();
        $user = $request->user();

        $existingShift = $this->shiftService->getActiveShift($user->id);
        if ($existingShift) {
            return $this->errorResponse('Anda masih memiliki shift yang terbuka.');
        }

        $branch = $user->branch;
        if ($branch && $branch->require_attendance_for_shift) {
            $hasAttended = Attendance::where('user_id', $user->id)
                ->where('date', now()->toDateString())
                ->whereNotNull('clock_in_at')
                ->exists();

            if (!$hasAttended) {
                return $this->errorResponse('Wajib melakukan Absen Selfie sebelum membuka shift di cabang ini.');
            }
        }

        $shift = Shift::create([
            'branch_id' => $user->branch_id,
            'user_id' => $user->id,
            'opening_balance' => $validated['opening_balance'],
            'opened_at' => now(),
            'status' => 'open',
            'notes' => $validated['notes'] ?? null,
        ]);

        return $this->successResponse([
            'shift' => $shift,
        ], 'Shift berhasil dibuka.', 201);
    }

    public function close(CloseShiftRequest $request)
    {
        $validated = $request->validated();
        $user = $request->user();

        $shift = Shift::where('user_id', $user->id)
            ->where('status', 'open')
            ->first();

        if (!$shift) {
            return $this->errorResponse('Tidak ada shift aktif yang terbuka.', [], 404);
        }

        $metrics = $this->shiftService->getFullShiftMetrics($shift);
        $expectedBalance = $metrics['expected_balance'];

        $shift->update([
            'closing_balance' => $validated['closing_balance'],
            'expected_balance' => $expectedBalance,
            'difference' => $validated['closing_balance'] - $expectedBalance,
            'closed_at' => now(),
            'status' => 'closed',
            'notes' => trim(($shift->notes ?? '') . "\nClose notes: " . ($validated['notes'] ?? '')),
        ]);

        $closeReportData = array_merge($metrics, [
            'id' => $shift->id,
            'opening_balance' => $shift->opening_balance,
            'closing_balance' => $shift->closing_balance,
            'difference' => $shift->difference,
            'notes' => $shift->notes,
            'opened_at' => $shift->opened_at,
            'closed_at' => $shift->closed_at,
            'cashier_name' => $user->name,
            'branch_name' => $user->branch?->name ?? '',
        ]);

        return $this->successResponse([
            'shift' => $shift,
            'report' => $closeReportData,
        ], 'Shift berhasil ditutup.');
    }
}
