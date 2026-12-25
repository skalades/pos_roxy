<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Branch;
use App\Models\Category;
use App\Models\Product;
use App\Models\ProductStockLog;
use App\Models\Service;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Gate;

class CatalogController extends ApiController
{
    private function authorizeCatalogAccess(Request $request): bool
    {
        return in_array($request->user()->role, ['super_admin', 'manager', 'admin', 'cashier']);
    }

    // ── Categories ──────────────────────────────────────────────

    public function categories(Request $request)
    {
        if (!$this->authorizeCatalogAccess($request)) {
            return $this->errorResponse('Unauthorized action.', [], 403);
        }

        $query = Category::query();

        if ($request->filled('search')) {
            $query->where('name', 'like', '%' . $request->search . '%');
        }

        if ($request->filled('type')) {
            $query->where('type', $request->type);
        }

        return $this->successResponse([
            'categories' => $query->latest()->get(),
        ]);
    }

    public function storeCategory(Request $request)
    {
        if (!$this->authorizeCatalogAccess($request)) {
            return $this->errorResponse('Unauthorized action.', [], 403);
        }

        $validated = $request->validate([
            'name' => 'required|string|max:255',
            'type' => 'required|in:service,product',
            'description' => 'nullable|string',
            'is_active' => 'boolean',
        ]);

        $category = Category::create($validated);

        return $this->successResponse(['category' => $category], 'Kategori berhasil ditambahkan.', 201);
    }

    public function updateCategory(Request $request, Category $category)
    {
        if (!$this->authorizeCatalogAccess($request)) {
            return $this->errorResponse('Unauthorized action.', [], 403);
        }

        $validated = $request->validate([
            'name' => 'required|string|max:255',
            'type' => 'required|in:service,product',
            'description' => 'nullable|string',
            'is_active' => 'boolean',
        ]);

        $category->update($validated);

        return $this->successResponse(['category' => $category], 'Kategori berhasil diperbarui.');
    }

    public function destroyCategory(Request $request, Category $category)
    {
        if (!$this->authorizeCatalogAccess($request)) {
            return $this->errorResponse('Unauthorized action.', [], 403);
        }

        if ($category->services()->exists() || $category->products()->exists()) {
            return $this->errorResponse('Kategori tidak dapat dihapus karena masih digunakan oleh layanan atau produk.', [], 409);
        }

        $category->delete();

        return $this->successResponse([], 'Kategori berhasil dihapus.');
    }

    // ── Services ────────────────────────────────────────────────

    public function services(Request $request)
    {
        if (!$this->authorizeCatalogAccess($request)) {
            return $this->errorResponse('Unauthorized action.', [], 403);
        }

        $user = $request->user();
        $query = Service::query()->with(['category', 'branch']);

        if (in_array($user->role, ['manager', 'admin', 'cashier'])) {
            $query->where(function ($q) use ($user) {
                $q->where('branch_id', $user->branch_id)
                  ->orWhereNull('branch_id');
            });
        }

        if ($request->filled('search')) {
            $query->where('name', 'like', '%' . $request->search . '%');
        }

        if ($request->filled('category_id')) {
            $query->where('category_id', $request->category_id);
        }

        if ($request->filled('branch_id')) {
            if ($request->branch_id === 'global') {
                $query->whereNull('branch_id');
            } else {
                $query->where('branch_id', $request->branch_id);
            }
        }

        return $this->successResponse([
            'services' => $query->latest()->get(),
            'categories' => Category::where('type', 'service')->get(),
            'branches' => Branch::all(['id', 'name']),
        ]);
    }

    public function storeService(Request $request)
    {
        if (!$this->authorizeCatalogAccess($request)) {
            return $this->errorResponse('Unauthorized action.', [], 403);
        }

        $validated = $request->validate([
            'branch_id' => 'nullable|exists:branches,id',
            'category_id' => 'required|exists:categories,id',
            'name' => 'required|string|max:255',
            'description' => 'nullable|string',
            'price' => 'required|numeric|min:0',
            'duration_minutes' => 'required|integer|min:1',
            'commission_rate' => 'nullable|numeric|min:0|max:100',
            'is_active' => 'boolean',
            'requires_barber' => 'boolean',
            'requires_nail_technician' => 'boolean',
            'image' => 'nullable|string',
        ]);

        $validated['requires_barber'] = $request->boolean('requires_barber', true);
        $validated['requires_nail_technician'] = $request->boolean('requires_nail_technician', false);

        $service = Service::create($validated);

        return $this->successResponse(['service' => $service->load(['category', 'branch'])], 'Layanan berhasil ditambahkan.', 201);
    }

    public function updateService(Request $request, Service $service)
    {
        if (!$this->authorizeCatalogAccess($request)) {
            return $this->errorResponse('Unauthorized action.', [], 403);
        }

        $validated = $request->validate([
            'branch_id' => 'nullable|exists:branches,id',
            'category_id' => 'required|exists:categories,id',
            'name' => 'required|string|max:255',
            'description' => 'nullable|string',
            'price' => 'required|numeric|min:0',
            'duration_minutes' => 'required|integer|min:1',
            'commission_rate' => 'nullable|numeric|min:0|max:100',
            'is_active' => 'boolean',
            'requires_barber' => 'boolean',
            'requires_nail_technician' => 'boolean',
            'image' => 'nullable|string',
        ]);

        $validated['requires_barber'] = $request->boolean('requires_barber', true);
        $validated['requires_nail_technician'] = $request->boolean('requires_nail_technician', false);

        $service->update($validated);

        return $this->successResponse(['service' => $service->load(['category', 'branch'])], 'Layanan berhasil diperbarui.');
    }

