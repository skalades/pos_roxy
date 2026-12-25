package id.biz.skalades.roxy.data.model

import com.google.gson.annotations.SerializedName

data class PayrollRowDto(
    @SerializedName("user_id") val userId: Long = 0,
    val name: String = "",
    val role: String = "",
    @SerializedName("branch_name") val branchName: String? = null,
    @SerializedName("base_salary") val baseSalary: Double = 0.0,
    @SerializedName("total_commission") val totalCommission: Double = 0.0,
    @SerializedName("commission_amount") val commissionAmount: Double = 0.0,
    @SerializedName("late_count") val lateCount: Int = 0,
    @SerializedName("late_total_minutes") val lateTotalMinutes: Int = 0,
    @SerializedName("absent_count") val absentCount: Int = 0,
    @SerializedName("total_deduction") val totalDeduction: Double = 0.0,
    @SerializedName("net_salary") val netSalary: Double = 0.0,
    @SerializedName("attendance_days") val attendanceDays: Int = 0
)

data class PayrollIndexResponseDto(
    @SerializedName("payroll_data") val payrollData: List<PayrollRowDto> = emptyList(),
    val branches: List<SimpleRef> = emptyList()
)

data class PayrollDetailResponseDto(
    val payroll: PayrollRowDto? = null,
    val commissions: List<TransactionItemDto> = emptyList(),
    val lates: List<AttendanceDto> = emptyList(),
    val absents: List<AttendanceDto> = emptyList()
)

data class TopItemRankDto(
    @SerializedName("item_id") val itemId: Long = 0,
    @SerializedName("item_name") val itemName: String = "",
    @SerializedName("total_sold") val totalSold: Int = 0,
    @SerializedName("total_revenue") val totalRevenue: Double = 0.0
)

data class TopBarberRankDto(
    val id: Long = 0,
    val name: String = "",
    @SerializedName("transaction_items_sum_commission_amount") val totalCommission: Double = 0.0,
    @SerializedName("transaction_items_count") val totalCount: Int = 0
)

data class RankingsBucketDto(
    val customers: List<CustomerDto> = emptyList(),
    val services: List<TopItemRankDto> = emptyList(),
    val products: List<TopItemRankDto> = emptyList(),
    val barbers: List<TopBarberRankDto> = emptyList()
)

data class RankingResponseDto(
    val rankings: RankingsBucketDto = RankingsBucketDto(),
    val customers: PaginatedData<CustomerDto> = PaginatedData(),
    val branches: List<SimpleRef> = emptyList()
)

data class FinanceSummaryDto(
    @SerializedName("total_revenue") val totalRevenue: Double = 0.0,
    @SerializedName("actual_revenue") val actualRevenue: Double = 0.0,
    @SerializedName("pending_revenue") val pendingRevenue: Double = 0.0,
    @SerializedName("total_expenses") val totalExpenses: Double = 0.0,
    @SerializedName("total_commissions") val totalCommissions: Double = 0.0,
    @SerializedName("net_profit") val netProfit: Double = 0.0
)

data class TrendPointDto(
    val date: String = "",
    val total: Double = 0.0
)

data class PaymentMethodStatDto(
    @SerializedName("payment_method") val paymentMethod: String = "",
    val count: Int = 0,
    val total: Double = 0.0
)

data class LateStaffDetailDto(
    val id: Long = 0,
    val name: String = "",
    val role: String = "",
    val branch: String = "",
    @SerializedName("late_count") val lateCount: Int = 0,
    @SerializedName("late_minutes") val lateMinutes: Int = 0,
    val deduction: Double = 0.0
)

data class AttendanceStatsDto(
    @SerializedName("total_late_staff") val totalLateStaff: Int = 0,
    @SerializedName("total_late_count") val totalLateCount: Int = 0,
    @SerializedName("total_late_minutes") val totalLateMinutes: Int = 0,
    @SerializedName("total_deduction") val totalDeduction: Double = 0.0,
    @SerializedName("staff_details") val staffDetails: List<LateStaffDetailDto> = emptyList()
)

data class BarberPerfServiceDto(
    @SerializedName("item_name") val itemName: String = "",
    val qty: Int = 0,
    val total: Double = 0.0,
    @SerializedName("total_commission") val totalCommission: Double = 0.0
)

data class SelectedBarberPerfDto(
    val barber: SimpleRef? = null,
    @SerializedName("total_commission") val totalCommission: Double = 0.0,
    @SerializedName("total_services") val totalServices: Int = 0,
    @SerializedName("total_revenue") val totalRevenue: Double = 0.0,
    val services: List<BarberPerfServiceDto> = emptyList()
)

data class FinanceReportResponseDto(
    val summary: FinanceSummaryDto = FinanceSummaryDto(),
    @SerializedName("revenue_trend") val revenueTrend: List<TrendPointDto> = emptyList(),
    @SerializedName("payment_methods") val paymentMethods: List<PaymentMethodStatDto> = emptyList(),
    @SerializedName("top_items") val topItems: List<BreakdownItemDto> = emptyList(),
    @SerializedName("pending_items") val pendingItems: List<BreakdownItemDto> = emptyList(),
    val branches: List<SimpleRef> = emptyList(),
    val barbers: List<SimpleRef> = emptyList(),
    @SerializedName("selected_barber_performance") val selectedBarberPerformance: SelectedBarberPerfDto? = null,
    @SerializedName("attendance_stats") val attendanceStats: AttendanceStatsDto = AttendanceStatsDto()
)

data class ShiftReportsResponseDto(
    val items: List<ShiftDto> = emptyList(),
    val meta: PaginationMeta = PaginationMeta(),
    val branches: List<SimpleRef> = emptyList()
)

data class ShiftDetailResponseDto(
    val shift: ShiftDto,
    @SerializedName("cash_sales") val cashSales: Double = 0.0,
    @SerializedName("cash_expenses") val cashExpenses: Double = 0.0,
    @SerializedName("expected_balance") val expectedBalance: Double = 0.0,
    @SerializedName("payment_summary") val paymentSummary: Map<String, Double> = emptyMap(),
    @SerializedName("barber_commissions") val barberCommissions: List<BarberCommissionSumDto> = emptyList(),
    @SerializedName("services_total") val servicesTotal: Double = 0.0,
    @SerializedName("products_total") val productsTotal: Double = 0.0,
    @SerializedName("services_breakdown") val servicesBreakdown: List<BreakdownItemDto> = emptyList(),
    @SerializedName("products_breakdown") val productsBreakdown: List<BreakdownItemDto> = emptyList(),
    @SerializedName("total_discount") val totalDiscount: Double = 0.0,
    @SerializedName("discount_breakdown") val discountBreakdown: List<DiscountBreakdownDto> = emptyList()
)
