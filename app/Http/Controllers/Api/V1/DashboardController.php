<?php

namespace App\Http\Controllers\Api\V1;

use App\Services\UserService;
use Illuminate\Http\Request;

class DashboardController extends ApiController
{
    public function __construct(
        private UserService $userService
    ) {}

    public function index(Request $request)
    {
        $user = $request->user()->loadMissing('branch');
        $filters = $request->only(['period', 'start_date', 'end_date']);
        $config = $this->userService->getDashboardConfig($user, $filters);

        return $this->successResponse([
            'role' => $user->role,
            'config' => $config,
            'navigation' => $this->userService->getNavigationForUser($user),
            'app_settings' => $this->getAppSettings(),
        ]);
    }
}
