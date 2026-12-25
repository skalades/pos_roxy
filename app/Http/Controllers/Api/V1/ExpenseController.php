<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\CashOperation;
use App\Models\Shift;
use Illuminate\Http\Request;

class ExpenseController extends ApiController
{
    public function index(Request $request)
    {
        $user = $request->user();
        $expenses = CashOperation::where('branch_id', $user->branch_id)
            ->where('type', 'cash_out')
            ->whereBetween('created_at', [now()->startOfDay(), now()->endOfDay()])
            ->with(['user:id,name', 'shift:id,status,opened_at,closed_at'])
            ->orderBy('created_at', 'desc')
            ->get();

        $activeShift = Shift::where('user_id', $user->id)
            ->where('status', 'open')
            ->first();

        return $this->successResponse([
            'expenses' => $expenses,
            'active_shift' => $activeShift,
        ]);
    }

    public function store(Request $request)
    {
        $validated = $request->validate([
            'amount' => 'required|numeric|min:1',
            'reason' => 'required|string|max:255',
            'notes' => 'nullable|string',
        ]);

        $user = $request->user();
        $activeShift = Shift::where('user_id', $user->id)
            ->where('status', 'open')
            ->first();

        if (!$activeShift) {
            return $this->errorResponse('Anda harus membuka shift terlebih dahulu sebelum mencatat pengeluaran.', [], 409);
        }

        $expense = CashOperation::create([
            'branch_id' => $user->branch_id,
            'shift_id' => $activeShift->id,
            'user_id' => $user->id,
            'type' => 'cash_out',
            'amount' => $validated['amount'],
            'reason' => $validated['reason'],
            'notes' => $validated['notes'] ?? null,
            'status' => 'completed',
        ]);

        return $this->successResponse([
            'expense' => $expense->load(['user:id,name', 'shift:id,status,opened_at,closed_at']),
        ], 'Pengeluaran berhasil dicatat.', 201);
    }

    public function destroy(CashOperation $expense)
    {
        if ($expense->type !== 'cash_out') {
            return $this->errorResponse('Tindakan tidak diizinkan.', [], 403);
        }

        if ($expense->shift && $expense->shift->status === 'closed') {
            return $this->errorResponse('Tidak dapat menghapus pengeluaran pada shift yang sudah ditutup.', [], 409);
        }

        $expense->delete();

        return $this->successResponse([], 'Catatan pengeluaran berhasil dihapus.');
    }
}
