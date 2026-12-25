<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\TransactionItem;
use Carbon\Carbon;
use Illuminate\Http\Request;

class BarberCommissionController extends ApiController
{
    public function index(Request $request)
    {
        $user = $request->user();
        $filter = $request->input('filter', 'today');
        $endDate = Carbon::now()->endOfDay();

        switch ($filter) {
            case 'this_week':
                $startDate = Carbon::now()->startOfWeek();
                break;
            case 'this_month':
                $startDate = Carbon::now()->startOfMonth();
                break;
            case 'last_month':
                $startDate = Carbon::now()->subMonth()->startOfMonth();
                $endDate = Carbon::now()->subMonth()->endOfMonth();
                break;
            case 'custom':
                if ($request->filled('start_date') && $request->filled('end_date')) {
                    $startDate = Carbon::parse($request->start_date)->startOfDay();
                    $endDate = Carbon::parse($request->end_date)->endOfDay();
                } else {
                    $startDate = Carbon::now()->startOfDay();
                }
                break;
            default:
                $startDate = Carbon::now()->startOfDay();
                $filter = 'today';
                break;
        }

        $commissions = TransactionItem::query()
            ->join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
            ->whereNull('transactions.deleted_at')
            ->where('transactions.status', 'completed')
            ->whereBetween('transactions.created_at', [$startDate, $endDate])
            ->where('transaction_items.item_type', 'service')
            ->where(function ($q) use ($user) {
                $q->where('transaction_items.barber_id', $user->id)
                  ->orWhere('transaction_items.nail_technician_id', $user->id);
            })
            ->select('transaction_items.*')
            ->with(['transaction:id,created_at,transaction_number,status'])
            ->get()
            ->map(function ($item) use ($user) {
                $earned = ($item->barber_id == $user->id ? (float) $item->commission_amount : 0)
                    + ($item->nail_technician_id == $user->id ? (float) $item->nail_commission_amount : 0);
                $item->earned_commission = $earned;
                return $item;
            });

        $dailySummary = $commissions->groupBy(fn ($item) => $item->transaction->created_at->format('Y-m-d'))
            ->map(fn ($items, $date) => [
                'date' => $date,
                'formatted_date' => Carbon::parse($date)->translatedFormat('d F Y'),
                'total_commission' => (float) $items->sum('earned_commission'),
                'total_services' => (int) $items->sum('quantity'),
                'items' => $items->map(fn ($i) => [
                    'id' => $i->id,
                    'service_name' => $i->item_name,
                    'quantity' => (int) $i->quantity,
                    'price' => (float) $i->total_price,
                    'commission' => (float) $i->earned_commission,
                    'time' => $i->transaction->created_at->format('H:i'),
                ])->values(),
            ])->values()->sortByDesc('date')->values();

        return $this->successResponse([
            'summary' => [
                'total_commission' => (float) $commissions->sum('earned_commission'),
                'total_services' => (int) $commissions->sum('quantity'),
                'daily_breakdown' => $dailySummary,
            ],
            'filters' => [
                'current' => $filter,
                'start_date' => $startDate->format('Y-m-d'),
                'end_date' => $endDate->format('Y-m-d'),
            ],
        ]);
    }
}
