package id.biz.skalades.roxy.data.model

import com.google.gson.annotations.SerializedName

data class SettingsResponseDto(
    val settings: Map<String, String?> = emptyMap(),
    val branches: List<BranchDto> = emptyList(),
    val promotions: List<PromotionDto> = emptyList()
)

data class FeatureMatrixItemDto(
    val key: String = "",
    val name: String = "",
    val description: String = "",
    val icon: String = "",
    val color: String = "teal",
    val group: String = "operations",
    val access: Map<String, Boolean> = emptyMap()
)

data class RoleSummaryDto(
    val enabled: Int = 0,
    val total: Int = 0
)

data class FeatureAccessResponseDto(
    val features: List<FeatureMatrixItemDto> = emptyList(),
    val roles: List<String> = emptyList(),
    @SerializedName("role_labels") val roleLabels: Map<String, String> = emptyMap(),
    val groups: Map<String, String> = emptyMap(),
    val summary: Map<String, RoleSummaryDto> = emptyMap()
)

data class CleanupModuleDto(
    @SerializedName(value = "id", alternate = ["key"]) val id: String = "",
    val name: String = "",
    val description: String = "",
    val category: String? = null,
    val impact: String? = null
)

data class CleanupLogDto(
    val id: Long = 0,
    @SerializedName("formatted_period") val formattedPeriod: String? = null,
    @SerializedName("total_records_deleted") val totalRecordsDeleted: Int = 0,
    @SerializedName("total_files_deleted") val totalFilesDeleted: Int = 0,
    @SerializedName("formatted_freed_size") val formattedFreedSize: String? = null,
    @SerializedName("created_at") val createdAt: String? = null
)

data class DataCleanupResponseDto(
    val branches: List<SimpleRef> = emptyList(),
    val modules: List<CleanupModuleDto> = emptyList(),
    @SerializedName("disk_usage") val diskUsage: Map<String, Any?> = emptyMap(),
    @SerializedName("recent_logs") val recentLogs: List<CleanupLogDto> = emptyList(),
    @SerializedName("default_start_year") val defaultStartYear: Int = 2026,
    @SerializedName("default_start_month") val defaultStartMonth: Int = 1,
    @SerializedName("default_end_year") val defaultEndYear: Int = 2026,
    @SerializedName("default_end_month") val defaultEndMonth: Int = 12
)

data class CleanupPreviewResponseDto(
    val preview: Map<String, Any?> = emptyMap()
)

data class BackupItemDto(
    val filename: String = "",
    @SerializedName("formatted_size") val formattedSize: String? = null,
    @SerializedName("period_filter") val periodFilter: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    val type: String? = null
)

data class BackupResponseDto(
    val stats: Map<String, Any?> = emptyMap(),
    val backups: List<BackupItemDto> = emptyList()
)
