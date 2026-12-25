package id.biz.skalades.roxy.data.model

import com.google.gson.annotations.SerializedName

data class AttendanceDto(
    val id: Long = 0,
    @SerializedName("user_id") val userId: Long? = null,
    @SerializedName("branch_id") val branchId: Long? = null,
    val date: String? = null,
    @SerializedName("clock_in_at") val clockInAt: String? = null,
    @SerializedName("clock_out_at") val clockOutAt: String? = null,
    @SerializedName("clock_in_on_time") val clockInOnTime: Boolean? = null,
    @SerializedName("clock_in_photo") val clockInPhoto: String? = null,
    @SerializedName("clock_out_photo") val clockOutPhoto: String? = null,
    @SerializedName("clock_in_distance") val clockInDistance: Int? = null,
    @SerializedName("clock_out_distance") val clockOutDistance: Int? = null,
    @SerializedName("late_minutes") val lateMinutes: Int = 0,
    @SerializedName("total_hours") val totalHours: Double? = 0.0,
    val status: String? = null,
    val user: SimpleRef? = null,
    val branch: SimpleRef? = null
)

data class AttendanceIndexResponseDto(
    val attendance: AttendanceDto? = null,
    val branch: BranchDto? = null,
    @SerializedName("all_attendances") val allAttendances: List<AttendanceDto> = emptyList(),
    @SerializedName("is_admin") val isAdmin: Boolean = false,
    @SerializedName("is_super_admin") val isSuperAdmin: Boolean = false,
    val branches: List<SimpleRef> = emptyList()
)

data class ExpenseDto(
    val id: Long = 0,
    val amount: Double = 0.0,
    val reason: String = "",
    val notes: String? = null,
    val status: String? = "completed",
    @SerializedName("created_at") val createdAt: String? = null,
    val user: SimpleRef? = null,
    val shift: ShiftDto? = null
)

data class ExpensesResponseDto(
    val expenses: List<ExpenseDto> = emptyList(),
    @SerializedName("active_shift") val activeShift: ShiftDto? = null
)

data class CommissionItemDto(
    val id: Long = 0,
    @SerializedName("service_name") val serviceName: String = "",
    val quantity: Int = 1,
    val price: Double = 0.0,
    val commission: Double = 0.0,
    val time: String = ""
)

data class CommissionDailyDto(
    val date: String = "",
    @SerializedName("formatted_date") val formattedDate: String = "",
    @SerializedName("total_commission") val totalCommission: Double = 0.0,
    @SerializedName("total_services") val totalServices: Int = 0,
    val items: List<CommissionItemDto> = emptyList()
)

data class CommissionSummaryDto(
    @SerializedName("total_commission") val totalCommission: Double = 0.0,
    @SerializedName("total_services") val totalServices: Int = 0,
    @SerializedName("daily_breakdown") val dailyBreakdown: List<CommissionDailyDto> = emptyList()
)

data class CommissionResponseDto(
    val summary: CommissionSummaryDto = CommissionSummaryDto()
)

data class CategoriesResponseDto(val categories: List<CategoryDto> = emptyList())
data class ServicesResponseDto(
    val services: List<ServiceDto> = emptyList(),
    val categories: List<CategoryDto> = emptyList(),
    val branches: List<SimpleRef> = emptyList()
)
data class ProductsResponseDto(
    val products: List<ProductDto> = emptyList(),
    val categories: List<CategoryDto> = emptyList(),
    val branches: List<SimpleRef> = emptyList()
)

data class BranchesResponseDto(
    val items: List<BranchDto> = emptyList(),
    val meta: PaginationMeta = PaginationMeta(),
    val managers: List<SimpleRef> = emptyList()
)

data class UsersResponseDto(
    val items: List<UserDto> = emptyList(),
    val meta: PaginationMeta = PaginationMeta(),
    val branches: List<SimpleRef> = emptyList(),
    val roles: List<RoleOption> = emptyList()
)
