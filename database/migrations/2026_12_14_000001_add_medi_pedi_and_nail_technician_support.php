<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        if (Schema::hasTable('services')) {
            Schema::table('services', function (Blueprint $table) {
                if (!Schema::hasColumn('services', 'requires_barber')) {
                    $table->boolean('requires_barber')->default(true)->after('is_active');
                }
                if (!Schema::hasColumn('services', 'requires_nail_technician')) {
                    $table->boolean('requires_nail_technician')->default(false)->after('requires_barber');
                }
            });
        }

        if (Schema::hasTable('transaction_items')) {
            Schema::table('transaction_items', function (Blueprint $table) {
                if (!Schema::hasColumn('transaction_items', 'nail_technician_id')) {
                    $table->foreignId('nail_technician_id')
                        ->nullable()
                        ->after('barber_id')
                        ->constrained('users')
                        ->nullOnDelete();
                }
                if (!Schema::hasColumn('transaction_items', 'nail_commission_rate')) {
                    $table->decimal('nail_commission_rate', 5, 2)->default(0)->after('commission_amount');
                }
                if (!Schema::hasColumn('transaction_items', 'nail_commission_amount')) {
                    $table->decimal('nail_commission_amount', 15, 2)->default(0)->after('nail_commission_rate');
                }
            });
        }

        if (in_array(DB::getDriverName(), ['mysql', 'mariadb'], true)) {
            if (Schema::hasTable('users') && Schema::hasColumn('users', 'role')) {
                DB::statement("ALTER TABLE users MODIFY COLUMN role ENUM('super_admin','admin','manager','cashier','barber','nail_technician') NOT NULL");
            }
            if (Schema::hasTable('payroll_settings') && Schema::hasColumn('payroll_settings', 'role')) {
                DB::statement("ALTER TABLE payroll_settings MODIFY COLUMN role ENUM('super_admin','admin','manager','cashier','barber','nail_technician') NOT NULL");
            }
        }
    }

    public function down(): void
    {
        if (in_array(DB::getDriverName(), ['mysql', 'mariadb'], true)) {
            if (Schema::hasTable('users') && Schema::hasColumn('users', 'role')) {
                DB::statement("ALTER TABLE users MODIFY COLUMN role ENUM('super_admin','admin','manager','cashier','barber') NOT NULL");
            }
            if (Schema::hasTable('payroll_settings') && Schema::hasColumn('payroll_settings', 'role')) {
                DB::statement("ALTER TABLE payroll_settings MODIFY COLUMN role ENUM('super_admin','admin','manager','cashier','barber') NOT NULL");
            }
        }

        if (Schema::hasTable('transaction_items')) {
            Schema::table('transaction_items', function (Blueprint $table) {
                if (Schema::hasColumn('transaction_items', 'nail_technician_id')) {
                    $table->dropForeign(['nail_technician_id']);
                    $table->dropColumn('nail_technician_id');
                }
                if (Schema::hasColumn('transaction_items', 'nail_commission_rate')) {
                    $table->dropColumn('nail_commission_rate');
                }
                if (Schema::hasColumn('transaction_items', 'nail_commission_amount')) {
                    $table->dropColumn('nail_commission_amount');
                }
            });
        }

        if (Schema::hasTable('services')) {
            Schema::table('services', function (Blueprint $table) {
                if (Schema::hasColumn('services', 'requires_nail_technician')) {
                    $table->dropColumn('requires_nail_technician');
                }
                if (Schema::hasColumn('services', 'requires_barber')) {
                    $table->dropColumn('requires_barber');
                }
            });
        }
    }
};
