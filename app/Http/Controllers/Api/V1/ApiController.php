<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Models\Setting;
use App\Traits\ApiResponse;

abstract class ApiController extends Controller
{
    use ApiResponse;

    protected function resolveLogoUrl(?string $logo): ?string
    {
        if (!$logo) {
            return null;
        }

        $urlPath = parse_url($logo, PHP_URL_PATH);
        if ($urlPath && str_contains($urlPath, '/storage/')) {
            return $urlPath;
        }

        if (str_starts_with($logo, 'http')) {
            return $logo;
        }

        $path = ltrim($logo, '/');
        if (!str_starts_with($path, 'storage/')) {
            $path = 'storage/' . $path;
        }

        return '/' . $path;
    }

    protected function getAppSettings(): array
    {
        return [
            'app_name' => Setting::get('app_name', 'Roxy POS'),
            'app_logo' => $this->resolveLogoUrl(Setting::get('app_logo')),
            'receipt_logo' => $this->resolveLogoUrl(Setting::get('receipt_logo')),
            'app_website' => Setting::get('app_website'),
            'app_instagram' => Setting::get('app_instagram'),
            'app_whatsapp' => Setting::get('app_whatsapp'),
        ];
    }
}
