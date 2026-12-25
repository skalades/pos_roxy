<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Branch;
use App\Models\Customer;
use App\Models\TransactionItem;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\DB;

class RankingController extends ApiController
{
    public function index(Request $request)
    {
        $user = $request->user();
        $isSuperAdmin = $user->role === 'super_admin';
        $requestedBranchId = $request->filled('branch_id') ? (int) $request->input('branch_id') : null;
        $branchId = $isSuperAdmin ? $requestedBranchId : $user->branch_id;

        $customerStatsSub = DB::table('transactions')
            ->selectRaw('customer_id, COUNT(*) as trx_count, COALESCE(SUM(total_amount), 0) as trx_sum')
            ->where('status', 'completed')
            ->whereNull('deleted_at')
            ->whereNotNull('customer_id')
            ->when($branchId, fn ($q) => $q->where('branch_id', $branchId))
            ->groupBy('customer_id');

        $cacheKey = 'ranking.top10.branch:' . ($branchId ?? 'all');

        $topRankings = Cache::remember($cacheKey, 60, function () use ($branchId, $customerStatsSub) {
            $topCustomers = Customer::query()
                ->leftJoinSub($customerStatsSub, 'trx_stats', 'customers.id', '=', 'trx_stats.customer_id')
                ->when($branchId, fn ($q) => $q->where('customers.branch_id', $branchId))
                ->select(
                    'customers.*',
                    DB::raw('COALESCE(trx_stats.trx_count, 0) as transactions_count'),
                    DB::raw('COALESCE(trx_stats.trx_sum, 0) as transactions_sum_total_amount')
                )
                ->orderByDesc('transactions_count')
                ->take(10)
                ->get();

            $topServices = TransactionItem::query()
                ->join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
                ->whereNull('transactions.deleted_at')
                ->where('transactions.status', 'completed')
                ->where('transaction_items.item_type', 'service')
                ->when($branchId, fn ($q) => $q->where('transactions.branch_id', $branchId))
                ->select(
                    'transaction_items.item_id',
                    'transaction_items.item_name',
                    DB::raw('SUM(transaction_items.quantity) as total_sold'),
                    DB::raw('SUM(transaction_items.total_price) as total_revenue')
                )
                ->groupBy('transaction_items.item_id', 'transaction_items.item_name')
                ->orderByDesc('total_sold')
                ->take(10)
                ->get();

            $topProducts = TransactionItem::query()
                ->join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
                ->whereNull('transactions.deleted_at')
                ->where('transactions.status', 'completed')
                ->where('transaction_items.item_type', 'product')
                ->when($branchId, fn ($q) => $q->where('transactions.branch_id', $branchId))
                ->select(
                    'transaction_items.item_id',
                    'transaction_items.item_name',
                    DB::raw('SUM(transaction_items.quantity) as total_sold'),
                    DB::raw('SUM(transaction_items.total_price) as total_revenue')
                )
                ->groupBy('transaction_items.item_id', 'transaction_items.item_name')
                ->orderByDesc('total_sold')
                ->take(10)
                ->get();

            $barberStatsSub = DB::table('transaction_items')
                ->join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
                ->whereNull('transaction_items.deleted_at')
                ->whereNull('transactions.deleted_at')
                ->where('transactions.status', 'completed')
                ->whereNotNull('transaction_items.barber_id')
                ->when($branchId, fn ($q) => $q->where('transactions.branch_id', $branchId))
                ->groupBy('transaction_items.barber_id')
                ->selectRaw('
                    transaction_items.barber_id,
                    COALESCE(SUM(transaction_items.commission_amount), 0) as total_commission,
                    COALESCE(SUM(transaction_items.quantity), 0) as total_qty
                ');

            $topBarbers = User::query()
                ->where('users.role', 'barber')
                ->when($branchId, fn ($q) => $q->where('users.branch_id', $branchId))
                ->leftJoinSub($barberStatsSub, 'barber_stats', 'users.id', '=', 'barber_stats.barber_id')
                ->select(
                    'users.id',
                    'users.name',
                    'users.branch_id',
                    'users.role',
                    'users.avatar',
                    DB::raw('COALESCE(barber_stats.total_commission, 0) as transaction_items_sum_commission_amount'),
                    DB::raw('COALESCE(barber_stats.total_qty, 0) as transaction_items_sum_quantity')
                )
                ->orderByDesc('transaction_items_sum_commission_amount')
                ->take(10)
                ->get()
                ->map(function ($barber) {
                    $barber->transaction_items_count = (int) ($barber->transaction_items_sum_quantity ?? 0);
                    return $barber;
                });

            return [
                'customers' => $topCustomers,
                'services' => $topServices,
                'products' => $topProducts,
                'barbers' => $topBarbers,
            ];
        });

        $search = $request->input('search');
        $perPage = min(max((int) $request->input('per_page', 15), 5), 50);

        $paginator = Customer::query()
            ->with(['branch:id,name', 'creator:id,name'])
            ->leftJoinSub($customerStatsSub, 'trx_stats', 'customers.id', '=', 'trx_stats.customer_id')
            ->select(
                'customers.*',
                DB::raw('COALESCE(trx_stats.trx_count, 0) as transactions_count'),
                DB::raw('COALESCE(trx_stats.trx_sum, 0) as transactions_sum_total_amount')
            )
            ->when($branchId, fn ($q) => $q->where('customers.branch_id', $branchId))
            ->when($search, function ($q, $search) {
                $q->where(function ($subQ) use ($search) {
                    $subQ->where('customers.name', 'like', "%{$search}%")
                         ->orWhere('customers.phone', 'like', "%{$search}%");
                });
            })
            ->orderByDesc('transactions_count')
            ->paginate($perPage);

        return $this->successResponse([
            'rankings' => $topRankings,
            'customers' => [
                'items' => $paginator->items(),
                'meta' => [
                    'current_page' => $paginator->currentPage(),
                    'last_page' => $paginator->lastPage(),
                    'per_page' => $paginator->perPage(),
                    'total' => $paginator->total(),
                ],
            ],
            'branches' => $isSuperAdmin ? Branch::select('id', 'name')->orderBy('name')->get() : [],
            'filters' => [
                'branch_id' => $branchId ? (string) $branchId : '',
                'search' => $search,
            ],
        ]);
    }
}
