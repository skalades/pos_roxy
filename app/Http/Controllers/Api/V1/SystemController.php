<?php

namespace App\Http\Controllers\Api\V1;

use App\Models\Branch;
use App\Services\Backup\BackupService;
use App\Services\DataCleanup\DataCleanupService;
use App\Services\FeatureAccessService;
use Carbon\Carbon;
use Exception;
use Illuminate\Http\Request;

class SystemController extends ApiController
{
    public function __construct(
        private FeatureAccessService $featureAccessService,
        private DataCleanupService $cleanupService,
        private BackupService $backupService
    ) {}

    private function authorizeSuperAdmin(Request $request): bool
    {
        $user = $request->user();
        return $user && $user->hasRole(['super_admin', 'superadmin']);
    }

    // ── Feature Access ──────────────────────────────────────────

    public function featureAccess()
    {
        return $this->successResponse([
            'features' => $this->featureAccessService->getAccessMatrix(),
            'roles' => $this->featureAccessService->getControllableRoles(),
            'role_labels' => $this->featureAccessService->getRoleLabels(),
            'groups' => $this->featureAccessService->getGroups(),
            'summary' => $this->featureAccessService->getRoleSummary(),
        ]);
    }

    public function updateFeatureAccess(Request $request)
    {
        $validated = $request->validate([
            'feature_key' => 'required|string|max:50',
            'role' => 'required|string|max:20',
            'is_enabled' => 'required|boolean',
        ]);

        $success = $this->featureAccessService->updateAccess(
            $validated['feature_key'],
            $validated['role'],
            $validated['is_enabled']
        );

        if (!$success) {
            return $this->errorResponse('Fitur atau role tidak valid.');
        }

        $status = $validated['is_enabled'] ? 'diaktifkan' : 'dinonaktifkan';
        $registry = $this->featureAccessService->getRegistry();
        $featureName = $registry[$validated['feature_key']]['name'] ?? $validated['feature_key'];
        $roleLabel = $this->featureAccessService->getRoleLabels()[$validated['role']] ?? $validated['role'];

        return $this->successResponse([
            'features' => $this->featureAccessService->getAccessMatrix(),
            'summary' => $this->featureAccessService->getRoleSummary(),
        ], "{$featureName} berhasil {$status} untuk {$roleLabel}.");
    }

    public function resetFeatureAccess()
    {
        $this->featureAccessService->resetToDefaults();

        return $this->successResponse([
            'features' => $this->featureAccessService->getAccessMatrix(),
            'summary' => $this->featureAccessService->getRoleSummary(),
        ], 'Semua akses fitur berhasil direset ke default.');
    }

    // ── Data Cleanup ────────────────────────────────────────────

    private function parseDateRange(array $data): array
    {
        $startYear = (int) ($data['start_year'] ?? $data['year'] ?? Carbon::now()->year);
        $startMonth = (int) ($data['start_month'] ?? $data['month'] ?? 1);
        $endYear = (int) ($data['end_year'] ?? $data['year'] ?? $startYear);
        $endMonth = (int) ($data['end_month'] ?? $data['month'] ?? $startMonth);

        $startDate = Carbon::create($startYear, $startMonth, 1)->startOfMonth();
        $endDate = Carbon::create($endYear, $endMonth, 1)->endOfMonth();

        if ($startDate->gt($endDate)) {
            $temp = $startDate;
            $startDate = $endDate->copy()->startOfMonth();
            $endDate = $temp->copy()->endOfMonth();
        }

        return [$startDate, $endDate];
    }

    public function dataCleanup(Request $request)
    {
        if (!$this->authorizeSuperAdmin($request)) {
            return $this->errorResponse('Akses terbatas untuk Super Admin.', [], 403);
        }

        $defaultEndDate = Carbon::now()->subMonth();
        $defaultStartDate = Carbon::now()->subMonths(3);

        return $this->successResponse([
            'branches' => Branch::where('is_active', true)->orderBy('name')->get(['id', 'name']),
            'modules' => $this->cleanupService->getModulesMetadata(),
            'disk_usage' => $this->cleanupService->getSystemDiskUsage(),
            'recent_logs' => $this->cleanupService->getRecentCleanupLogs(),
            'default_start_year' => (int) $defaultStartDate->year,
            'default_start_month' => (int) $defaultStartDate->month,
            'default_end_year' => (int) $defaultEndDate->year,
            'default_end_month' => (int) $defaultEndDate->month,
        ]);
    }

    public function previewCleanup(Request $request)
    {
        if (!$this->authorizeSuperAdmin($request)) {
            return $this->errorResponse('Akses terbatas untuk Super Admin.', [], 403);
        }

        $validated = $request->validate([
            'start_year' => 'nullable|integer|min:2020|max:' . (Carbon::now()->year + 1),
            'start_month' => 'nullable|integer|min:1|max:12',
            'end_year' => 'nullable|integer|min:2020|max:' . (Carbon::now()->year + 1),
            'end_month' => 'nullable|integer|min:1|max:12',
            'branch_id' => 'nullable|integer',
            'modules' => 'nullable|array',
            'modules.*' => 'string',
        ]);

        [$startDate, $endDate] = $this->parseDateRange($validated);

        $preview = $this->cleanupService->preview(
            $startDate,
            $endDate,
            !empty($validated['branch_id']) ? (int) $validated['branch_id'] : null,
            $validated['modules'] ?? []
        );

        return $this->successResponse(['preview' => $preview]);
    }

