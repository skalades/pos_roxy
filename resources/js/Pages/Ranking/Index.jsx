import React, { useState } from 'react';
import AuthenticatedLayout from '@/Layouts/AuthenticatedLayout';
import { Head, router } from '@inertiajs/react';
import PageHeader from '@/Components/PageHeader';
import RankingCard from '@/Components/Ranking/RankingCard';
import Modal from '@/Components/Modal';
import CustomerDatabaseTable from '@/Components/Ranking/CustomerDatabaseTable';
import { Users, Scissors, Package, Trophy, X, TrendingUp, Clock, Store } from 'lucide-react';

export default function RankingIndex({ rankings, customers, branches = [], filters }) {
    const [activeTab, setActiveTab] = useState(filters?.search ? 'database' : 'summary');
    const [selectedRanking, setSelectedRanking] = useState(null);
    const [searchTerm, setSearchTerm] = useState(filters?.search || '');
    const [branchId, setBranchId] = useState(filters?.branch_id ? String(filters.branch_id) : '');

    const applyFilters = (overrides = {}) => {
        const nextSearch = overrides.search !== undefined ? overrides.search : searchTerm;
        const nextBranch = overrides.branch_id !== undefined ? overrides.branch_id : branchId;

        const params = {};
        if (nextSearch) params.search = nextSearch;
        if (nextBranch) params.branch_id = nextBranch;

        router.get(route('ranking.index'), params, {
            preserveState: true,
            replace: true,
            preserveScroll: true,
        });
    };

    const handleSearchChange = (val) => {
        setSearchTerm(val);
        applyFilters({ search: val });
    };

    const handleBranchChange = (val) => {
        setBranchId(val);
        applyFilters({ branch_id: val });
    };

    const openDetails = (type) => {
        let data = [];
        let title = '';
        let icon = null;

        switch (type) {
            case 'customers':
                data = rankings.customers;
                title = 'Pelanggan Paling Loyal';
                icon = <Users className="text-blue-400" aria-hidden="true" />;
                break;
            case 'services':
                data = rankings.services;
                title = 'Layanan Paling Diminati';
                icon = <Scissors className="text-indigo-400" aria-hidden="true" />;
                break;
            case 'products':
                data = rankings.products;
                title = 'Produk Terlaris';
                icon = <Package className="text-emerald-400" aria-hidden="true" />;
                break;
            case 'barbers':
                data = rankings.barbers;
                title = 'Barber Kinerja Terbaik';
                icon = <Trophy className="text-amber-400" aria-hidden="true" />;
                break;
        }

        setSelectedRanking({ type, data, title, icon });
    };

    const formatCurrency = (val) => {
        return new Intl.NumberFormat('id-ID', {
            style: 'currency',
            currency: 'IDR',
            maximumFractionDigits: 0,
        }).format(val);
    };

    return (
        <AuthenticatedLayout
            header={
                <PageHeader
                    title="Analisa Peringkat"
                    subtitle="Pantau performa operasional dan loyalitas pelanggan"
                    backHref={route('dashboard')}
                />
            }
        >
            <Head title="Peringkat Performa" />

            <div className="space-y-6">
                {/* Segmented Tab Switcher + Branch Filter */}
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                    <div
                        role="tablist"
                        aria-label="Tampilan analisa peringkat"
                        className="grid grid-cols-2 sm:flex p-1.5 bg-slate-200/70 rounded-2xl w-full sm:w-fit gap-1"
                    >
                        <button
                            type="button"
                            role="tab"
                            aria-selected={activeTab === 'summary'}
                            onClick={() => setActiveTab('summary')}
                            className={`min-h-11 px-5 py-2.5 rounded-xl text-xs font-extrabold transition-colors uppercase tracking-wider ${
                                activeTab === 'summary'
                                    ? 'bg-white text-slate-900 shadow-2xs'
                                    : 'text-slate-700 hover:text-slate-900'
                            }`}
                        >
                            Ringkasan
                        </button>
                        <button
                            type="button"
                            role="tab"
                            aria-selected={activeTab === 'database'}
                            onClick={() => setActiveTab('database')}
                            className={`min-h-11 px-5 py-2.5 rounded-xl text-xs font-extrabold transition-colors uppercase tracking-wider ${
                                activeTab === 'database'
                                    ? 'bg-white text-slate-900 shadow-2xs'
                                    : 'text-slate-700 hover:text-slate-900'
                            }`}
                        >
                            Database Pelanggan
                        </button>
                    </div>

                    {branches.length > 0 && (
                        <div className="relative w-full sm:w-64">
                            <label htmlFor="ranking-branch-filter" className="sr-only">
                                Filter berdasarkan cabang
                            </label>
                            <Store
                                className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-500 pointer-events-none"
                                size={16}
                                aria-hidden="true"
                            />
                            <select
                                id="ranking-branch-filter"
                                value={branchId}
                                onChange={(e) => handleBranchChange(e.target.value)}
                                className="w-full min-h-11 bg-white border border-slate-200 text-slate-800 font-semibold text-sm rounded-xl pl-10 pr-9 py-2.5 shadow-2xs focus:ring-2 focus:ring-roxy-primary/20 focus:border-roxy-primary"
                            >
                                <option value="">Semua Cabang</option>
                                {branches.map((branch) => (
                                    <option key={branch.id} value={String(branch.id)}>
                                        {branch.name}
                                    </option>
                                ))}
                            </select>
                        </div>
                    )}
                </div>

                {activeTab === 'summary' ? (
                    <div className="space-y-6">
                        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 sm:gap-5">
                            <RankingCard
                                title="Pelanggan Loyal"
                                topName={rankings.customers[0]?.name}
                                topValue={`${rankings.customers[0]?.transactions_count || 0} Kunjungan`}
                                subtitle={
                                    rankings.customers[0]?.transactions_sum_total_amount
                                        ? `Total: ${formatCurrency(
                                              rankings.customers[0].transactions_sum_total_amount
                                          )}`
                                        : null
                                }
                                icon={Users}
                                color="blue"
                                onClick={() => openDetails('customers')}
                            />
                            <RankingCard
                                title="Layanan Terfavorit"
                                topName={rankings.services[0]?.item_name}
                                topValue={`${parseInt(rankings.services[0]?.total_sold || 0, 10)}x Terjual`}
                                subtitle={
                                    rankings.services[0]?.total_revenue
                                        ? `Omzet: ${formatCurrency(rankings.services[0].total_revenue)}`
                                        : null
                                }
                                icon={Scissors}
                                color="indigo"
                                onClick={() => openDetails('services')}
                            />
                            <RankingCard
                                title="Produk Terlaris"
                                topName={rankings.products[0]?.item_name}
                                topValue={`${parseInt(rankings.products[0]?.total_sold || 0, 10)} Pcs`}
                                subtitle={
                                    rankings.products[0]?.total_revenue
                                        ? `Omzet: ${formatCurrency(rankings.products[0].total_revenue)}`
                                        : null
                                }
                                icon={Package}
                                color="emerald"
                                onClick={() => openDetails('products')}
                            />
                            <RankingCard
                                title="Barber Terbaik"
                                topName={rankings.barbers[0]?.name}
                                topValue={formatCurrency(
                                    rankings.barbers[0]?.transaction_items_sum_commission_amount || 0
                                )}
                                subtitle={`${rankings.barbers[0]?.transaction_items_count || 0} Layanan Selesai`}
                                icon={Trophy}
                                color="amber"
                                onClick={() => openDetails('barbers')}
                            />
                        </div>

                        {/* Visual Insight Section */}
                        <div className="grid grid-cols-1 lg:grid-cols-3 gap-4 sm:gap-6">
                            <div className="lg:col-span-2 bg-white rounded-2xl sm:rounded-3xl p-5 sm:p-7 border border-slate-200/80 shadow-xs">
                                <div className="flex flex-col sm:flex-row gap-4 sm:gap-6 items-start sm:items-center">
                                    <div className="w-14 h-14 sm:w-16 sm:h-16 rounded-2xl bg-slate-900 flex items-center justify-center text-white shrink-0">
                                        <TrendingUp size={28} aria-hidden="true" />
                                    </div>
                                    <div>
                                        <h2 className="text-lg sm:text-xl font-black text-slate-900 tracking-tight font-heading">
                                            Tren Performa Cabang
                                        </h2>
                                        <p className="text-slate-600 text-xs sm:text-sm font-medium mt-1.5 leading-relaxed">
                                            Data peringkat dihitung otomatis dari seluruh transaksi berstatus selesai.
                                            Ketuk salah satu kartu di atas untuk melihat daftar Top 10 lengkap.
                                        </p>
                                    </div>
                                </div>
                            </div>

                            <div className="bg-slate-900 rounded-2xl sm:rounded-3xl p-5 sm:p-7 text-white flex flex-row sm:flex-col items-center sm:items-start justify-between gap-4">
                                <div className="flex items-center sm:block gap-3">
                                    <Clock size={24} className="text-teal-400 sm:mb-3 shrink-0" aria-hidden="true" />
                                    <div>
                                        <h3 className="text-base font-black tracking-tight font-heading">
                                            Waktu Sinkron
                                        </h3>
                                        <p className="text-slate-300 text-xs font-semibold uppercase tracking-wider">
                                            Data Langsung
                                        </p>
                                    </div>
                                </div>
                                <div className="text-right sm:text-left">
                                    <p className="text-2xl sm:text-3xl font-black tracking-tight tabular-nums">
                                        {new Date().toLocaleTimeString('id-ID', {
                                            hour: '2-digit',
                                            minute: '2-digit',
                                        })}
                                    </p>
                                    <p className="text-[11px] text-teal-300 font-bold uppercase tracking-wider mt-0.5">
                                        Status: Sinkron
                                    </p>
                                </div>
                            </div>
                        </div>
                    </div>
                ) : (
                    <CustomerDatabaseTable
                        customers={customers}
                        searchTerm={searchTerm}
                        onSearchChange={handleSearchChange}
                        formatCurrency={formatCurrency}
                        showBranch={branches.length > 0}
                    />
                )}
            </div>

            {/* Ranking Detail Modal */}
            <Modal show={!!selectedRanking} onClose={() => setSelectedRanking(null)} maxWidth="2xl">
                <div className="p-5 sm:p-7">
                    <div className="flex justify-between items-start gap-3 mb-6">
                        <div className="flex items-center gap-3.5 min-w-0">
                            <div className="w-12 h-12 rounded-2xl bg-slate-900 flex items-center justify-center text-white shrink-0">
                                {selectedRanking?.icon}
                            </div>
                            <div className="min-w-0">
                                <h2 className="text-lg sm:text-2xl font-black text-slate-900 tracking-tight font-heading truncate">
                                    {selectedRanking?.title}
                                </h2>
                                <p className="text-[11px] font-extrabold text-slate-600 uppercase tracking-wider mt-0.5">
                                    Daftar Top 10 Performa
                                </p>
                            </div>
                        </div>
                        <button
                            type="button"
                            onClick={() => setSelectedRanking(null)}
                            aria-label="Tutup detail peringkat"
                            className="min-h-11 min-w-11 flex items-center justify-center hover:bg-slate-100 rounded-xl transition-colors text-slate-600 shrink-0"
                        >
                            <X size={20} aria-hidden="true" />
                        </button>
                    </div>

                    <div className="space-y-2.5">
                        {selectedRanking?.data?.length > 0 ? (
                            selectedRanking.data.map((item, index) => (
                                <div
                                    key={index}
                                    className={`flex items-center justify-between gap-3 p-3.5 sm:p-4 rounded-2xl border ${
                                        index === 0
                                            ? 'bg-amber-50/60 border-amber-200'
                                            : 'bg-slate-50/70 border-slate-200/70'
                                    }`}
                                >
                                    <div className="flex items-center gap-3 min-w-0">
                                        <div
                                            className={`w-8 h-8 sm:w-9 sm:h-9 rounded-full flex items-center justify-center text-xs font-black shrink-0 tabular-nums ${
                                                index === 0
                                                    ? 'bg-amber-500 text-white'
                                                    : index === 1
                                                    ? 'bg-slate-600 text-white'
                                                    : index === 2
                                                    ? 'bg-orange-600 text-white'
                                                    : 'bg-white border border-slate-200 text-slate-700'
                                            }`}
                                        >
                                            {index + 1}
                                        </div>
                                        <div className="min-w-0">
                                            <p className="font-black text-slate-900 text-sm sm:text-base truncate">
                                                {item.name || item.item_name}
                                            </p>
                                            {selectedRanking.type === 'customers' && (
                                                <p className="text-xs font-semibold text-slate-600 tabular-nums">
                                                    {item.phone || 'Tanpa Nomor HP'}
                                                </p>
                                            )}
                                        </div>
                                    </div>
                                    <div className="text-right shrink-0">
                                        <p className="text-sm sm:text-base font-black text-slate-900 tabular-nums">
                                            {selectedRanking.type === 'customers'
                                                ? `${item.transactions_count} Kunjungan`
                                                : selectedRanking.type === 'barbers'
                                                ? formatCurrency(
                                                      item.transaction_items_sum_commission_amount || 0
                                                  )
                                                : `${parseInt(item.total_sold || 0, 10)} Unit`}
                                        </p>
                                        <p className="text-[11px] font-bold text-slate-600 tabular-nums mt-0.5">
                                            {selectedRanking.type === 'customers'
                                                ? formatCurrency(item.transactions_sum_total_amount || 0)
                                                : selectedRanking.type === 'barbers'
                                                ? `${item.transaction_items_count} Layanan`
                                                : formatCurrency(item.total_revenue || 0)}
                                        </p>
                                    </div>
                                </div>
                            ))
                        ) : (
                            <p className="py-8 text-center text-sm font-semibold text-slate-600">
                                Belum ada data peringkat tersedia.
                            </p>
                        )}
                    </div>

                    <button
                        type="button"
                        onClick={() => setSelectedRanking(null)}
                        className="w-full min-h-12 mt-6 py-3.5 bg-slate-900 text-white rounded-xl sm:rounded-2xl text-xs font-extrabold uppercase tracking-wider hover:bg-slate-800 transition-colors"
                    >
                        Tutup Detail
                    </button>
                </div>
            </Modal>
        </AuthenticatedLayout>
    );
}
