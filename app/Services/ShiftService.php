<?php

namespace App\Services;

use App\Models\CashOperation;
use App\Models\Shift;
use App\Models\Transaction;
use App\Models\TransactionItem;
use App\Models\User;
use Illuminate\Support\Facades\DB;

class ShiftService extends BaseService
{
    /**
     * Ambil shift aktif milik user.
     */
    public function getActiveShift(int $userId): ?Shift
    {
        return Shift::where('user_id', $userId)
            ->where('status', 'open')
            ->first();
    }

    /**
     * Hitung seluruh metrik shift lengkap hanya dalam 3-4 query terindeks (menggantikan 11 query + 6 whereHas).
     *
     * @return array<string, mixed>
     */
    public function getFullShiftMetrics(Shift $shift): array
    {
        // 1. Rekap transaksi completed per payment_method sekaligus total diskon (1 query menggunakan trx_shift_status_del_idx)
        $paymentRows = $shift->transactions()
            ->where('status', 'completed')
            ->select(
                'payment_method',
                DB::raw('COALESCE(SUM(total_amount), 0) as total'),
                DB::raw('COALESCE(SUM(discount_amount), 0) as discount_sum')
            )
            ->groupBy('payment_method')
            ->get();

        $paymentSummary = [];
        $cashSales = 0.0;
        $totalDiscount = 0.0;

        foreach ($paymentRows as $row) {
            $paymentSummary[$row->payment_method] = $row->total;
            if ($row->payment_method === 'cash') {
                $cashSales = (float) $row->total;
            }
            $totalDiscount += (float) $row->discount_sum;
        }

        // 2. Total pengeluaran kas shift (1 query menggunakan cash_operations_shift_id_type_index)
        $cashExpenses = $this->calculateCashExpenses($shift);
        $expectedBalance = (float) $shift->opening_balance + $cashSales - $cashExpenses;

        // 3. Ambil seluruh item transaksi completed dalam shift ini dalam 1 query JOIN (menggantikan 6 query whereHas)
        $items = TransactionItem::query()
            ->join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
            ->whereNull('transactions.deleted_at')
            ->where('transactions.shift_id', $shift->id)
            ->where('transactions.status', 'completed')
            ->select([
                'transaction_items.item_type',
                'transaction_items.item_name',
                'transaction_items.quantity',
                'transaction_items.total_price',
                'transaction_items.barber_id',
                'transaction_items.commission_amount',
                'transaction_items.nail_technician_id',
                'transaction_items.nail_commission_amount',
            ])
            ->get();

        $staffIds = $items->pluck('barber_id')
            ->merge($items->pluck('nail_technician_id'))
            ->filter()
            ->unique()
            ->values()
            ->all();

        $staffNames = !empty($staffIds)
            ? User::whereIn('id', $staffIds)->pluck('name', 'id')
            : collect();

        $staffCommissions = [];
        $servicesTotal = 0.0;
        $productsTotal = 0.0;
        $servicesMap = [];
        $productsMap = [];

        foreach ($items as $item) {
            $qty = (int) $item->quantity;
            $price = (float) $item->total_price;

            if ($item->item_type === 'service') {
                $servicesTotal += $price;
                if (!isset($servicesMap[$item->item_name])) {
                    $servicesMap[$item->item_name] = ['item_name' => $item->item_name, 'qty' => 0, 'total' => 0.0];
                }
                $servicesMap[$item->item_name]['qty'] += $qty;
                $servicesMap[$item->item_name]['total'] += $price;
            } elseif ($item->item_type === 'product') {
                $productsTotal += $price;
                if (!isset($productsMap[$item->item_name])) {
                    $productsMap[$item->item_name] = ['item_name' => $item->item_name, 'qty' => 0, 'total' => 0.0];
                }
                $productsMap[$item->item_name]['qty'] += $qty;
                $productsMap[$item->item_name]['total'] += $price;
            }

            if (!empty($item->barber_id)) {
                $bid = (int) $item->barber_id;
                if (!isset($staffCommissions[$bid])) {
                    $staffCommissions[$bid] = [
                        'name'  => $staffNames[$bid] ?? 'Unknown',
                        'total' => 0.0,
                    ];
                }
                $staffCommissions[$bid]['total'] += (float) $item->commission_amount;
            }

            if (!empty($item->nail_technician_id)) {
                $nid = (int) $item->nail_technician_id;
                if (!isset($staffCommissions[$nid])) {
                    $staffCommissions[$nid] = [
                        'name'  => $staffNames[$nid] ?? 'Unknown',
                        'total' => 0.0,
                    ];
                }
                $staffCommissions[$nid]['total'] += (float) $item->nail_commission_amount;
            }
        }

        // 4. Rincian diskon (hanya jalankan query bila ada diskon > 0)
        $discountBreakdown = $totalDiscount > 0 ? $this->getDiscountBreakdown($shift) : [];

        return [
            'cash_sales'         => $cashSales,
            'cash_expenses'      => $cashExpenses,
            'expected_balance'   => $expectedBalance,
            'payment_summary'    => $paymentSummary,
            'barber_commissions' => array_values($staffCommissions),
            'services_total'     => $servicesTotal,
            'products_total'     => $productsTotal,
            'services_breakdown' => array_values($servicesMap),
            'products_breakdown' => array_values($productsMap),
            'total_discount'     => $totalDiscount,
            'discount_breakdown' => $discountBreakdown,
        ];
    }

