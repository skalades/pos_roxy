package id.biz.skalades.roxy.data.model

import com.google.gson.annotations.SerializedName

data class ApiEnvelope<T>(
    val success: Boolean = false,
    val message: String? = null,
    val data: T? = null,
    val errors: Map<String, List<String>>? = null
)

data class PaginationMeta(
    @SerializedName("current_page") val currentPage: Int = 1,
    @SerializedName("last_page") val lastPage: Int = 1,
    @SerializedName("per_page") val perPage: Int = 15,
    val total: Int = 0
)

data class PaginatedData<T>(
    val items: List<T> = emptyList(),
    val meta: PaginationMeta = PaginationMeta()
)

data class SimpleRef(
    val id: Long = 0,
    val name: String? = null,
    val code: String? = null,
    val role: String? = null,
    val phone: String? = null,
    val address: String? = null,
    @SerializedName("commission_rate") val commissionRate: Double? = null
)

data class RoleOption(
    val label: String = "",
    val value: String = ""
)

data class EmptyData(
    val ok: Boolean = true
)
