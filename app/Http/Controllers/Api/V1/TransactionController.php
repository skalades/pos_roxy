<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Transaction;
use App\Models\TransactionItem;
use App\Models\User;
use Carbon\Carbon;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Log;

class TransactionController extends ApiController
{
    public function index(Request $request)
    {
        $user = $request->user();

        $query = Transaction::with([
                'customer:id,name,phone',
                'cashier:id,name',
                'items.barber:id,name',
                'items.nailTechnician:id,name',
            ])
            ->latest();

        if ($user->role !== 'super_admin') {
            $query->where('branch_id', $user->branch_id);
        }

        if ($request->filled('search')) {
            $search = $request->search;
            $query->where(function ($q) use ($search) {
                $q->where('transaction_number', 'like', "%{$search}%")
                  ->orWhereHas('customer', fn ($cq) => $cq->where('name', 'like', "%{$search}%"));
            });
        }

        if ($request->filled('date_filter')) {
            $now = Carbon::now();
            switch ($request->date_filter) {
                case 'today':
                    $query->whereBetween('created_at', [$now->copy()->startOfDay(), $now->copy()->endOfDay()]);
                    break;
                case 'this_week':
                    $query->whereBetween('created_at', [$now->copy()->startOfWeek()->startOfDay(), $now->copy()->endOfWeek()->endOfDay()]);
                    break;
                case 'this_month':
                    $query->whereBetween('created_at', [$now->copy()->startOfMonth()->startOfDay(), $now->copy()->endOfMonth()->endOfDay()]);
                    break;
                case 'custom':
                    if ($request->filled('start_date') && $request->filled('end_date')) {
                        $query->whereBetween('created_at', [
                            Carbon::parse($request->start_date)->startOfDay(),
                            Carbon::parse($request->end_date)->endOfDay(),
                        ]);
                    }
                    break;
            }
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
        ]);
    }

    public function show(int $id, Request $request)
    {
        $user = $request->user();
        $query = Transaction::with([
            'customer:id,name,phone',
            'cashier:id,name',
            'items.barber:id,name',
            'items.nailTechnician:id,name',
            'branch',
        ]);

        if ($user->role !== 'super_admin') {
            $query->where('branch_id', $user->branch_id);
        }

        $transaction = $query->findOrFail($id);

        return $this->successResponse(['transaction' => $transaction]);
    }

    public function editMeta(int $id, Request $request)
    {
        if ($request->user()->role !== 'super_admin') {
            return $this->errorResponse('Hanya Super Admin yang dapat mengedit transaksi.', [], 403);
        }

        $transaction = Transaction::with(['customer', 'cashier', 'branch'])->findOrFail($id);
        $transaction->setRelation(
            'items',
            $transaction->items()->withTrashed()->with(['barber:id,name', 'nailTechnician:id,name'])->get()
        );

        $barbers = User::where('role', 'barber')
            ->where('is_active', true)
            ->when($transaction->branch_id, fn ($q) => $q->where('branch_id', $transaction->branch_id))
            ->select('id', 'name', 'commission_rate')
            ->orderBy('name')
            ->get();

        $nailTechnicians = User::where('role', 'nail_technician')
            ->where('is_active', true)
            ->when($transaction->branch_id, fn ($q) => $q->where('branch_id', $transaction->branch_id))
            ->select('id', 'name', 'commission_rate')
            ->orderBy('name')
            ->get();

        return $this->successResponse([
            'transaction' => $transaction,
            'barbers' => $barbers,
            'nail_technicians' => $nailTechnicians,
        ]);
    }

    public function update(int $id, Request $request)
    {
        $user = $request->user();
        if ($user->role !== 'super_admin') {
            return $this->errorResponse('Hanya Super Admin yang dapat mengedit transaksi.', [], 403);
        }

        $validated = $request->validate([
            'items' => ['required', 'array'],
            'items.*.id' => ['required', 'integer', 'exists:transaction_items,id'],
            'items.*.barber_id' => ['nullable', 'integer', 'exists:users,id'],
            'items.*.nail_technician_id' => ['nullable', 'integer', 'exists:users,id'],
        ]);

        $transaction = Transaction::with('items')->findOrFail($id);

        DB::transaction(function () use ($transaction, $validated, $user) {
            $totalCommission = 0;

            foreach ($validated['items'] as $itemData) {
                /** @var TransactionItem|null $item */
                $item = $transaction->items->firstWhere('id', $itemData['id']);

                if (!$item || $item->item_type !== 'service') {
                    $totalCommission += (float) ($item->commission_amount ?? 0) + (float) ($item->nail_commission_amount ?? 0);
                    continue;
                }

                $barberId = $itemData['barber_id'] ?? null;
                $commissionRate = 0;
                $commissionAmount = 0;

                if ($barberId) {
                    $barber = User::find($barberId);
                    if ($barber) {
                        $commissionRate = (float) $barber->commission_rate;
                        $commissionAmount = (float) $item->total_price * ($commissionRate / 100);
                    }
                }

                $nailTechId = $itemData['nail_technician_id'] ?? null;
                $nailCommissionRate = 0;
                $nailCommissionAmount = 0;

                if ($nailTechId) {
                    $nailTech = User::find($nailTechId);
                    if ($nailTech) {
                        $nailCommissionRate = (float) $nailTech->commission_rate;
                        $nailCommissionAmount = (float) $item->total_price * ($nailCommissionRate / 100);
                    }
                }

                $item->update([
                    'barber_id' => $barberId,
                    'commission_rate' => $commissionRate,
                    'commission_amount' => $commissionAmount,
                    'nail_technician_id' => $nailTechId,
                    'nail_commission_rate' => $nailCommissionRate,
                    'nail_commission_amount' => $nailCommissionAmount,
                ]);

                $totalCommission += $commissionAmount + $nailCommissionAmount;
            }

            $editNote = '[EDITED by superadmin (' . $user->name . ') pada ' . now()->format('d/m/Y H:i') . ']';
            $existingNotes = $transaction->notes ? $transaction->notes . ' ' : '';
            $transaction->update([
                'total_commission' => $totalCommission,
                'notes' => $existingNotes . $editNote,
            ]);
        });

        Log::info('Transaction edited via API by superadmin', [
            'transaction_id' => $transaction->id,
            'editor_id' => $user->id,
        ]);

        return $this->successResponse([
            'transaction' => $transaction->fresh(['customer:id,name,phone', 'cashier:id,name', 'items.barber:id,name', 'items.nailTechnician:id,name']),
        ], 'Transaksi berhasil diperbarui. Komisi barber telah dihitung ulang.');
    }

    public function destroy(int $id, Request $request)
    {
        $user = $request->user();
        if (!$user->hasRole(['super_admin', 'admin', 'manager'])) {
            return $this->errorResponse('Anda tidak memiliki akses untuk menghapus transaksi.', [], 403);
        }

        $transaction = Transaction::findOrFail($id);
        $transaction->items()->delete();
        $transaction->delete();

        return $this->successResponse([], 'Transaksi berhasil dihapus.');
    }
}