    /**
     * Hitung total penjualan tunai dalam sebuah shift.
     */
    public function calculateCashSales(Shift $shift): float
    {
        return (float) $shift->transactions()
            ->where('payment_method', 'cash')
            ->where('status', 'completed')
            ->sum('total_amount');
    }

    /**
     * Hitung total pengeluaran kas dalam sebuah shift.
     */
    public function calculateCashExpenses(Shift $shift): float
    {
        return (float) $shift->cashOperations()
            ->where('type', 'cash_out')
            ->where('status', 'completed')
            ->sum('amount');
    }

    /**
     * Hitung saldo akhir yang seharusnya ada di laci.
     * Formula: Modal Awal + Penjualan Tunai - Pengeluaran
     */
    public function calculateExpectedBalance(Shift $shift): float
    {
        $cashSales = $this->calculateCashSales($shift);
        $cashExpenses = $this->calculateCashExpenses($shift);

        return (float) $shift->opening_balance + $cashSales - $cashExpenses;
    }

    /**
     * Rekap total per metode pembayaran.
     */
    public function getPaymentMethodsSummary(Shift $shift): array
    {
        return $shift->transactions()
            ->where('status', 'completed')
            ->select('payment_method', DB::raw('SUM(total_amount) as total'))
            ->groupBy('payment_method')
            ->get()
            ->pluck('total', 'payment_method')
            ->toArray();
    }

    /**
     * Rekap komisi per barber & nail technician (indexed JOIN).
     */
    public function getBarberCommissions(Shift $shift): array
    {
        return $this->getFullShiftMetrics($shift)['barber_commissions'];
    }

    /**
     * Total layanan yang terjual.
     */
    public function getServicesTotal(Shift $shift): float
    {
        return (float) TransactionItem::join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
            ->whereNull('transactions.deleted_at')
            ->where('transactions.shift_id', $shift->id)
            ->where('transactions.status', 'completed')
            ->where('transaction_items.item_type', 'service')
            ->sum('transaction_items.total_price');
    }

    /**
     * Total produk yang terjual.
     */
    public function getProductsTotal(Shift $shift): float
    {
        return (float) TransactionItem::join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
            ->whereNull('transactions.deleted_at')
            ->where('transactions.shift_id', $shift->id)
            ->where('transactions.status', 'completed')
            ->where('transaction_items.item_type', 'product')
            ->sum('transaction_items.total_price');
    }

    /**
     * Breakdown layanan yang terjual (Nama, Qty, Total).
     */
    public function getServicesBreakdown(Shift $shift): array
    {
        return TransactionItem::join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
            ->whereNull('transactions.deleted_at')
            ->where('transactions.shift_id', $shift->id)
            ->where('transactions.status', 'completed')
            ->where('transaction_items.item_type', 'service')
            ->select(
                'transaction_items.item_name',
                DB::raw('SUM(transaction_items.quantity) as qty'),
                DB::raw('SUM(transaction_items.total_price) as total')
            )
            ->groupBy('transaction_items.item_name')
            ->get()
            ->toArray();
    }

    /**
     * Breakdown produk yang terjual (Nama, Qty, Total).
     */
    public function getProductsBreakdown(Shift $shift): array
    {
        return TransactionItem::join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
            ->whereNull('transactions.deleted_at')
            ->where('transactions.shift_id', $shift->id)
            ->where('transactions.status', 'completed')
            ->where('transaction_items.item_type', 'product')
            ->select(
                'transaction_items.item_name',
                DB::raw('SUM(transaction_items.quantity) as qty'),
                DB::raw('SUM(transaction_items.total_price) as total')
            )
            ->groupBy('transaction_items.item_name')
            ->get()
            ->toArray();
    }

    /**
     * Hitung total diskon dalam sebuah shift.
     */
    public function calculateTotalDiscount(Shift $shift): float
    {
        return (float) $shift->transactions()
            ->where('status', 'completed')
            ->sum('discount_amount');
    }

    /**
     * Breakdown transaksi yang mendapatkan diskon beserta rincian layanannya.
     */
    public function getDiscountBreakdown(Shift $shift): array
    {
        $transactions = $shift->transactions()
            ->where('status', 'completed')
            ->where('discount_amount', '>', 0)
            ->with('items:id,transaction_id,item_name')
            ->select(['id', 'shift_id', 'transaction_number', 'discount_amount'])
            ->get();

        $breakdown = [];
        foreach ($transactions as $trx) {
            $itemNames = $trx->items->pluck('item_name')->implode(', ');
            $breakdown[] = [
                'trx_number'      => $trx->transaction_number,
                'items'           => $itemNames,
                'discount_amount' => (float) $trx->discount_amount,
            ];
        }

        return $breakdown;
    }
}
