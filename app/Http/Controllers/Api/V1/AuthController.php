<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\User;
use App\Services\UserService;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Hash;
use Illuminate\Validation\Rules\Password;

class AuthController extends ApiController
{
    public function __construct(
        private UserService $userService
    ) {}

    public function login(Request $request)
    {
        $validated = $request->validate([
            'email' => ['required', 'email'],
            'password' => ['required', 'string'],
            'device_name' => ['nullable', 'string', 'max:100'],
        ]);

        $user = User::with('branch')->where('email', $validated['email'])->first();

        if (!$user || !Hash::check($validated['password'], $user->password)) {
            return $this->errorResponse('Email atau password tidak sesuai.', [
                'email' => ['Email atau password tidak sesuai.'],
            ], 401);
        }

        if (!$user->is_active) {
            return $this->errorResponse('Akun Anda sedang dinonaktifkan. Hubungi administrator.', [], 403);
        }

        $deviceName = $validated['device_name'] ?? 'roxy-android';
        $token = $user->createToken($deviceName)->plainTextToken;

        return $this->successResponse([
            'token' => $token,
            'user' => $user,
            'navigation' => $this->userService->getNavigationForUser($user),
            'app_settings' => $this->getAppSettings(),
        ], 'Login berhasil.');
    }

    public function logout(Request $request)
    {
        $token = $request->user()?->currentAccessToken();
        if ($token) {
            $token->delete();
        }

        return $this->successResponse([], 'Logout berhasil.');
    }

    public function me(Request $request)
    {
        $user = $request->user()->loadMissing('branch');

        return $this->successResponse([
            'user' => $user,
            'navigation' => $this->userService->getNavigationForUser($user),
            'app_settings' => $this->getAppSettings(),
        ], 'Profil berhasil dimuat.');
    }

    public function updateProfile(Request $request)
    {
        $user = $request->user();

        $validated = $request->validate([
            'name' => ['required', 'string', 'max:255'],
            'email' => ['required', 'string', 'lowercase', 'email', 'max:255', 'unique:users,email,' . $user->id],
        ]);

        $user->fill($validated);
        if ($user->isDirty('email')) {
            $user->email_verified_at = null;
        }
        $user->save();

        return $this->successResponse([
            'user' => $user->fresh('branch'),
        ], 'Profil berhasil diperbarui.');
    }

    public function updatePassword(Request $request)
    {
        $validated = $request->validate([
            'current_password' => ['required', 'current_password'],
            'password' => ['required', Password::defaults(), 'confirmed'],
        ]);

        $request->user()->update([
            'password' => Hash::make($validated['password']),
        ]);

        return $this->successResponse([], 'Password berhasil diperbarui.');
    }

    public function destroyProfile(Request $request)
    {
        $request->validate([
            'password' => ['required', 'current_password'],
        ]);

        $user = $request->user();
        $user->tokens()->delete();
        $user->delete();

        return $this->successResponse([], 'Akun berhasil dihapus.');
    }
}
