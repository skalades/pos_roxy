<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Requests\StoreBranchRequest;
use App\Http\Requests\StoreUserRequest;
use App\Http\Requests\UpdateBranchRequest;
use App\Http\Requests\UpdateUserRequest;
use App\Models\Branch;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Hash;

class ManagementController extends ApiController
{
    // ── Branches ────────────────────────────────────────────────

    public function branches(Request $request)
    {
        $query = Branch::query()->with('manager:id,name');

        if ($request->filled('search')) {
            $search = $request->get('search');
            $query->where(function ($sub) use ($search) {
                $sub->where('name', 'like', "%{$search}%")
                    ->orWhere('code', 'like', "%{$search}%")
                    ->orWhere('address', 'like', "%{$search}%");
            });
        }

        $perPage = min(max((int) $request->input('per_page', 15), 5), 50);
        $paginator = $query->latest()->paginate($perPage);

        return $this->successResponse([
            'items' => $paginator->items(),
            'meta' => [
                'current_page' => $paginator->currentPage(),
                'last_page' => $paginator->lastPage(),
                'per_page' => $paginator->perPage(),
                'total' => $paginator->total(),
            ],
            'managers' => User::whereIn('role', ['admin', 'manager'])->orderBy('name')->get(['id', 'name']),
        ]);
    }

    public function storeBranch(StoreBranchRequest $request)
    {
        $branch = Branch::create($request->validated());

        return $this->successResponse(['branch' => $branch->load('manager:id,name')], 'Cabang berhasil ditambahkan.', 201);
    }

    public function updateBranch(UpdateBranchRequest $request, Branch $branch)
    {
        $branch->update($request->validated());

        return $this->successResponse(['branch' => $branch->fresh('manager:id,name')], 'Cabang berhasil diperbarui.');
    }

    public function destroyBranch(Branch $branch)
    {
        if ($branch->users()->count() > 0) {
            return $this->errorResponse('Tidak dapat menghapus cabang yang masih memiliki staff.', [], 409);
        }

        if ($branch->shifts()->count() > 0) {
            return $this->errorResponse('Tidak dapat menghapus cabang yang sudah memiliki data transaksi/shift.', [], 409);
        }

        $branch->delete();

        return $this->successResponse([], 'Cabang berhasil dihapus.');
    }

    // ── Users ───────────────────────────────────────────────────

    public function users(Request $request)
    {
        $query = User::query()->with('branch:id,name');

        if ($request->filled('search')) {
            $search = $request->get('search');
            $query->where(function ($sub) use ($search) {
                $sub->where('name', 'like', "%{$search}%")
                    ->orWhere('email', 'like', "%{$search}%")
                    ->orWhere('phone', 'like', "%{$search}%");
            });
        }

        if ($request->filled('role')) {
            $query->where('role', $request->get('role'));
        }

        if ($request->filled('branch_id')) {
            $query->where('branch_id', $request->get('branch_id'));
        }

        $perPage = min(max((int) $request->input('per_page', 15), 5), 50);
        $paginator = $query->latest()->paginate($perPage);

        return $this->successResponse([
            'items' => $paginator->items(),
            'meta' => [
                'current_page' => $paginator->currentPage(),
                'last_page' => $paginator->lastPage(),
                'per_page' => $paginator->perPage(),
                'total' => $paginator->total(),
            ],
            'branches' => Branch::orderBy('name')->get(['id', 'name']),
            'roles' => [
                ['label' => 'Super Admin', 'value' => 'super_admin'],
                ['label' => 'Admin', 'value' => 'admin'],
                ['label' => 'Manager', 'value' => 'manager'],
                ['label' => 'Cashier', 'value' => 'cashier'],
                ['label' => 'Barber', 'value' => 'barber'],
                ['label' => 'Nail Technician', 'value' => 'nail_technician'],
            ],
        ]);
    }

    public function storeUser(StoreUserRequest $request)
    {
        $user = User::create([
            'name' => $request->name,
            'email' => $request->email,
            'phone' => $request->phone,
            'role' => $request->role,
            'branch_id' => $request->branch_id,
            'password' => Hash::make($request->password),
            'commission_rate' => $request->commission_rate ?? 0,
            'monthly_salary' => $request->monthly_salary ?? 0,
            'hire_date' => $request->hire_date,
            'work_start_time' => $request->work_start_time,
            'work_end_time' => $request->work_end_time,
            'is_active' => $request->is_active ?? true,
        ]);

        return $this->successResponse(['user' => $user->load('branch:id,name')], 'User berhasil ditambahkan.', 201);
    }

    public function updateUser(UpdateUserRequest $request, User $user)
    {
        $data = $request->only([
            'name', 'email', 'phone', 'role', 'branch_id',
            'commission_rate', 'monthly_salary', 'hire_date',
            'work_start_time', 'work_end_time', 'is_active',
        ]);

        if ($request->filled('password')) {
            $data['password'] = Hash::make($request->password);
        }

        $user->update($data);

        return $this->successResponse(['user' => $user->fresh('branch:id,name')], 'User berhasil diperbarui.');
    }

    public function destroyUser(Request $request, User $user)
    {
        if ($request->user()->id === $user->id) {
            return $this->errorResponse('Anda tidak dapat menghapus akun Anda sendiri.', [], 409);
        }

        $user->delete();

        return $this->successResponse([], 'User berhasil dihapus.');
    }
}
