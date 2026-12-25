<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Branch;
use App\Models\Promotion;
use App\Models\Setting;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Storage;

class SettingController extends ApiController
{
    public function index()
    {
        return $this->successResponse([
            'settings' => Setting::all()->pluck('value', 'key'),
            'branches' => Branch::orderBy('name')->get(),
            'promotions' => Promotion::with('branch:id,name')->latest()->get(),
        ]);
    }

    public function updateBranding(Request $request)
    {
        $validated = $request->validate([
            'app_name' => 'nullable|string|max:50',
            'app_logo' => 'nullable|image|max:2048',
            'receipt_logo' => 'nullable|image|max:2048',
            'app_website' => 'nullable|string|max:100',
            'app_instagram' => 'nullable|string|max:100',
            'app_whatsapp' => 'nullable|string|max:50',
        ]);

        Setting::set('app_name', $validated['app_name'] ?? null, 'ui');
        Setting::set('app_website', $validated['app_website'] ?? null, 'ui');
        Setting::set('app_instagram', $validated['app_instagram'] ?? null, 'ui');
        Setting::set('app_whatsapp', $validated['app_whatsapp'] ?? null, 'ui');

        if ($request->hasFile('app_logo')) {
            $oldLogo = Setting::get('app_logo');
            if ($oldLogo) {
                $cleanPath = ltrim(str_replace(Storage::url(''), '', $oldLogo), '/');
                Storage::disk('public')->delete($cleanPath);
            }
            $path = $request->file('app_logo')->store('logos', 'public');
            Setting::set('app_logo', Storage::disk('public')->url($path), 'ui');
        }

        if ($request->hasFile('receipt_logo')) {
            $oldReceiptLogo = Setting::get('receipt_logo');
            if ($oldReceiptLogo) {
                $cleanPath = ltrim(str_replace(Storage::url(''), '', $oldReceiptLogo), '/');
                Storage::disk('public')->delete($cleanPath);
            }
            $path = $request->file('receipt_logo')->store('logos', 'public');
            Setting::set('receipt_logo', Storage::disk('public')->url($path), 'ui');
        }

        return $this->successResponse([
            'settings' => Setting::all()->pluck('value', 'key'),
            'app_settings' => $this->getAppSettings(),
        ], 'Pengaturan tampilan berhasil diperbarui!');
    }

    public function deleteLogo(Request $request)
    {
        $validated = $request->validate([
            'type' => 'required|in:app_logo,receipt_logo',
        ]);

        $key = $validated['type'];
        $oldLogo = Setting::get($key);

        if ($oldLogo) {
            $cleanPath = ltrim(str_replace(Storage::url(''), '', $oldLogo), '/');
            Storage::disk('public')->delete($cleanPath);
            Setting::set($key, null, 'ui');
        }

        return $this->successResponse([
            'app_settings' => $this->getAppSettings(),
        ], 'Logo berhasil dihapus!');
    }

    public function updateBranch(Request $request, Branch $branch)
    {
        $validated = $request->validate([
            'name' => 'sometimes|required|string|max:255',
            'phone' => 'nullable|string',
            'email' => 'nullable|email',
            'address' => 'nullable|string',
            'timezone' => 'nullable|string',
            'opening_time' => 'nullable|string',
            'closing_time' => 'nullable|string',
            'website' => 'nullable|string|max:100',
            'instagram' => 'nullable|string|max:100',
            'whatsapp' => 'nullable|string|max:50',
            'latitude' => 'nullable|numeric',
            'longitude' => 'nullable|numeric',
            'geofence_radius' => 'nullable|numeric',
            'require_attendance_for_shift' => 'nullable|boolean',
            'tax_rate' => 'sometimes|required|numeric|min:0|max:100',
            'enable_tax' => 'nullable|boolean',
            'late_penalty_amount' => 'nullable|numeric|min:0',
            'enable_attendance_deduction' => 'nullable|boolean',
            'late_penalty_interval' => 'nullable|integer|min:1|max:120',
            'late_penalty_per_interval' => 'nullable|numeric|min:0',
            'late_penalty_per_minute' => 'nullable|numeric|min:0',
            'late_grace_period_minutes' => 'nullable|integer|min:0|max:60',
            'late_penalty_apply_from' => 'nullable|date',
            'enable_absent_penalty' => 'nullable|boolean',
            'absent_penalty_amount' => 'nullable|numeric|min:0',
            'receipt_logo' => 'nullable|image|max:2048',
            'remove_receipt_logo' => 'nullable|boolean',
        ]);

        if ($request->boolean('remove_receipt_logo')) {
            if ($branch->receipt_logo) {
                $cleanPath = ltrim(str_replace(Storage::url(''), '', $branch->receipt_logo), '/');
                Storage::disk('public')->delete($cleanPath);
            }
            $validated['receipt_logo'] = null;
        } elseif ($request->hasFile('receipt_logo')) {
            if ($branch->receipt_logo) {
                $cleanPath = ltrim(str_replace(Storage::url(''), '', $branch->receipt_logo), '/');
                Storage::disk('public')->delete($cleanPath);
            }
            $path = $request->file('receipt_logo')->store('logos/branches', 'public');
            $validated['receipt_logo'] = Storage::disk('public')->url($path);
        }

        unset($validated['remove_receipt_logo']);
        $branch->update($validated);

        return $this->successResponse(['branch' => $branch->fresh()], 'Pengaturan cabang berhasil diperbarui!');
    }

    public function updateLoyalty(Request $request)
    {
        $validated = $request->validate([
            'member_discount_rate' => 'required|numeric|min:0|max:100',
        ]);

        Setting::set('member_discount_rate', $validated['member_discount_rate'], 'loyalty');

        return $this->successResponse([
            'member_discount_rate' => (float) $validated['member_discount_rate'],
        ], 'Pengaturan loyalitas berhasil diperbarui!');
    }

    // ── Promotions ──────────────────────────────────────────────

    public function storePromotion(Request $request)
    {
        $validated = $request->validate([
            'name' => 'required|string|max:255',
            'discount_type' => 'required|in:percentage,fixed',
            'discount_value' => 'required|numeric|min:0',
            'start_date' => 'required|date',
            'end_date' => 'required|date|after:start_date',
            'branch_id' => 'nullable|exists:branches,id',
            'is_active' => 'required|boolean',
        ]);

        $promotion = Promotion::create($validated);

        return $this->successResponse(['promotion' => $promotion->load('branch:id,name')], 'Promosi berhasil dibuat!', 201);
    }

    public function updatePromotion(Request $request, Promotion $promotion)
    {
        $validated = $request->validate([
            'name' => 'required|string|max:255',
            'discount_type' => 'required|in:percentage,fixed',
            'discount_value' => 'required|numeric|min:0',
            'start_date' => 'required|date',
            'end_date' => 'required|date|after:start_date',
            'branch_id' => 'nullable|exists:branches,id',
            'is_active' => 'required|boolean',
        ]);

        $promotion->update($validated);

        return $this->successResponse(['promotion' => $promotion->fresh('branch:id,name')], 'Promosi berhasil diperbarui!');
    }

    public function destroyPromotion(Promotion $promotion)
    {
        $promotion->delete();

        return $this->successResponse([], 'Promosi berhasil dihapus!');
    }
}
