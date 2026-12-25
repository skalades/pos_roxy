<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Branch;
use App\Models\CashOperation;
use App\Models\Shift;
use App\Models\Transaction;
use App\Models\TransactionItem;
use App\Models\User;
use App\Services\FinanceReportService;
use App\Services\PayrollService;
use App\Services\ShiftService;
use Carbon\Carbon;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

class ReportController extends ApiController
{
    public function __construct(
        private FinanceReportService $reportService,
        private ShiftService $shiftService
    ) {}

    public function finance(Request $request)
    {
        $user = $request->user();
        if (!$user->hasRole(['super_admin', 'admin', 'manager', 'cashier'])) {
            return $this->errorResponse('Unauthorized action.', [], 403);
        }

        $startDate = $request->input('start_date', Carbon::now()->startOfMonth()->toDateString());
        $endDate = $request->input('end_date', Carbon::now()->endOfMonth()->toDateString());
        $branchId = $request->input('branch_id');
        $barberId = $request->input('barber_id');

        if ($user->hasRole(['manager', 'cashier'])) {
            $branchId = $user->branch_id;
        }

        $dateRange = [$startDate . ' 00:00:00', $endDate . ' 23:59:59'];

        $revenueAgg = Transaction::whereBetween('created_at', $dateRange)
            ->when($branchId, fn ($q) => $q->where('branch_id', $branchId))
            ->selectRaw("
                COALESCE(SUM(total_amount), 0) as total_revenue,
                COALESCE(SUM(CASE WHEN status = 'completed' THEN total_amount ELSE 0 END), 0) as actual_revenue,
                COALESCE(SUM(CASE WHEN status = 'pending' THEN total_amount ELSE 0 END), 0) as pending_revenue
            ")
            ->first();

        $totalRevenue = (float) ($revenueAgg->total_revenue ?? 0);
        $actualRevenue = (float) ($revenueAgg->actual_revenue ?? 0);
        $pendingRevenue = (float) ($revenueAgg->pending_revenue ?? 0);

        $totalExpenses = (float) CashOperation::where('type', 'cash_out')
            ->whereBetween('created_at', $dateRange)
            ->when($branchId, fn ($q) => $q->where('branch_id', $branchId))
            ->sum('amount');

        $totalCommissions = (float) TransactionItem::join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
            ->whereNull('transactions.deleted_at')
            ->whereBetween('transactions.created_at', $dateRange)
            ->when($branchId, fn ($q) => $q->where('transactions.branch_id', $branchId))
            ->sum(DB::raw('transaction_items.commission_amount + transaction_items.nail_commission_amount'));

        $revenueTrend = Transaction::select(
                DB::raw('DATE(created_at) as date'),
                DB::raw('SUM(total_amount) as total')
            )
            ->whereBetween('created_at', $dateRange)
            ->when($branchId, fn ($q) => $q->where('branch_id', $branchId))
            ->groupBy('date')
            ->orderBy('date')
            ->get();

        $paymentMethods = Transaction::select(
                'payment_method',
                DB::raw('COUNT(*) as count'),
                DB::raw('SUM(total_amount) as total')
            )
            ->whereBetween('created_at', $dateRange)
            ->when($branchId, fn ($q) => $q->where('branch_id', $branchId))
            ->groupBy('payment_method')
            ->get();

        $topItems = TransactionItem::join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
            ->whereNull('transactions.deleted_at')
            ->whereBetween('transactions.created_at', $dateRange)
            ->when($branchId, fn ($q) => $q->where('transactions.branch_id', $branchId))
            ->select(
                'transaction_items.item_name',
                DB::raw('SUM(transaction_items.quantity) as qty'),
                DB::raw('SUM(transaction_items.total_price) as total')
            )
            ->groupBy('transaction_items.item_name')
            ->orderBy('total', 'desc')
            ->limit(10)
            ->get();

        $pendingItems = TransactionItem::join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
            ->whereNull('transactions.deleted_at')
            ->where('transactions.status', 'pending')
            ->whereBetween('transactions.created_at', $dateRange)
            ->when($branchId, fn ($q) => $q->where('transactions.branch_id', $branchId))
            ->select(
                'transaction_items.item_name',
                DB::raw('SUM(transaction_items.quantity) as qty'),
                DB::raw('SUM(transaction_items.total_price) as total')
            )
            ->groupBy('transaction_items.item_name')
            ->get();

        $barbers = User::whereIn('role', ['barber', 'nail_technician'])
            ->when($branchId, fn ($q) => $q->where('branch_id', $branchId))
            ->select('id', 'name', 'role')
            ->orderBy('name')
            ->get();

        $selectedBarberPerformance = null;
        if ($barberId) {
            $barber = User::find($barberId);
            if ($barber) {
                $serviceBreakdown = TransactionItem::join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
                    ->whereNull('transactions.deleted_at')
                    ->select(
                        'transaction_items.item_name',
                        DB::raw('SUM(transaction_items.quantity) as qty'),
                        DB::raw('SUM(transaction_items.total_price) as total'),
                        DB::raw('SUM(CASE WHEN transaction_items.barber_id = ' . (int) $barberId . ' THEN transaction_items.commission_amount ELSE 0 END + CASE WHEN transaction_items.nail_technician_id = ' . (int) $barberId . ' THEN transaction_items.nail_commission_amount ELSE 0 END) as total_commission')
                    )
                    ->where(function ($q) use ($barberId) {
                        $q->where('transaction_items.barber_id', $barberId)
                          ->orWhere('transaction_items.nail_technician_id', $barberId);
                    })
                    ->where('transactions.status', 'completed')
                    ->whereBetween('transactions.created_at', $dateRange)
                    ->when($branchId, fn ($q) => $q->where('transactions.branch_id', $branchId))
                    ->groupBy('transaction_items.item_name')
                    ->get();

                $selectedBarberPerformance = [
                    'barber' => ['id' => $barber->id, 'name' => $barber->name],
                    'total_commission' => (float) $serviceBreakdown->sum('total_commission'),
                    'total_services' => (int) $serviceBreakdown->sum('qty'),
                    'total_revenue' => (float) $serviceBreakdown->sum('total'),
                    'services' => $serviceBreakdown,
                ];
            }
        }

        $payrollService = new PayrollService();
        $usersToCalculate = User::whereIn('role', ['barber', 'nail_technician', 'staff', 'manager'])
            ->where(function ($q) use ($endDate) {
                $q->where(function ($sub) use ($endDate) {
                    $sub->whereNotNull('hire_date')->where('hire_date', '<=', $endDate);
                })->orWhere(function ($sub) use ($endDate) {
                    $sub->whereNull('hire_date')->where('created_at', '<=', $endDate . ' 23:59:59');
                });
            })
            ->when($branchId, fn ($q) => $q->where('branch_id', $branchId))
            ->with('branch')
            ->get();

        $attendanceStats = [
            'total_late_staff' => 0,
            'total_late_count' => 0,
            'total_late_minutes' => 0,
            'total_deduction' => 0,
            'staff_details' => [],
        ];

        $bulkPayroll = $payrollService->calculateBulkAttendanceDeductions($usersToCalculate, $startDate, $endDate);
        foreach ($usersToCalculate as $staff) {
            $payroll = $bulkPayroll[$staff->id] ?? null;
            if ($payroll && ($payroll['late_count'] > 0 || $payroll['late_total_minutes'] > 0)) {
                $attendanceStats['total_late_staff']++;
                $attendanceStats['total_late_count'] += $payroll['late_count'];
                $attendanceStats['total_late_minutes'] += $payroll['late_total_minutes'];
                $attendanceStats['total_deduction'] += $payroll['total_deduction'];
                $attendanceStats['staff_details'][] = [
                    'id' => $staff->id,
                    'name' => $staff->name,
                    'role' => $staff->role,
                    'branch' => $staff->branch ? $staff->branch->name : '-',
                    'late_count' => $payroll['late_count'],
                    'late_minutes' => $payroll['late_total_minutes'],
                    'deduction' => $payroll['total_deduction'],
                ];
            }
        }
        usort($attendanceStats['staff_details'], fn ($a, $b) => $b['late_minutes'] <=> $a['late_minutes']);

        return $this->successResponse([
            'filters' => [
                'start_date' => $startDate,
                'end_date' => $endDate,
                'branch_id' => $branchId,
                'barber_id' => $barberId,
            ],
            'summary' => [
                'total_revenue' => $totalRevenue,
                'actual_revenue' => $actualRevenue,
                'pending_revenue' => $pendingRevenue,
                'total_expenses' => $totalExpenses,
                'total_commissions' => $totalCommissions,
                'net_profit' => $actualRevenue - $totalExpenses - $totalCommissions,
            ],
            'revenue_trend' => $revenueTrend,
            'payment_methods' => $paymentMethods,
            'top_items' => $topItems,
            'pending_items' => $pendingItems,
            'branches' => $user->hasRole(['super_admin', 'admin']) ? Branch::orderBy('name')->get(['id', 'name']) : [],
            'barbers' => $barbers,
            'selected_barber_performance' => $selectedBarberPerformance,
            'attendance_stats' => $attendanceStats,
        ]);
    }

    public function exportFinancePdf(Request $request)
    {
        $user = $request->user();
        if (!$user->hasRole(['super_admin', 'admin', 'manager', 'cashier'])) {
            return $this->errorResponse('Unauthorized action.', [], 403);
        }

        $startDate = $request->input('start_date', Carbon::now()->startOfMonth()->toDateString());
        $endDate = $request->input('end_date', Carbon::now()->endOfMonth()->toDateString());
        $branchId = $user->hasRole(['manager', 'cashier']) ? $user->branch_id : $request->input('branch_id');

        return $this->reportService->downloadDateRange($startDate, $endDate, $branchId ? (int) $branchId : null);
    }

    public function exportFinanceMonths(Request $request)
    {
        $user = $request->user();
        if (!$user->hasRole(['super_admin', 'admin', 'manager', 'cashier'])) {
            return $this->errorResponse('Unauthorized action.', [], 403);
        }

        $year = (int) $request->input('year', date('Y'));
        $branchId = $user->hasRole(['manager', 'cashier']) ? $user->branch_id : $request->input('branch_id');

        $rawMonths = $request->input('months', []);
        if ($request->has('month') && empty($rawMonths)) {
            $rawMonths = [$request->input('month')];
        } elseif (is_string($rawMonths)) {
            $rawMonths = explode(',', $rawMonths);
        }

        $months = array_values(array_unique(array_filter(
            array_map('intval', (array) $rawMonths),
            fn ($m) => $m >= 1 && $m <= 12
        )));
        sort($months);

        if (empty($months)) {
            return $this->errorResponse('Silakan pilih minimal satu bulan untuk diexport.');
        }

        if (count($months) === 1) {
            return $this->reportService->downloadSingleMonth($year, $months[0], $branchId ? (int) $branchId : null);
        }

        return $this->reportService->exportMultipleMonthsZip($months, $year, $branchId ? (int) $branchId : null);
    }

    // ── Shift Reports ───────────────────────────────────────────

    public function shifts(Request $request)
    {
        $user = $request->user();
        if (!in_array($user->role, ['super_admin', 'admin'])) {
            return $this->errorResponse('Unauthorized access.', [], 403);
        }

        $query = Shift::with(['user:id,name', 'branch:id,name'])->orderBy('created_at', 'desc');

        if ($user->role !== 'super_admin') {
            $query->where('branch_id', $user->branch_id);
        } elseif ($request->filled('branch_id')) {
            $query->where('branch_id', $request->branch_id);
        }

        if ($request->filled('date')) {
            $day = Carbon::parse($request->date);
            $query->whereBetween('opened_at', [$day->copy()->startOfDay(), $day->copy()->endOfDay()]);
        }

        if ($request->filled('status')) {
            $query->where('status', $request->status);
        }

        $perPage = min(max((int) $request->input('per_page', 15), 5), 50);
        $paginator = $query->paginate($perPage);

        return $this->successResponse([
            'items' => $paginator->items(),
            'meta' => [
                'current_page' => $paginator->currentPage(),
                'last_page' => $paginator->lastPage(),
                'per_page' => $paginator->perPage(),
                'total' => $paginator->total(),
            ],
            'branches' => Branch::where('is_active', true)->orderBy('name')->get(['id', 'name']),
        ]);
    }

    public function showShift(int $id, Request $request)
    {
        $user = $request->user();
        if (!in_array($user->role, ['super_admin', 'admin'])) {
            return $this->errorResponse('Unauthorized access.', [], 403);
        }

        $query = Shift::with(['user:id,name', 'branch:id,name']);
        if ($user->role !== 'super_admin') {
            $query->where('branch_id', $user->branch_id);
        }

        $shift = $query->findOrFail($id);
        $metrics = $this->shiftService->getFullShiftMetrics($shift);

        return $this->successResponse(array_merge(['shift' => $shift], $metrics));
    }

    public function correctShift(int $id, Request $request)
    {
        if ($request->user()->role !== 'super_admin') {
            return $this->errorResponse('Unauthorized access.', [], 403);
        }

        $shift = Shift::findOrFail($id);
        if ($shift->status !== 'closed') {
            return $this->errorResponse('Hanya shift yang sudah ditutup yang dapat dikoreksi.', [], 409);
        }

        $validated = $request->validate([
            'closing_balance' => 'required|numeric|min:0',
            'notes' => 'nullable|string',
        ]);

        $newClosingBalance = (float) $validated['closing_balance'];
        $difference = $newClosingBalance - (float) $shift->expected_balance;

        $correctionNote = "\n[Koreksi oleh Super Admin pada " . now()->format('Y-m-d H:i:s') . "]\nSaldo laci dikoreksi dari "
            . number_format((float) $shift->closing_balance, 0, ',', '.')
            . ' menjadi ' . number_format($newClosingBalance, 0, ',', '.');

        $finalNotes = ($shift->notes ?? '') . $correctionNote;
        if (!empty($validated['notes'])) {
            $finalNotes .= "\nCatatan Tambahan: " . $validated['notes'];
        }

        $shift->update([
            'closing_balance' => $newClosingBalance,
            'difference' => $difference,
            'notes' => trim($finalNotes),
        ]);

        return $this->successResponse(['shift' => $shift->fresh(['user:id,name', 'branch:id,name'])], 'Data shift berhasil dikoreksi.');
    }

    public function destroyShift(int $id, Request $request)
    {
        if ($request->user()->role !== 'super_admin') {
            return $this->errorResponse('Unauthorized access.', [], 403);
        }

        $shift = Shift::findOrFail($id);
        $transactions = Transaction::where('shift_id', $shift->id)->get();
        foreach ($transactions as $trx) {
            TransactionItem::where('transaction_id', $trx->id)->forceDelete();
            $trx->forceDelete();
        }
        CashOperation::where('shift_id', $shift->id)->forceDelete();
        $shift->forceDelete();

        return $this->successResponse([], 'Data Shift dan seluruh transaksinya berhasil dihapus permanen.');
    }
}
