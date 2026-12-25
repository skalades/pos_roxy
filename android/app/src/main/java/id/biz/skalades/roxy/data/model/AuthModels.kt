package id.biz.skalades.roxy.data.model

import com.google.gson.annotations.SerializedName

data class AppSettingsDto(
    @SerializedName("app_name") val appName: String? = "Roxy POS",
    @SerializedName("app_logo") val appLogo: String? = null,
    @SerializedName("receipt_logo") val receiptLogo: String? = null,
    @SerializedName("app_website") val appWebsite: String? = null,
    @SerializedName("app_instagram") val appInstagram: String? = null,
    @SerializedName("app_whatsapp") val appWhatsapp: String? = null
)

data class NavItemDto(
    val key: String = "",
    @SerializedName("short_title") val shortTitle: String = "",
    val title: String = "",
    val description: String = "",
    val icon: String = "",
    val href: String = "",
    val color: String = "teal",
    val group: String = "operations"
)

data class BranchDto(
    val id: Long = 0,
    val name: String = "",
    val code: String? = null,
    val address: String? = null,
    val phone: String? = null,
    val email: String? = null,
    @SerializedName("manager_id") val managerId: Long? = null,
    val manager: SimpleRef? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerializedName("geofence_radius") val geofenceRadius: Int? = 100,
    @SerializedName("opening_time") val openingTime: String? = null,
    @SerializedName("closing_time") val closingTime: String? = null,
    @SerializedName("tax_rate") val taxRate: Double? = 10.0,
    @SerializedName("enable_tax") val enableTax: Boolean? = true,
    @SerializedName("is_active") val isActive: Boolean = true,
    @SerializedName("require_attendance_for_shift") val requireAttendanceForShift: Boolean? = false,
    @SerializedName("strict_attendance_policy") val strictAttendancePolicy: Boolean? = true,
    @SerializedName("enable_attendance_deduction") val enableAttendanceDeduction: Boolean? = false,
    @SerializedName("late_penalty_amount") val latePenaltyAmount: Double? = 0.0,
    @SerializedName("late_penalty_interval") val latePenaltyInterval: Int? = 15,
    @SerializedName("late_penalty_per_interval") val latePenaltyPerInterval: Double? = 0.0,
    @SerializedName("late_penalty_per_minute") val latePenaltyPerMinute: Double? = 0.0,
    @SerializedName("late_grace_period_minutes") val lateGracePeriodMinutes: Int? = 0,
    @SerializedName("late_penalty_apply_from") val latePenaltyApplyFrom: String? = null,
    @SerializedName("enable_absent_penalty") val enableAbsentPenalty: Boolean? = false,
    @SerializedName("absent_penalty_amount") val absentPenaltyAmount: Double? = 0.0,
    val website: String? = null,
    val instagram: String? = null,
    val whatsapp: String? = null
)

data class UserDto(
    val id: Long = 0,
    @SerializedName("branch_id") val branchId: Long? = null,
    val name: String = "",
    val email: String = "",
    val phone: String? = null,
    val role: String = "",
    @SerializedName("commission_rate") val commissionRate: Double? = 0.0,
    @SerializedName("monthly_salary") val monthlySalary: Double? = 0.0,
    @SerializedName("hire_date") val hireDate: String? = null,
    @SerializedName("work_start_time") val workStartTime: String? = null,
    @SerializedName("work_end_time") val workEndTime: String? = null,
    @SerializedName("is_active") val isActive: Boolean = true,
    @SerializedName("can_access_all_branches") val canAccessAllBranches: Boolean? = false,
    val avatar: String? = null,
    val branch: BranchDto? = null
)

data class LoginResponseDto(
    val token: String = "",
    val user: UserDto,
    val navigation: List<NavItemDto> = emptyList(),
    @SerializedName("app_settings") val appSettings: AppSettingsDto? = null
)

data class MeResponseDto(
    val user: UserDto,
    val navigation: List<NavItemDto> = emptyList(),
    @SerializedName("app_settings") val appSettings: AppSettingsDto? = null
)

data class DashboardStatDto(
    val title: String = "",
    val value: String = "",
    val icon: String = "TrendingUp",
    val color: String = "teal"
)

data class BranchSummaryDto(
    val id: Long = 0,
    val name: String = "",
    val revenue: String = "Rp 0",
    val customers: Int = 0,
    val ontime: Int = 0,
    val late: Int = 0,
    @SerializedName("late_names") val lateNames: List<String> = emptyList()
)

data class DashboardFiltersDto(
    val period: String = "today",
    @SerializedName("start_date") val startDate: String = "",
    @SerializedName("end_date") val endDate: String = "",
    @SerializedName("active_label") val activeLabel: String = "Hari Ini",
    @SerializedName("formatted_range") val formattedRange: String = ""
)

data class DashboardConfigDto(
    val title: String = "Dashboard",
    @SerializedName("nav_cards") val navCards: List<NavItemDto> = emptyList(),
    val stats: List<DashboardStatDto> = emptyList(),
    @SerializedName("active_shift") val activeShift: ShiftDto? = null,
    @SerializedName("expenses_enabled") val expensesEnabled: Boolean = false,
    @SerializedName("branch_summaries") val branchSummaries: List<BranchSummaryDto>? = null,
    val filters: DashboardFiltersDto? = null
)

data class DashboardResponseDto(
    val role: String = "",
    val config: DashboardConfigDto = DashboardConfigDto(),
    val navigation: List<NavItemDto> = emptyList(),
    @SerializedName("app_settings") val appSettings: AppSettingsDto? = null
)