    public function executeCleanup(Request $request)
    {
        if (!$this->authorizeSuperAdmin($request)) {
            return $this->errorResponse('Akses terbatas untuk Super Admin.', [], 403);
        }

        $validated = $request->validate([
            'start_year' => 'nullable|integer|min:2020|max:' . (Carbon::now()->year + 1),
            'start_month' => 'nullable|integer|min:1|max:12',
            'end_year' => 'nullable|integer|min:2020|max:' . (Carbon::now()->year + 1),
            'end_month' => 'nullable|integer|min:1|max:12',
            'branch_id' => 'nullable|integer',
            'modules' => 'required|array|min:1',
            'modules.*' => 'string',
            'confirmation' => 'required|string',
        ]);

        if (strtoupper(trim($validated['confirmation'])) !== 'HAPUS') {
            return $this->errorResponse('Konfirmasi kata "HAPUS" tidak cocok. Pembersihan dibatalkan demi keamanan.');
        }

        [$startDate, $endDate] = $this->parseDateRange($validated);
        $options = ['includes_current_month' => $endDate->gte(Carbon::now()->startOfMonth())];

        $result = $this->cleanupService->cleanup(
            $startDate,
            $endDate,
            !empty($validated['branch_id']) ? (int) $validated['branch_id'] : null,
            $validated['modules'],
            $options,
            $request->user()->id
        );

        return $this->successResponse(
            ['result' => $result],
            "Pembersihan berhasil! {$result['total_records_deleted']} rekor dihapus, {$result['total_files_deleted']} file dihapus ({$result['formatted_freed_size']})."
        );
    }

    // ── Backup & Restore ────────────────────────────────────────

    public function backups(Request $request)
    {
        if (!$this->authorizeSuperAdmin($request)) {
            return $this->errorResponse('Akses terbatas untuk Super Admin.', [], 403);
        }

        return $this->successResponse([
            'stats' => $this->backupService->getSystemStats(),
            'backups' => $this->backupService->getBackupsList(),
        ]);
    }

    public function createBackup(Request $request)
    {
        if (!$this->authorizeSuperAdmin($request)) {
            return $this->errorResponse('Akses terbatas untuk Super Admin.', [], 403);
        }

        $validated = $request->validate([
            'include_files' => 'nullable|boolean',
            'period_mode' => 'nullable|string|in:all,custom',
            'start_year' => 'nullable|integer|min:2020|max:2035',
            'start_month' => 'nullable|integer|min:1|max:12',
            'end_year' => 'nullable|integer|min:2020|max:2035',
            'end_month' => 'nullable|integer|min:1|max:12',
            'notes' => 'nullable|string|max:255',
        ]);

        try {
            $backup = $this->backupService->createBackup([
                'include_files' => !empty($validated['include_files']),
                'period_mode' => $validated['period_mode'] ?? 'all',
                'start_year' => $validated['start_year'] ?? null,
                'start_month' => $validated['start_month'] ?? null,
                'end_year' => $validated['end_year'] ?? null,
                'end_month' => $validated['end_month'] ?? null,
                'notes' => $validated['notes'] ?? null,
            ]);

            return $this->successResponse([
                'backup' => $backup,
            ], "Cadangan {$backup['filename']} ({$backup['formatted_size']}) berhasil dibuat.", 201);
        } catch (Exception $e) {
            return $this->errorResponse('Gagal membuat cadangan: ' . $e->getMessage(), [], 500);
        }
    }

    public function downloadBackup(Request $request, string $filename)
    {
        if (!$this->authorizeSuperAdmin($request)) {
            return $this->errorResponse('Akses terbatas untuk Super Admin.', [], 403);
        }

        $path = $this->backupService->getBackupPath($filename);
        if (!$path) {
            return $this->errorResponse('File backup tidak ditemukan.', [], 404);
        }

        return response()->download($path, basename($filename));
    }

    public function restoreBackup(Request $request)
    {
        if (!$this->authorizeSuperAdmin($request)) {
            return $this->errorResponse('Akses terbatas untuk Super Admin.', [], 403);
        }

        $validated = $request->validate([
            'file' => 'nullable|file|max:524288',
            'server_file' => 'nullable|string',
            'restore_mode' => 'required|string|in:merge,overwrite',
            'confirmation' => 'required|string',
        ]);

        if (strtoupper(trim($validated['confirmation'])) !== 'RESTORE') {
            return $this->errorResponse('Konfirmasi kata "RESTORE" tidak cocok.');
        }

        if (empty($validated['file']) && empty($validated['server_file'])) {
            return $this->errorResponse('Pilih file backup terlebih dahulu.');
        }

        try {
            $source = $request->file('file') ?: $validated['server_file'];
            $result = $this->backupService->restoreBackup($source, $validated['restore_mode']);

            return $this->successResponse(
                ['result' => $result],
                "Pemulihan berhasil: {$result['statements_executed']} statement dieksekusi."
            );
        } catch (Exception $e) {
            return $this->errorResponse('Gagal memulihkan database: ' . $e->getMessage(), [], 500);
        }
    }

    public function destroyBackup(Request $request, string $filename)
    {
        if (!$this->authorizeSuperAdmin($request)) {
            return $this->errorResponse('Akses terbatas untuk Super Admin.', [], 403);
        }

        $success = $this->backupService->deleteBackup($filename);
        if (!$success) {
            return $this->errorResponse('File cadangan tidak ditemukan atau gagal dihapus.', [], 404);
        }

        return $this->successResponse([], 'File cadangan berhasil dihapus.');
    }
}
