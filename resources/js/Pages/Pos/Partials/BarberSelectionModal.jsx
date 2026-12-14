import React, { useEffect, useState } from 'react';
import Modal from '@/Components/Modal';
import * as Icons from 'lucide-react';

export default function BarberSelectionModal({
    show,
    onClose,
    barbers = [],
    nailTechnicians = [],
    onSelect,
    selectedItem,
}) {
    const needsBarber = selectedItem ? (selectedItem.requires_barber ?? true) : true;
    const needsNailTech = selectedItem ? Boolean(selectedItem.requires_nail_technician) : false;

    const [step, setStep] = useState('barber');
    const [chosenBarber, setChosenBarber] = useState(null);

    useEffect(() => {
        if (show) {
            setChosenBarber(null);
            setStep(needsBarber ? 'barber' : 'nail_tech');
        }
    }, [show, selectedItem?.id, needsBarber, needsNailTech]);

    const capitalize = (str) => {
        if (!str) return '';
        return str.toLowerCase().split(' ').map(word => word.charAt(0).toUpperCase() + word.slice(1)).join(' ');
    };

    const isNailStep = step === 'nail_tech';
    const staffList = isNailStep ? nailTechnicians : barbers;

    const handleStaffClick = (staff) => {
        if (!isNailStep) {
            if (needsNailTech) {
                setChosenBarber(staff);
                setStep('nail_tech');
            } else {
                onSelect(staff, null);
            }
        } else {
            onSelect(needsBarber ? chosenBarber : null, staff);
        }
    };

    const title = isNailStep ? 'Pilih Nail Technician' : 'Pilih Barber';
    const roleLabel = isNailStep ? 'Nail Technician' : 'Barber Aktif';

    return (
        <Modal show={show} onClose={onClose} maxWidth="md">
            <div className="p-8">
                <div className="flex items-center justify-between mb-6">
                    <div>
                        <div className="flex items-center gap-2">
                            {isNailStep && needsBarber && (
                                <button
                                    type="button"
                                    onClick={() => setStep('barber')}
                                    className="p-1.5 hover:bg-slate-100 rounded-xl text-slate-500 transition-all active:scale-90"
                                    title="Kembali pilih Barber"
                                >
                                    <Icons.ArrowLeft size={18} />
                                </button>
                            )}
                            <h3 className="text-2xl font-black text-slate-900 leading-tight">{title}</h3>
                        </div>
                        <p className="text-sm text-slate-500 font-medium mt-1">
                            Siapa yang melayani <span className="text-roxy-primary font-bold">{selectedItem?.name}</span>?
                        </p>
                    </div>
                    <button onClick={onClose} className="p-2.5 hover:bg-slate-100 rounded-2xl text-slate-400 transition-all active:scale-90">
                        <Icons.X size={24} />
                    </button>
                </div>

                {needsBarber && needsNailTech && (
                    <div className="flex items-center gap-2 mb-6 text-[11px] font-black uppercase tracking-wider">
                        <span className={`px-3 py-1.5 rounded-xl border ${
                            !isNailStep
                                ? 'bg-roxy-primary/10 text-roxy-primary border-roxy-primary/30'
                                : 'bg-emerald-50 text-emerald-700 border-emerald-200'
                        }`}>
                            1. Barber {chosenBarber ? `(${capitalize(chosenBarber.name)})` : ''}
                        </span>
                        <Icons.ChevronRight size={14} className="text-slate-300" />
                        <span className={`px-3 py-1.5 rounded-xl border ${
                            isNailStep
                                ? 'bg-rose-50 text-rose-600 border-rose-200'
                                : 'bg-slate-50 text-slate-400 border-slate-100'
                        }`}>
                            2. Nail Technician
                        </span>
                    </div>
                )}

                {staffList.length > 0 ? (
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                        {staffList.map((staff) => (
                            <button
                                key={staff.id}
                                type="button"
                                onClick={(e) => {
                                    e.preventDefault();
                                    handleStaffClick(staff);
                                }}
                                className={`flex items-center gap-4 p-5 bg-slate-50 border-2 border-slate-100 rounded-[1.8rem] transition-all group text-left relative overflow-hidden active:scale-95 ${
                                    isNailStep
                                        ? 'hover:bg-rose-50/70 hover:border-rose-400'
                                        : 'hover:bg-roxy-primary/10 hover:border-roxy-primary'
                                }`}
                            >
                                <div className={`w-14 h-14 rounded-2xl text-white flex items-center justify-center font-black text-xl group-hover:scale-110 transition-transform relative z-10 shadow-lg ${
                                    isNailStep
                                        ? 'bg-rose-500 shadow-rose-500/20'
                                        : 'bg-roxy-primary shadow-roxy-primary/20'
                                }`}>
                                    {staff.name.charAt(0).toUpperCase()}
                                </div>
                                <div className="relative z-10">
                                    <p className="font-bold text-slate-900 text-base leading-tight">{capitalize(staff.name)}</p>
                                    <p className="text-[10px] text-slate-500 uppercase font-black tracking-widest mt-1">{roleLabel}</p>
                                </div>
                                <div className="ml-auto relative z-10 opacity-0 group-hover:opacity-100 transition-all translate-x-2 group-hover:translate-x-0">
                                    <Icons.ChevronRight size={20} className={isNailStep ? 'text-rose-500' : 'text-roxy-primary'} />
                                </div>
                            </button>
                        ))}
                    </div>
                ) : (
                    <div className="p-8 text-center bg-slate-50 rounded-2xl border border-dashed border-slate-200">
                        <p className="text-sm font-bold text-slate-600">
                            Belum ada {isNailStep ? 'Nail Technician' : 'Barber'} aktif di cabang ini.
                        </p>
                        <p className="text-xs text-slate-400 mt-1">
                            Tambahkan pegawai dengan role tersebut di menu Manajemen User.
                        </p>
                    </div>
                )}
            </div>
        </Modal>
    );
}
