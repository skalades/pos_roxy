<?php

namespace App\Services;

use App\Models\User;
use App\Models\Shift;
use App\Models\Transaction;
use App\Models\FeatureAccess;
use Illuminate\Support\Collection;

class UserService extends BaseService
{
    /**
     * Get user dashboard configuration based on permissions.
     * 
     * @param User $user
     * @param array $filters
     * @return array
     */
    public function getDashboardConfig(User $user, array $filters = []): array
    {
        $role = $user->role;
        
        $activeShift = Shift::where('user_id', $user->id)
            ->where('status', 'open')
            ->first();

        // Parse filters & date range
        $period = $filters['period'] ?? 'today';
        $startDate = now()->startOfDay();
        $endDate = now()->endOfDay();

        switch ($period) {
            case 'this_week':
                $startDate = now()->startOfWeek();
                $endDate = now()->endOfWeek();
                break;
            case 'this_month':
                $startDate = now()->startOfMonth();
                $endDate = now()->endOfMonth();
                break;
            case 'custom':
                if (!empty($filters['start_date']) && !empty($filters['end_date'])) {
                    $startDate = \Carbon\Carbon::parse($filters['start_date'])->startOfDay();
                    $endDate = \Carbon\Carbon::parse($filters['end_date'])->endOfDay();
                } else {
                    $period = 'today';
                    $startDate = now()->startOfDay();
                    $endDate = now()->endOfDay();
                }
                break;
            case 'today':
            default:
                $period = 'today';
                $startDate = now()->startOfDay();
                $endDate = now()->endOfDay();
                break;
        }

        $activeLabel = match ($period) {
            'this_week'  => 'Minggu Ini',
            'this_month' => 'Bulan Ini',
            'custom'     => 'Kustom',
            default      => 'Hari Ini',
        };

        $resolvedFilters = [
            'period'          => $period,
            'start_date'      => $startDate->toDateString(),
            'end_date'        => $endDate->toDateString(),
            'active_label'    => $activeLabel,
            'formatted_range' => $startDate->translatedFormat('d M Y') . ($startDate->toDateString() !== $endDate->toDateString() ? ' - ' . $endDate->translatedFormat('d M Y') : ''),
        ];

        $config = [
            'title' => $this->getDashboardTitle($role),
            'nav_cards' => $this->getMenuItemsByRole($role),
            'stats' => $this->getStatsByRole($role, $user, $startDate, $endDate, $period),
            'active_shift' => $activeShift,
            'expenses_enabled' => FeatureAccess::isEnabled('expenses', $role),
            'branch_summaries' => $role === 'super_admin' ? $this->getBranchSummaries() : null,
            'filters' => $resolvedFilters,
        ];

        return $config;
    }

    private function getBranchSummaries(): array
    {
        $today = now()->startOfDay();
        $todayStr = now()->toDateString();
        $branches = \App\Models\Branch::where('is_active', true)->get(['id', 'name']);

        if ($branches->isEmpty()) {
            return [];
        }

        $branchIds = $branches->pluck('id')->all();

        // 1. Bulk agregasi revenue & jumlah transaksi per cabang dalam 1 query (menggantikan 2xN query)
        $trxStatsByBranch = Transaction::whereIn('branch_id', $branchIds)
            ->where('status', 'completed')
            ->where('created_at', '>=', $today)
            ->groupBy('branch_id')
            ->selectRaw('branch_id, COUNT(*) as customers_count, COALESCE(SUM(total_amount), 0) as revenue_total')
            ->get()
            ->keyBy('branch_id');

        // 2. Bulk ambil hanya kolom ringan attendances hari ini tanpa menarik foto Base64 (menggantikan 2xN query SELECT *)
        $todayAttendancesByBranch = \App\Models\Attendance::select(['id', 'user_id', 'branch_id', 'clock_in_on_time'])
            ->with('user:id,name')
            ->whereIn('branch_id', $branchIds)
            ->where('date', $todayStr)
            ->get()
            ->groupBy('branch_id');

        $summaries = [];
        foreach ($branches as $branch) {
            $trxStat = $trxStatsByBranch->get($branch->id);
            $revenue = (float) ($trxStat->revenue_total ?? 0);
            $customers = (int) ($trxStat->customers_count ?? 0);

            $branchAttendances = $todayAttendancesByBranch->get($branch->id, collect());
            $onTime = $branchAttendances->where('clock_in_on_time', true)->count();
            $lateAttendances = $branchAttendances->where('clock_in_on_time', false);
            $lateCount = $lateAttendances->count();
            $lateNames = $lateAttendances->pluck('user.name')->filter()->values()->toArray();

            $summaries[] = [
                'id'         => $branch->id,
                'name'       => $branch->name,
                'revenue'    => 'Rp ' . number_format($revenue, 0, ',', '.'),
                'customers'  => $customers,
                'ontime'     => $onTime,
                'late'       => $lateCount,
                'late_names' => $lateNames,
            ];
        }

        return $summaries;
    }

