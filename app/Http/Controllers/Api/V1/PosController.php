<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Requests\StoreTransactionRequest;
use App\Models\Category;
use App\Models\Customer;
use App\Models\Product;
use App\Models\Promotion;
use App\Models\Service;
use App\Models\Setting;
use App\Models\Shift;
use App\Models\User;
use App\Services\TransactionService;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Log;

class PosController extends ApiController
{
    public function __construct(
        private TransactionService $transactionService
    ) {}

    public function init(Request $request)
    {
        $user = $request->user();
        $shift = Shift::where('user_id', $user->id)
            ->where('status', 'open')
            ->first();

        if (!$shift) {
            return $this->errorResponse('Anda harus membuka shift terlebih dahulu.', [
                'shift' => ['Shift belum dibuka.'],
            ], 409);
        }

        $branchId = $user->branch_id;

        $services = Service::where(function ($query) use ($branchId) {
                $query->where('branch_id', $branchId)
                      ->orWhereNull('branch_id');
            })
            ->where('is_active', true)
            ->orderBy('name')
            ->get();

        $barbers = User::where('branch_id', $branchId)
            ->where('role', 'barber')
            ->where('is_active', true)
            ->select(['id', 'branch_id', 'name', 'role', 'avatar', 'commission_rate', 'is_active'])
            ->orderBy('name')
            ->get();

        $nailTechnicians = User::where('branch_id', $branchId)
            ->where('role', 'nail_technician')
            ->where('is_active', true)
            ->select(['id', 'branch_id', 'name', 'role', 'avatar', 'commission_rate', 'is_active'])
            ->orderBy('name')
            ->get();

        $categories = Category::where('is_active', true)->orderBy('name')->get();

        $branch = $user->branch;
        $taxRate = $branch ? (float) $branch->tax_rate : 10.00;
        $enableTax = $branch ? (bool) $branch->enable_tax : true;
        $memberDiscountRate = (float) Setting::get('member_discount_rate', 0);

        $activePromotions = Promotion::where('is_active', true)
            ->where(function ($q) use ($branchId) {
                $q->where('branch_id', $branchId)
                  ->orWhereNull('branch_id');
            })
            ->where('start_date', '<=', now())
            ->where('end_date', '>=', now())
            ->get();

        return $this->successResponse([
            'services' => $services,
            'categories' => $categories,
            'barbers' => $barbers,
            'nail_technicians' => $nailTechnicians,
            'current_shift' => $shift,
            'tax_rate' => $taxRate,
            'enable_tax' => $enableTax,
            'member_discount_rate' => $memberDiscountRate,
            'active_promotions' => $activePromotions,
            'branch' => $branch,
        ]);
    }

    public function searchProducts(Request $request)
    {
        $branchId = $request->user()->branch_id;
        $query = Product::where(function ($q) use ($branchId) {
                $q->where('branch_id', $branchId)
                  ->orWhereNull('branch_id');
            })
            ->where('is_active', true);

        if ($request->filled('search')) {
            $search = $request->get('search');
            $query->where(function ($q) use ($search) {
                $q->where('name', 'like', "%{$search}%")
                  ->orWhere('barcode', 'like', "%{$search}%");
            });
        }

        if ($request->filled('category_id')) {
            $query->where('category_id', $request->category_id);
        }

        return $this->successResponse([
            'products' => $query->orderBy('name')->take(50)->get(),
        ]);
    }

    public function searchCustomers(Request $request)
    {
        $branchId = $request->user()->branch_id;

        $query = Customer::select(['id', 'branch_id', 'name', 'phone', 'email', 'is_active'])
            ->where('is_active', true)
            ->where(function ($q) use ($branchId) {
                $q->where('branch_id', $branchId)
                  ->orWhereNull('branch_id');
            })
            ->withCount(['transactions' => fn ($q) => $q->where('status', 'completed')]);

        if ($request->filled('search')) {
            $search = $request->get('search');
            $query->where(function ($q) use ($search) {
                $q->where('name', 'like', "%{$search}%")
                  ->orWhere('phone', 'like', "%{$search}%");
            });
        }

        return $this->successResponse([
            'customers' => $query->orderBy('name')->take(50)->get(),
        ]);
    }

    public function storeCustomer(Request $request)
    {
        $validated = $request->validate([
            'name' => 'required|string|max:255',
            'phone' => 'nullable|string|max:20',
            'email' => 'nullable|email|max:255',
            'address' => 'nullable|string',
        ]);

        $customer = Customer::create([
            'branch_id' => $request->user()->branch_id,
            'created_by' => $request->user()->id,
            'name' => $validated['name'],
            'phone' => $validated['phone'] ?? null,
            'email' => $validated['email'] ?? null,
            'address' => $validated['address'] ?? null,
            'is_active' => true,
        ]);

        return $this->successResponse([
            'customer' => $customer,
        ], 'Pelanggan ' . $customer->name . ' berhasil ditambahkan!', 201);
    }

    public function storeTransaction(StoreTransactionRequest $request)
    {
        $validated = $request->validated();

        try {
            $user = $request->user();
            $shift = Shift::where('user_id', $user->id)
                ->where('status', 'open')
                ->first();

            if (!$shift) {
                return $this->errorResponse('Anda harus membuka shift terlebih dahulu.', [], 409);
            }

            $transaction = $this->transactionService->processTransaction($validated, $user, $shift);
            $transaction->load([
                'customer:id,name,phone',
                'cashier:id,name',
                'items.barber:id,name',
                'items.nailTechnician:id,name',
                'branch',
            ]);

            return $this->successResponse([
                'transaction' => $transaction,
            ], 'Transaksi berhasil disimpan! No: ' . $transaction->transaction_number, 201);
        } catch (\Exception $e) {
            Log::error('API POS Transaction Failed: ' . $e->getMessage(), [
                'user_id' => $request->user()->id,
            ]);

            return $this->errorResponse('Gagal menyimpan transaksi: ' . $e->getMessage(), [], 500);
        }
    }
}