    public function destroyService(Request $request, Service $service)
    {
        if (!$this->authorizeCatalogAccess($request)) {
            return $this->errorResponse('Unauthorized action.', [], 403);
        }

        $service->delete();

        return $this->successResponse([], 'Layanan berhasil dihapus.');
    }

    // ── Products ────────────────────────────────────────────────

    public function products(Request $request)
    {
        Gate::authorize('manage', Product::class);

        $user = $request->user();
        $query = Product::query()->with(['category', 'branch']);

        if (in_array($user->role, ['manager', 'admin', 'cashier'])) {
            $query->where('branch_id', $user->branch_id);
        }

        if ($request->filled('search')) {
            $query->where(function ($q) use ($request) {
                $q->where('name', 'like', '%' . $request->search . '%')
                  ->orWhere('barcode', 'like', '%' . $request->search . '%');
            });
        }

        if ($request->filled('category_id')) {
            $query->where('category_id', $request->category_id);
        }

        return $this->successResponse([
            'products' => $query->latest()->get(),
            'categories' => Category::where('type', 'product')->get(),
            'branches' => $user->role === 'super_admin' ? Branch::all(['id', 'name']) : Branch::where('id', $user->branch_id)->get(['id', 'name']),
        ]);
    }

    public function storeProduct(Request $request)
    {
        Gate::authorize('manage', Product::class);

        $validated = $request->validate([
            'branch_id' => 'required|exists:branches,id',
            'category_id' => 'required|exists:categories,id',
            'name' => 'required|string|max:255',
            'description' => 'nullable|string',
            'price' => 'required|numeric|min:0',
            'cost_price' => 'required|numeric|min:0',
            'stock_quantity' => 'required|integer|min:0',
            'min_stock_level' => 'required|integer|min:0',
            'barcode' => 'nullable|string|max:255',
            'is_active' => 'boolean',
            'image' => 'nullable|string',
        ]);

        $product = DB::transaction(function () use ($validated, $request) {
            $product = Product::create($validated);

            if ($product->stock_quantity > 0) {
                ProductStockLog::create([
                    'product_id' => $product->id,
                    'user_id' => $request->user()->id,
                    'type' => 'in',
                    'quantity' => $product->stock_quantity,
                    'old_stock' => 0,
                    'new_stock' => $product->stock_quantity,
                    'reason' => 'Stok awal saat pembuatan produk',
                ]);
            }

            return $product;
        });

        return $this->successResponse(['product' => $product->load(['category', 'branch'])], 'Produk berhasil ditambahkan.', 201);
    }

    public function updateProduct(Request $request, Product $product)
    {
        Gate::authorize('manage', Product::class);

        $validated = $request->validate([
            'branch_id' => 'required|exists:branches,id',
            'category_id' => 'required|exists:categories,id',
            'name' => 'required|string|max:255',
            'description' => 'nullable|string',
            'price' => 'required|numeric|min:0',
            'cost_price' => 'required|numeric|min:0',
            'stock_quantity' => 'required|integer|min:0',
            'min_stock_level' => 'required|integer|min:0',
            'barcode' => 'nullable|string|max:255',
            'is_active' => 'boolean',
            'image' => 'nullable|string',
        ]);

        DB::transaction(function () use ($product, $validated, $request) {
            $oldStock = $product->stock_quantity;
            $newStock = (int) $validated['stock_quantity'];

            if ($oldStock !== $newStock) {
                ProductStockLog::create([
                    'product_id' => $product->id,
                    'user_id' => $request->user()->id,
                    'type' => 'adjustment',
                    'quantity' => $newStock - $oldStock,
                    'old_stock' => $oldStock,
                    'new_stock' => $newStock,
                    'reason' => 'Manual update via mobile app',
                ]);
            }

            $product->update($validated);
        });

        return $this->successResponse(['product' => $product->fresh(['category', 'branch'])], 'Produk berhasil diperbarui.');
    }

    public function adjustStock(Request $request, Product $product)
    {
        Gate::authorize('manage', Product::class);

        $validated = $request->validate([
            'adjustment' => 'required|integer',
            'reason' => 'nullable|string|max:255',
        ]);

        try {
            DB::transaction(function () use ($product, $validated, $request) {
                $oldStock = $product->stock_quantity;
                $adjustment = (int) $validated['adjustment'];
                $newStock = $oldStock + $adjustment;

                if ($newStock < 0) {
                    throw new \Exception('Stok tidak boleh kurang dari nol.');
                }

                ProductStockLog::create([
                    'product_id' => $product->id,
                    'user_id' => $request->user()->id,
                    'type' => $adjustment > 0 ? 'in' : 'out',
                    'quantity' => $adjustment,
                    'old_stock' => $oldStock,
                    'new_stock' => $newStock,
                    'reason' => $validated['reason'] ?? 'Stock adjustment',
                ]);

                $product->update(['stock_quantity' => $newStock]);
            });

            return $this->successResponse(['product' => $product->fresh(['category', 'branch'])], 'Stok berhasil disesuaikan.');
        } catch (\Exception $e) {
            return $this->errorResponse($e->getMessage());
        }
    }

    public function destroyProduct(Product $product)
    {
        Gate::authorize('manage', Product::class);

        $product->delete();

        return $this->successResponse([], 'Produk berhasil dihapus.');
    }
}