    private function getDashboardTitle(string $role): string
    {
        return match ($role) {
            'super_admin' => 'HQ Overview',
            'admin', 'manager' => 'Branch Management',
            'cashier' => 'Cashier Dashboard',
            'barber' => 'Barber Dashboard',
            'nail_technician' => 'Nail Technician Dashboard',
            default => 'Dashboard',
        };
    }

    public function getNavigationForUser(User $user): array
    {
        $items = $this->getMenuItemsByRole($user->role);

        if ($user->role === 'cashier' && FeatureAccess::isEnabled('expenses', $user->role)) {
            $items[] = [
                'key'         => 'expenses',
                'short_title' => 'Biaya',
                'title'       => 'Pengeluaran',
                'description' => 'Catat operasional',
                'icon'        => 'Banknote',
                'href'        => '/expenses',
                'color'       => 'rose',
                'group'       => 'operations',
            ];
        }

        return $items;
    }

    private function getMenuItemsByRole(string $role): array
    {
        $items = [];

        // ── Feature-based menu items ────────────────────────────
        // Each menu item is linked to a feature_key from config/features.php.
        // Items are only shown if the feature is enabled for the user's role.

        $featureMenuMap = [
            'pos' => [
                'short_title' => 'POS',
                'title'       => 'Kasir POS',
                'description' => 'Mulai transaksi baru',
                'icon'        => 'ShoppingBag',
                'href'        => '/pos',
                'color'       => 'teal',
                'group'       => 'operations',
                'roles'       => ['admin', 'manager', 'cashier'],
            ],
            'attendance' => [
                'short_title' => 'Absen',
                'title'       => 'Absen Selfie',
                'description' => 'Masuk & Pulang',
                'icon'        => 'Camera',
                'href'        => '/attendance',
                'color'       => 'emerald',
                'group'       => 'operations',
                'roles'       => ['super_admin', 'admin', 'manager', 'cashier', 'barber', 'nail_technician'],
            ],
            'finance_reports' => [
                'short_title' => 'Laporan',
                'title'       => 'Laporan Keuangan',
                'description' => 'Analisa omzet & profit',
                'icon'        => 'BarChart3',
                'href'        => '/reports/finance',
                'color'       => 'blue',
                'group'       => 'reports',
                'roles'       => ['super_admin', 'admin', 'manager', 'cashier'],
            ],
            'services' => [
                'short_title' => 'Layanan',
                'title'       => 'Manajemen Layanan',
                'description' => 'Kelola jasa & komisi',
                'icon'        => 'Scissors',
                'href'        => '/services',
                'color'       => 'indigo',
                'group'       => 'management',
                'roles'       => ['super_admin', 'admin', 'manager', 'cashier'],
            ],
            'products' => [
                'short_title' => 'Produk',
                'title'       => 'Manajemen Produk',
                'description' => 'Stok & inventaris',
                'icon'        => 'Package',
                'href'        => '/products',
                'color'       => 'blue',
                'group'       => 'management',
                'roles'       => ['super_admin', 'admin', 'manager', 'cashier'],
            ],
            'categories' => [
                'short_title' => 'Kategori',
                'title'       => 'Kategori',
                'description' => 'Grup produk & jasa',
                'icon'        => 'Tag',
                'href'        => '/categories',
                'color'       => 'amber',
                'group'       => 'management',
                'roles'       => ['super_admin', 'admin', 'manager', 'cashier'],
            ],
            'users' => [
                'short_title' => 'User',
                'title'       => 'Manajemen User',
                'description' => 'Kelola staff & akses',
                'icon'        => 'Users',
                'href'        => '/users',
                'color'       => 'indigo',
                'group'       => 'management',
                'roles'       => ['super_admin', 'admin', 'manager', 'cashier'],
            ],
            'branches' => [
                'short_title' => 'Cabang',
                'title'       => 'Manajemen Cabang',
                'description' => 'Kelola outlet & lokasi',
                'icon'        => 'MapPin',
                'href'        => '/branches',
                'color'       => 'cyan',
                'group'       => 'management',
                'roles'       => ['super_admin', 'admin', 'manager', 'cashier'],
            ],
            'payroll' => [
                'short_title' => 'Payroll',
                'title'       => 'HR & Payroll',
                'description' => 'Manajemen gaji & absen',
                'icon'        => 'Wallet',
                'href'        => '/payroll',
                'color'       => 'rose',
                'group'       => 'reports',
                'roles'       => ['super_admin', 'admin', 'manager', 'cashier'],
            ],
            'ranking' => [
                'short_title' => 'Peringkat',
                'title'       => 'Peringkat',
                'description' => 'Analisa performa bisnis',
                'icon'        => 'Trophy',
                'href'        => '/ranking',
                'color'       => 'amber',
                'group'       => 'reports',
                'roles'       => ['super_admin', 'admin', 'manager', 'cashier'],
            ],
            'settings' => [
                'short_title' => 'Sistem',
                'title'       => 'Pengaturan Sistem',
                'description' => 'Branding & Operasional',
                'icon'        => 'Settings',
                'href'        => '/settings',
                'color'       => 'slate',
                'group'       => 'system',
                'roles'       => ['super_admin', 'admin', 'manager'],
            ],
        ];

        // Build menu items filtered by role + feature access
        foreach ($featureMenuMap as $featureKey => $menuItem) {
            if (!in_array($role, $menuItem['roles'])) {
                continue;
            }

            if (!FeatureAccess::isEnabled($featureKey, $role)) {
                continue;
            }

            $items[] = [
                'key'         => $featureKey,
                'short_title' => $menuItem['short_title'],
                'title'       => $menuItem['title'],
                'description' => $menuItem['description'],
                'icon'        => $menuItem['icon'],
                'href'        => $menuItem['href'],
                'color'       => $menuItem['color'],
                'group'       => $menuItem['group'],
            ];
        }

        // ── Transaction/Commission History (always available) ───
        if (in_array($role, ['barber', 'nail_technician'])) {
            $items[] = [
                'key'         => 'commissions',
                'short_title' => 'Komisi',
                'title'       => 'Riwayat Komisi',
                'description' => 'Cek histori kerja',
                'icon'        => 'History',
                'href'        => '/my-commissions',
                'color'       => 'rose',
                'group'       => 'operations',
            ];
        } elseif (FeatureAccess::isEnabled('transactions', $role)) {
            $items[] = [
                'key'         => 'transactions',
                'short_title' => 'Transaksi',
                'title'       => 'Riwayat Transaksi',
                'description' => 'Cek histori kerja',
                'icon'        => 'History',
                'href'        => '/transactions',
                'color'       => 'rose',
                'group'       => 'operations',
            ];
        }

        // ── Shift Kasir (cashier-specific, but toggleable) ──────
        if (FeatureAccess::isEnabled('shifts', $role)) {
            if ($role === 'cashier') {
                $items[] = [
                    'key'         => 'shifts',
                    'short_title' => 'Shift',
                    'title'       => 'Shift Kasir',
                    'description' => 'Buka/Tutup laci kas',
                    'icon'        => 'Store',
                    'href'        => '/shifts',
                    'color'       => 'amber',
                    'group'       => 'operations',
                ];
            }
        }

        // ── Laporan Shift (super_admin & admin) ───────────
        if (in_array($role, ['super_admin', 'admin'])) {
            $items[] = [
                'key'         => 'shift_reports',
                'short_title' => 'Shift',
                'title'       => 'Laporan Shift',
                'description' => 'Monitoring aktivitas kasir',
                'icon'        => 'Store',
                'href'        => '/reports/shifts',
                'color'       => 'amber',
                'group'       => 'reports',
            ];
        }

        // ── Feature Access Control (super_admin only) ───────────
        if ($role === 'super_admin') {
            $items[] = [
                'key'         => 'feature_access',
                'short_title' => 'Akses',
                'title'       => 'Kontrol Akses',
                'description' => 'Kelola fitur per role',
                'icon'        => 'ShieldCheck',
                'href'        => '/feature-access',
                'color'       => 'purple',
                'group'       => 'system',
            ];
            $items[] = [
                'key'         => 'data_cleanup',
                'short_title' => 'Cleanup',
                'title'       => 'Pembersihan Data',
                'description' => 'Hapus data & kurangi beban',
                'icon'        => 'Trash2',
                'href'        => '/data-cleanup',
                'color'       => 'rose',
                'group'       => 'system',
            ];
            $items[] = [
                'key'         => 'backup',
                'short_title' => 'Backup',
                'title'       => 'Backup & Restore',
                'description' => 'Cadangkan & pulihkan database',
                'icon'        => 'Database',
                'href'        => '/backup',
                'color'       => 'indigo',
                'group'       => 'system',
            ];
        }

        // ── Profile (always available for everyone) ─────────────
        $items[] = [
            'key'         => 'profile',
            'short_title' => 'Profil',
            'title'       => 'Profil Saya',
            'description' => 'Pengaturan akun',
            'icon'        => 'User',
            'href'        => '/profile',
            'color'       => 'violet',
            'group'       => 'system',
        ];

        return $items;
    }

