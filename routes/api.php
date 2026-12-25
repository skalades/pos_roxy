<?php

use App\Http\Controllers\Api\V1\AttendanceController;
use App\Http\Controllers\Api\V1\AuthController;
use App\Http\Controllers\Api\V1\BarberCommissionController;
use App\Http\Controllers\Api\V1\CatalogController;
use App\Http\Controllers\Api\V1\DashboardController;
use App\Http\Controllers\Api\V1\ExpenseController;
use App\Http\Controllers\Api\V1\ManagementController;
use App\Http\Controllers\Api\V1\PayrollController;
use App\Http\Controllers\Api\V1\PosController;
use App\Http\Controllers\Api\V1\RankingController;
use App\Http\Controllers\Api\V1\ReportController;
use App\Http\Controllers\Api\V1\SettingController;
use App\Http\Controllers\Api\V1\ShiftController;
use App\Http\Controllers\Api\V1\SystemController;
use App\Http\Controllers\Api\V1\TransactionController;
use Illuminate\Support\Facades\Route;

Route::prefix('v1')->name('api.v1.')->group(function () {
    // ── Public Auth ─────────────────────────────────────────────
    Route::post('/auth/login', [AuthController::class, 'login'])->name('auth.login');

    // ── Authenticated Routes (Sanctum Token) ────────────────────
    Route::middleware('auth:sanctum')->group(function () {
        // Auth & Profile
        Route::post('/auth/logout', [AuthController::class, 'logout'])->name('auth.logout');
        Route::get('/auth/me', [AuthController::class, 'me'])->name('auth.me');
        Route::put('/profile', [AuthController::class, 'updateProfile'])->name('profile.update');
        Route::put('/profile/password', [AuthController::class, 'updatePassword'])->name('profile.password');
        Route::delete('/profile', [AuthController::class, 'destroyProfile'])->name('profile.destroy');

        // Dashboard
        Route::get('/dashboard', [DashboardController::class, 'index'])->name('dashboard');

        // Commissions (barber / nail_technician)
        Route::get('/my-commissions', [BarberCommissionController::class, 'index'])->name('commissions.index');

        // Shift Management
        Route::middleware('feature:shifts')->prefix('shifts')->name('shifts.')->group(function () {
            Route::get('/', [ShiftController::class, 'index'])->name('index');
            Route::get('/current', [ShiftController::class, 'current'])->name('current');
            Route::post('/open', [ShiftController::class, 'open'])->name('open');
            Route::post('/close', [ShiftController::class, 'close'])->name('close');
        });

        // POS
        Route::middleware('feature:pos')->prefix('pos')->name('pos.')->group(function () {
            Route::get('/init', [PosController::class, 'init'])->name('init');
            Route::get('/products', [PosController::class, 'searchProducts'])->name('products');
            Route::get('/customers', [PosController::class, 'searchCustomers'])->name('customers');
            Route::post('/customers', [PosController::class, 'storeCustomer'])->name('customers.store');
            Route::post('/transactions', [PosController::class, 'storeTransaction'])->name('transactions.store');
        });

        // Transactions
        Route::middleware('feature:transactions')->prefix('transactions')->name('transactions.')->group(function () {
            Route::get('/', [TransactionController::class, 'index'])->name('index');
            Route::get('/{id}', [TransactionController::class, 'show'])->name('show');
            Route::get('/{id}/edit-meta', [TransactionController::class, 'editMeta'])->name('edit-meta');
            Route::put('/{id}', [TransactionController::class, 'update'])->name('update');
            Route::delete('/{id}', [TransactionController::class, 'destroy'])->name('destroy');
        });

        // Attendance
        Route::middleware('feature:attendance')->prefix('attendance')->name('attendance.')->group(function () {
            Route::get('/', [AttendanceController::class, 'index'])->name('index');
            Route::post('/clock-in', [AttendanceController::class, 'clockIn'])->name('clock-in');
            Route::post('/clock-out', [AttendanceController::class, 'clockOut'])->name('clock-out');
        });

        // Expenses
        Route::middleware('feature:expenses')->prefix('expenses')->name('expenses.')->group(function () {
            Route::get('/', [ExpenseController::class, 'index'])->name('index');
            Route::post('/', [ExpenseController::class, 'store'])->name('store');
            Route::delete('/{expense}', [ExpenseController::class, 'destroy'])->name('destroy');
        });

        // Catalog: Categories, Services, Products
        Route::middleware('feature:categories')->group(function () {
            Route::get('/categories', [CatalogController::class, 'categories'])->name('categories.index');
            Route::post('/categories', [CatalogController::class, 'storeCategory'])->name('categories.store');
            Route::put('/categories/{category}', [CatalogController::class, 'updateCategory'])->name('categories.update');
            Route::delete('/categories/{category}', [CatalogController::class, 'destroyCategory'])->name('categories.destroy');
        });

        Route::middleware('feature:services')->group(function () {
            Route::get('/services', [CatalogController::class, 'services'])->name('services.index');
            Route::post('/services', [CatalogController::class, 'storeService'])->name('services.store');
            Route::put('/services/{service}', [CatalogController::class, 'updateService'])->name('services.update');
            Route::delete('/services/{service}', [CatalogController::class, 'destroyService'])->name('services.destroy');
        });

        Route::middleware('feature:products')->group(function () {
            Route::get('/products', [CatalogController::class, 'products'])->name('products.index');
            Route::post('/products', [CatalogController::class, 'storeProduct'])->name('products.store');
            Route::put('/products/{product}', [CatalogController::class, 'updateProduct'])->name('products.update');
            Route::post('/products/{product}/adjust-stock', [CatalogController::class, 'adjustStock'])->name('products.adjust-stock');
            Route::delete('/products/{product}', [CatalogController::class, 'destroyProduct'])->name('products.destroy');
        });

        // Management: Branches & Users
        Route::middleware('feature:branches')->group(function () {
            Route::get('/branches', [ManagementController::class, 'branches'])->name('branches.index');
            Route::post('/branches', [ManagementController::class, 'storeBranch'])->name('branches.store');
            Route::put('/branches/{branch}', [ManagementController::class, 'updateBranch'])->name('branches.update');
            Route::delete('/branches/{branch}', [ManagementController::class, 'destroyBranch'])->name('branches.destroy');
        });

        Route::middleware('feature:users')->group(function () {
            Route::get('/users', [ManagementController::class, 'users'])->name('users.index');
            Route::post('/users', [ManagementController::class, 'storeUser'])->name('users.store');
            Route::put('/users/{user}', [ManagementController::class, 'updateUser'])->name('users.update');
            Route::delete('/users/{user}', [ManagementController::class, 'destroyUser'])->name('users.destroy');
        });

        // Payroll
        Route::middleware('feature:payroll')->prefix('payroll')->name('payroll.')->group(function () {
            Route::get('/', [PayrollController::class, 'index'])->name('index');
            Route::get('/export', [PayrollController::class, 'exportPdf'])->name('export');
            Route::get('/{user}', [PayrollController::class, 'show'])->name('show');
            Route::post('/generate', [PayrollController::class, 'generate'])->name('generate');
        });

        // Ranking
        Route::middleware('feature:ranking')->get('/ranking', [RankingController::class, 'index'])->name('ranking.index');

        // Reports (Finance & Shifts)
        Route::middleware('feature:finance_reports')->prefix('reports')->name('reports.')->group(function () {
            Route::get('/finance', [ReportController::class, 'finance'])->name('finance');
            Route::get('/finance/export', [ReportController::class, 'exportFinancePdf'])->name('finance.export');
            Route::get('/finance/export-months', [ReportController::class, 'exportFinanceMonths'])->name('finance.export-months');
            Route::get('/shifts', [ReportController::class, 'shifts'])->name('shifts');
            Route::get('/shifts/{id}', [ReportController::class, 'showShift'])->name('shifts.show');
            Route::put('/shifts/{id}/correct', [ReportController::class, 'correctShift'])->name('shifts.correct');
            Route::delete('/shifts/{id}', [ReportController::class, 'destroyShift'])->name('shifts.destroy');
        });

        // Settings & Promotions
        Route::middleware(['admin', 'feature:settings'])->prefix('settings')->name('settings.')->group(function () {
            Route::get('/', [SettingController::class, 'index'])->name('index');
            Route::post('/ui', [SettingController::class, 'updateBranding'])->name('ui');
            Route::post('/ui/delete-logo', [SettingController::class, 'deleteLogo'])->name('ui.delete-logo');
            Route::post('/branch/{branch}', [SettingController::class, 'updateBranch'])->name('branch');
            Route::post('/loyalty', [SettingController::class, 'updateLoyalty'])->name('loyalty');
            Route::post('/promotions', [SettingController::class, 'storePromotion'])->name('promotions.store');
            Route::put('/promotions/{promotion}', [SettingController::class, 'updatePromotion'])->name('promotions.update');
            Route::delete('/promotions/{promotion}', [SettingController::class, 'destroyPromotion'])->name('promotions.destroy');
        });

        // Super Admin System Tools
        Route::middleware('admin')->prefix('system')->name('system.')->group(function () {
            Route::get('/feature-access', [SystemController::class, 'featureAccess'])->name('feature-access.index');
            Route::put('/feature-access', [SystemController::class, 'updateFeatureAccess'])->name('feature-access.update');
            Route::post('/feature-access/reset', [SystemController::class, 'resetFeatureAccess'])->name('feature-access.reset');

            Route::get('/data-cleanup', [SystemController::class, 'dataCleanup'])->name('data-cleanup.index');
            Route::post('/data-cleanup/preview', [SystemController::class, 'previewCleanup'])->name('data-cleanup.preview');
            Route::post('/data-cleanup/execute', [SystemController::class, 'executeCleanup'])->name('data-cleanup.execute');

            Route::get('/backup', [SystemController::class, 'backups'])->name('backup.index');
            Route::post('/backup/create', [SystemController::class, 'createBackup'])->name('backup.create');
            Route::get('/backup/download/{filename}', [SystemController::class, 'downloadBackup'])->name('backup.download');
            Route::post('/backup/restore', [SystemController::class, 'restoreBackup'])->name('backup.restore');
            Route::delete('/backup/{filename}', [SystemController::class, 'destroyBackup'])->name('backup.destroy');
        });
    });
});
