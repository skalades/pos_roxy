<?php

namespace App\Http\Controllers;

use App\Models\Service;
use App\Models\Category;
use App\Models\Branch;
use Illuminate\Http\Request;
use Inertia\Inertia;
use Inertia\Response;
use Illuminate\Http\RedirectResponse;

class ServiceController extends Controller
{
    public function index(Request $request): Response
    {
        $this->authorizeAccess();

        $user = $request->user();
        $query = Service::query()->with(['category', 'branch']);

        // Restrictions for branch managers and cashiers
        if (in_array($user->role, ['manager', 'admin', 'cashier'])) {
            $query->where(function($q) use ($user) {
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

        return Inertia::render('Services/Index', [
            'services' => $query->latest()->get(),
            'categories' => Category::where('type', 'service')->get(),
            'branches' => Branch::all(),
            'filters' => $request->only(['search', 'category_id', 'branch_id']),
        ]);
    }

    public function store(Request $request): RedirectResponse
    {
        $this->authorizeAccess();

        $validated = $request->validate([
            'branch_id' => 'nullable|exists:branches,id',
            'category_id' => 'required|exists:categories,id',
            'name' => 'required|string|max:255',
            'description' => 'nullable|string',
            'price' => 'required|numeric|min:0',
            'duration_minutes' => 'required|integer|min:1',
            // commission_rate disimpan sebagai referensi, TIDAK dipakai untuk kalkulasi transaksi.
            // Komisi transaksi dihitung dari users.commission_rate (setting per barber).
            'commission_rate' => 'nullable|numeric|min:0|max:100',
            'is_active' => 'boolean',
            'requires_barber' => 'boolean',
            'requires_nail_technician' => 'boolean',
            'image' => 'nullable|string',
        ]);

        $validated['requires_barber'] = $request->boolean('requires_barber', true);
        $validated['requires_nail_technician'] = $request->boolean('requires_nail_technician', false);

        Service::create($validated);

        return redirect()->back()->with('success', 'Layanan berhasil ditambahkan.');
    }

    public function update(Request $request, Service $service): RedirectResponse
    {
        $this->authorizeAccess();

        $validated = $request->validate([
            'branch_id' => 'nullable|exists:branches,id',
            'category_id' => 'required|exists:categories,id',
            'name' => 'required|string|max:255',
            'description' => 'nullable|string',
            'price' => 'required|numeric|min:0',
            'duration_minutes' => 'required|integer|min:1',
            // commission_rate disimpan sebagai referensi, TIDAK dipakai untuk kalkulasi transaksi.
            // Komisi transaksi dihitung dari users.commission_rate (setting per barber).
            'commission_rate' => 'nullable|numeric|min:0|max:100',
            'is_active' => 'boolean',
            'requires_barber' => 'boolean',
            'requires_nail_technician' => 'boolean',
            'image' => 'nullable|string',
        ]);

        $validated['requires_barber'] = $request->boolean('requires_barber', true);
        $validated['requires_nail_technician'] = $request->boolean('requires_nail_technician', false);

        $service->update($validated);

        return redirect()->back()->with('success', 'Layanan berhasil diperbarui.');
    }

    public function destroy(Service $service): RedirectResponse
    {
        $this->authorizeAccess();

        $service->delete();

        return redirect()->back()->with('success', 'Layanan berhasil dihapus.');
    }

    private function authorizeAccess()
    {
        $role = auth()->user()->role;
        if (!in_array($role, ['super_admin', 'manager', 'admin', 'cashier'])) {
            abort(403, 'Unauthorized action.');
        }
    }
}