    private function getStatsByRole(string $role, User $user, $startDate = null, $endDate = null, string $period = 'today'): array
    {
        $startDate = $startDate ?? now()->startOfDay();
        $endDate = $endDate ?? now()->endOfDay();
        
        // Base query for transactions
        $trxQuery = Transaction::whereBetween('created_at', [$startDate, $endDate]);
        if ($user->role !== 'super_admin') {
            $trxQuery->where('branch_id', $user->branch_id);
        }

        $barberKomisiTitle = match ($period) {
            'this_week'  => 'Komisi Minggu Ini',
            'this_month' => 'Komisi Bulan Ini',
            'custom'     => 'Komisi Terpilih',
            default      => 'Komisi Hari Ini',
        };

        $barberLayananTitle = match ($period) {
            'this_week'  => 'Layanan Minggu Ini',
            'this_month' => 'Layanan Bulan Ini',
            'custom'     => 'Layanan Terpilih',
            default      => 'Layanan Selesai',
        };

        $staffStats = function () use ($user, $startDate, $endDate, $barberKomisiTitle, $barberLayananTitle) {
            // 1 query JOIN terindeks menggantikan 3 query correlated whereHas
            $uid = (int) $user->id;
            $agg = \App\Models\TransactionItem::query()
                ->join('transactions', 'transaction_items.transaction_id', '=', 'transactions.id')
                ->whereNull('transactions.deleted_at')
                ->where('transactions.status', 'completed')
                ->whereBetween('transactions.created_at', [$startDate, $endDate])
                ->where(function ($q) use ($uid) {
                    $q->where('transaction_items.barber_id', $uid)
                      ->orWhere('transaction_items.nail_technician_id', $uid);
                })
                ->selectRaw('
                    COALESCE(SUM(
                        CASE WHEN transaction_items.barber_id = ? THEN transaction_items.commission_amount ELSE 0 END
                        + CASE WHEN transaction_items.nail_technician_id = ? THEN transaction_items.nail_commission_amount ELSE 0 END
                    ), 0) as total_commission,
                    COALESCE(SUM(transaction_items.quantity), 0) as total_services
                ', [$uid, $uid])
                ->first();

            return [
                [
                    'title' => $barberKomisiTitle,
                    'value' => 'Rp ' . number_format((float) ($agg->total_commission ?? 0), 0, ',', '.'),
                    'icon'  => 'Wallet',
                    'color' => 'teal',
                ],
                [
                    'title' => $barberLayananTitle,
                    'value' => (string) ((int) ($agg->total_services ?? 0)),
                    'icon'  => 'CheckCircle',
                    'color' => 'emerald',
                ],
            ];
        };

        $cashierStats = function () use ($trxQuery) {
            $agg = $trxQuery->clone()
                ->whereIn('status', ['completed', 'pending'])
                ->selectRaw("
                    COALESCE(SUM(CASE WHEN status = 'completed' THEN total_amount ELSE 0 END), 0) as sales_total,
                    COALESCE(SUM(CASE WHEN status = 'pending' THEN 1 ELSE 0 END), 0) as pending_count
                ")
                ->first();

            return [
                [
                    'title' => 'Sales Toko',
                    'value' => 'Rp ' . number_format((float) ($agg->sales_total ?? 0), 0, ',', '.'),
                    'icon'  => 'Calculator',
                    'color' => 'teal',
                ],
                [
                    'title' => 'Antrean Pelanggan',
                    'value' => (string) ((int) ($agg->pending_count ?? 0)),
                    'icon'  => 'Users',
                    'color' => 'rose',
                ],
            ];
        };

        $defaultStats = function () use ($trxQuery) {
            $agg = $trxQuery->clone()
                ->where('status', 'completed')
                ->selectRaw('COUNT(*) as completed_count, COALESCE(SUM(total_amount), 0) as revenue_total')
                ->first();

            return [
                [
                    'title' => 'Total Revenue',
                    'value' => 'Rp ' . number_format((float) ($agg->revenue_total ?? 0), 0, ',', '.'),
                    'icon'  => 'TrendingUp',
                    'color' => 'emerald',
                ],
                [
                    'title' => 'Total Customers',
                    'value' => (string) ((int) ($agg->completed_count ?? 0)),
                    'icon'  => 'Users',
                    'color' => 'blue',
                ],
            ];
        };

        return match ($role) {
            'barber', 'nail_technician' => $staffStats(),
            'cashier' => $cashierStats(),
            default => $defaultStats(),
        };
    }
}
