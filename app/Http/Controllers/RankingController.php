<?php

namespace App\Http\Controllers;

use App\Models\Branch;
use App\Models\Customer;
use App\Models\TransactionItem;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\DB;
use Inertia\Inertia;
use Inertia\Response;

class RankingController extends Controller
{
    /**
     * Display the ranking dashboard using single-pass indexed JOIN aggregations
     * instead of O(N) correlated subqueries per customer/barber row.
     */
    public function index(Request $request): Response
    {
        $user = $request->user();
        $isSuperAdmin = $user->role === 'super_admin';
        $requestedBranchId = $request->filled('branch_id') ? (int) $request->input('branch_id') : null;
        $branchId = $isSuperAdmin ? $requestedBranchId : $user->branch_id;

        // Reusable pre-aggregated derived subquery for customer transactions (1 pass over indexed transactions)
        $customerStatsSub = DB::table('transactions')
            ->selectRaw('customer_id, COUNT(*) as trx_count, COALESCE(SUM(total_amount), 0) as trx_sum')
            ->where('status', 'completed')
            ->whereNull('deleted_at')
            ->whereNotNull('customer_id')
            ->when($branchId, fn ($q) => $q->where('branch_id', $branchId))
            ->groupBy('customer_id');

        $cacheKey = 'ranking.top10.branch:' . ($branchId ?? 'all');

        $topRankings = Cache::remember($cacheKey, 60, function () use ($branchId, $customerStatsSub) {
            // 1. Loyal Customers (Top 10)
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

            // 2. Favorite Services (Top 10) — indexed JOIN instead of correlated whereHas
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

            // 3. Favorite Products (Top 10) — indexed JOIN instead of correlated whereHas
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

            // 4. Top Barbers (Top 10) — single derived JOIN instead of double nested correlated subqueries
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
                'services'  => $topServices,
                'products'  => $topProducts,
                'barbers'   => $topBarbers,
            ];
        });

        // 5. All Customers for the Tab (Paginated with search using derived LEFT JOIN)
        $search = $request->input('search');

        $allCustomers = Customer::query()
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
            ->paginate(15)
            ->withQueryString();

        $branches = $isSuperAdmin
            ? Branch::query()->select('id', 'name')->orderBy('name')->get()
            : [];

        return Inertia::render('Ranking/Index', [
            'rankings'  => $topRankings,
            'customers' => $allCustomers,
            'branches'  => $branches,
            'filters'   => [
                'branch_id' => $branchId ? (string) $branchId : '',
                'search'    => $search,
            ],
        ]);
    }
}
