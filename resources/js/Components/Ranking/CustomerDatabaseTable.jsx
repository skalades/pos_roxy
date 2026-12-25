import React from 'react';
import { Link } from '@inertiajs/react';
import { Users, Search, History } from 'lucide-react';
import Pagination from '@/Components/Pagination';

export default function CustomerDatabaseTable({
    customers,
    searchTerm,
    onSearchChange,
    formatCurrency,
    showBranch = false,
}) {
    const customerList = customers.data || [];

    return (
        <div className="bg-white rounded-2xl sm:rounded-3xl border border-slate-200/80 overflow-hidden shadow-xs">
            <div className="p-4 sm:p-6 lg:p-8 border-b border-slate-100 flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4">
                <div>
                    <h2 className="text-lg sm:text-2xl font-black text-slate-900 tracking-tight font-heading">
                        Database Pelanggan
                    </h2>
                    <p className="text-slate-600 font-bold text-xs mt-1 uppercase tracking-wider flex items-center gap-1.5">
                        <Users size={14} className="text-roxy-primary" aria-hidden="true" />
                        <span>{customers.total || 0} Pelanggan Terdaftar</span>
                    </p>
                </div>
                <div className="relative w-full sm:w-80">
                    <label htmlFor="customer-db-search" className="sr-only">
                        Cari nama atau nomor telepon pelanggan
                    </label>
                    <Search
                        className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-500"
                        size={17}
                        aria-hidden="true"
                    />
                    <input
                        id="customer-db-search"
                        type="search"
                        placeholder="Cari nama atau telepon..."
                        className="w-full min-h-11 bg-slate-50 border border-slate-200 rounded-xl py-2.5 pl-11 pr-4 text-sm font-semibold text-slate-800 placeholder:text-slate-500 focus:bg-white focus:ring-2 focus:ring-roxy-primary/20 focus:border-roxy-primary"
                        value={searchTerm}
                        onChange={(e) => onSearchChange(e.target.value)}
                    />
                </div>
            </div>

            {customerList.length === 0 ? (
                <div className="py-14 px-4 text-center">
                    <div className="flex flex-col items-center gap-3">
                        <Users size={40} className="text-slate-400" aria-hidden="true" />
                        <p className="text-slate-600 font-bold text-sm">
                            Tidak ada data pelanggan yang cocok.
                        </p>
                    </div>
                </div>
            ) : (
                <>
                    {/* Mobile Customer Cards */}
                    <div className="md:hidden divide-y divide-slate-100">
                        {customerList.map((customer) => {
                            const isVip = customer.transactions_count > 5;
                            return (
                                <div key={customer.id} className="p-4 space-y-3">
                                    <div className="flex items-start justify-between gap-3">
                                        <div className="flex items-center gap-3 min-w-0">
                                            <div className="w-11 h-11 rounded-xl bg-slate-100 flex items-center justify-center text-slate-700 font-black text-base shrink-0">
                                                {customer.name?.charAt(0).toUpperCase() || '?'}
                                            </div>
                                            <div className="min-w-0">
                                                <p className="font-black text-slate-900 text-sm truncate">
                                                    {customer.name}
                                                </p>
                                                <p className="text-xs font-semibold text-slate-600 tabular-nums">
                                                    {customer.phone || 'Tanpa Nomor HP'}
                                                </p>
                                                {showBranch && customer.branch?.name && (
                                                    <p className="text-[11px] font-bold text-slate-500 mt-0.5 truncate">
                                                        {customer.branch.name}
                                                    </p>
                                                )}
                                                {customer.creator?.name && (
                                                    <p className="text-[11px] font-medium text-slate-500 mt-0.5 truncate">
                                                        Diinput: {customer.creator.name}
                                                    </p>
                                                )}
                                            </div>
                                        </div>
                                        <span
                                            className={`px-2.5 py-1 rounded-lg text-[10px] font-extrabold uppercase tracking-wider border shrink-0 ${
                                                isVip
                                                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                                                    : 'bg-slate-100 text-slate-700 border-slate-200'
                                            }`}
                                        >
                                            {isVip ? 'VIP' : 'Reguler'}
                                        </span>
                                    </div>

                                    <div className="flex items-center justify-between gap-3 pt-2.5 border-t border-slate-100">
                                        <div className="flex items-center gap-4 text-xs">
                                            <div>
                                                <span className="text-[10px] font-bold text-slate-600 uppercase block">
                                                    Kunjungan
                                                </span>
                                                <span className="font-black text-slate-900 tabular-nums">
                                                    {customer.transactions_count} Kali
                                                </span>
                                            </div>
                                            <div>
                                                <span className="text-[10px] font-bold text-slate-600 uppercase block">
                                                    Total Belanja
                                                </span>
                                                <span className="font-black text-roxy-primary tabular-nums">
                                                    {formatCurrency(
                                                        customer.transactions_sum_total_amount || 0
                                                    )}
                                                </span>
                                            </div>
                                        </div>

                                        <Link
                                            href={route('transactions.index', { search: customer.name })}
                                            className="min-h-10 px-3 py-2 rounded-xl bg-slate-100 hover:bg-slate-200 text-slate-800 text-xs font-extrabold inline-flex items-center gap-1.5 shrink-0"
                                        >
                                            <History size={14} aria-hidden="true" />
                                            <span>Riwayat</span>
                                        </Link>
                                    </div>
                                </div>
                            );
                        })}
                    </div>

                    {/* Desktop Table */}
                    <div className="hidden md:block overflow-x-auto">
                        <table className="w-full text-left">
                            <thead>
                                <tr className="bg-slate-50 border-b border-slate-200/70">
                                    <th className="px-6 py-4 text-[11px] font-extrabold text-slate-600 uppercase tracking-wider">
                                        Pelanggan
                                    </th>
                                    <th className="px-6 py-4 text-[11px] font-extrabold text-slate-600 uppercase tracking-wider">
                                        Kunjungan
                                    </th>
                                    <th className="px-6 py-4 text-[11px] font-extrabold text-slate-600 uppercase tracking-wider">
                                        Total Belanja
                                    </th>
                                    <th className="px-6 py-4 text-[11px] font-extrabold text-slate-600 uppercase tracking-wider">
                                        Status
                                    </th>
                                    <th className="px-6 py-4 text-right text-[11px] font-extrabold text-slate-600 uppercase tracking-wider">
                                        Aksi
                                    </th>
                                </tr>
                            </thead>
                            <tbody className="divide-y divide-slate-100">
                                {customerList.map((customer) => {
                                    const isVip = customer.transactions_count > 5;
                                    return (
                                        <tr key={customer.id} className="hover:bg-slate-50/80 transition-colors">
                                            <td className="px-6 py-4">
                                                <div className="flex items-center gap-3.5">
                                                    <div className="w-10 h-10 rounded-xl bg-slate-100 flex items-center justify-center text-slate-700 font-black text-sm shrink-0">
                                                        {customer.name?.charAt(0).toUpperCase() || '?'}
                                                    </div>
                                                    <div>
                                                        <p className="font-black text-slate-900 text-sm">
                                                            {customer.name}
                                                        </p>
                                                        <p className="text-xs font-semibold text-slate-600 tabular-nums">
                                                            {customer.phone || 'Tanpa Nomor HP'}
                                                        </p>
                                                        {showBranch && customer.branch?.name && (
                                                            <p className="text-[11px] font-bold text-slate-500 mt-0.5">
                                                                {customer.branch.name}
                                                            </p>
                                                        )}
                                                        {customer.creator?.name && (
                                                            <p className="text-[11px] font-medium text-slate-500 mt-0.5">
                                                                Diinput: {customer.creator.name}
                                                            </p>
                                                        )}
                                                    </div>
                                                </div>
                                            </td>
                                            <td className="px-6 py-4">
                                                <span className="text-base font-black text-slate-900 tabular-nums">
                                                    {customer.transactions_count}
                                                </span>{' '}
                                                <span className="text-xs font-semibold text-slate-600">Kali</span>
                                            </td>
                                            <td className="px-6 py-4">
                                                <span className="font-black text-slate-900 text-sm tabular-nums">
                                                    {formatCurrency(
                                                        customer.transactions_sum_total_amount || 0
                                                    )}
                                                </span>
                                            </td>
                                            <td className="px-6 py-4">
                                                <span
                                                    className={`px-3 py-1 rounded-lg text-[10px] font-extrabold uppercase tracking-wider border ${
                                                        isVip
                                                            ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                                                            : 'bg-slate-100 text-slate-700 border-slate-200'
                                                    }`}
                                                >
                                                    {isVip ? 'VIP' : 'Reguler'}
                                                </span>
                                            </td>
                                            <td className="px-6 py-4 text-right">
                                                <Link
                                                    href={route('transactions.index', {
                                                        search: customer.name,
                                                    })}
                                                    className="min-h-10 px-3.5 py-2 rounded-xl bg-slate-100 hover:bg-roxy-primary text-slate-800 hover:text-white text-xs font-extrabold inline-flex items-center gap-1.5 transition-colors"
                                                >
                                                    <History size={14} aria-hidden="true" />
                                                    <span>Riwayat</span>
                                                </Link>
                                            </td>
                                        </tr>
                                    );
                                })}
                            </tbody>
                        </table>
                    </div>
                </>
            )}

            {customers.links && customerList.length > 0 && (
                <div className="p-4 sm:p-6 border-t border-slate-100">
                    <Pagination links={customers.links} />
                </div>
            )}
        </div>
    );
}
