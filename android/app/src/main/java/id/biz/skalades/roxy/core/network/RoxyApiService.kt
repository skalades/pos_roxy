package id.biz.skalades.roxy.core.network

import id.biz.skalades.roxy.data.model.*
import retrofit2.Response
import retrofit2.http.*

@JvmSuppressWildcards
interface RoxyApiService {
    // ── Auth & Profile ──────────────────────────────────────────
    @POST("api/v1/auth/login")
    suspend fun login(@Body body: Map<String, String>): Response<ApiEnvelope<LoginResponseDto>>

    @POST("api/v1/auth/logout")
    suspend fun logout(): Response<ApiEnvelope<Map<String, Any>>>

    @GET("api/v1/auth/me")
    suspend fun me(): Response<ApiEnvelope<MeResponseDto>>

    @PUT("api/v1/profile")
    suspend fun updateProfile(@Body body: Map<String, String>): Response<ApiEnvelope<Map<String, UserDto>>>

    @PUT("api/v1/profile/password")
    suspend fun updatePassword(@Body body: Map<String, String>): Response<ApiEnvelope<Map<String, Any>>>

    @HTTP(method = "DELETE", path = "api/v1/profile", hasBody = true)
    suspend fun deleteProfile(@Body body: Map<String, String>): Response<ApiEnvelope<Map<String, Any>>>

    // ── Dashboard ───────────────────────────────────────────────
    @GET("api/v1/dashboard")
    suspend fun dashboard(
        @Query("period") period: String? = null,
        @Query("start_date") startDate: String? = null,
        @Query("end_date") endDate: String? = null
    ): Response<ApiEnvelope<DashboardResponseDto>>

    // ── Commissions ─────────────────────────────────────────────
    @GET("api/v1/my-commissions")
    suspend fun myCommissions(
        @Query("filter") filter: String = "today",
        @Query("start_date") startDate: String? = null,
        @Query("end_date") endDate: String? = null
    ): Response<ApiEnvelope<CommissionResponseDto>>

    // ── Shifts ──────────────────────────────────────────────────
    @GET("api/v1/shifts")
    suspend fun shifts(): Response<ApiEnvelope<ShiftIndexResponseDto>>

    @POST("api/v1/shifts/open")
    suspend fun openShift(@Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, ShiftDto>>>

    @POST("api/v1/shifts/close")
    suspend fun closeShift(@Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, Any?>>>

    // ── POS ─────────────────────────────────────────────────────
    @GET("api/v1/pos/init")
    suspend fun posInit(): Response<ApiEnvelope<PosInitResponseDto>>

    @GET("api/v1/pos/products")
    suspend fun posProducts(
        @Query("search") search: String? = null,
        @Query("category_id") categoryId: Long? = null
    ): Response<ApiEnvelope<Map<String, List<ProductDto>>>>

    @GET("api/v1/pos/customers")
    suspend fun posCustomers(
        @Query("search") search: String? = null
    ): Response<ApiEnvelope<Map<String, List<CustomerDto>>>>

    @POST("api/v1/pos/customers")
    suspend fun createCustomer(@Body body: Map<String, String?>): Response<ApiEnvelope<Map<String, CustomerDto>>>

    @POST("api/v1/pos/transactions")
    suspend fun storeTransaction(@Body payload: StoreTransactionPayload): Response<ApiEnvelope<Map<String, TransactionDto>>>

    // ── Transactions ────────────────────────────────────────────
    @GET("api/v1/transactions")
    suspend fun transactions(
        @Query("search") search: String? = null,
        @Query("date_filter") dateFilter: String? = null,
        @Query("start_date") startDate: String? = null,
        @Query("end_date") endDate: String? = null,
        @Query("page") page: Int = 1
    ): Response<ApiEnvelope<PaginatedData<TransactionDto>>>

    @GET("api/v1/transactions/{id}")
    suspend fun transactionDetail(@Path("id") id: Long): Response<ApiEnvelope<Map<String, TransactionDto>>>

    @GET("api/v1/transactions/{id}/edit-meta")
    suspend fun transactionEditMeta(@Path("id") id: Long): Response<ApiEnvelope<TransactionEditMetaDto>>

    @PUT("api/v1/transactions/{id}")
    suspend fun updateTransaction(
        @Path("id") id: Long,
        @Body body: Map<String, Any>
    ): Response<ApiEnvelope<Map<String, TransactionDto>>>

    @DELETE("api/v1/transactions/{id}")
    suspend fun deleteTransaction(@Path("id") id: Long): Response<ApiEnvelope<Map<String, Any>>>

    // ── Attendance ──────────────────────────────────────────────
    @GET("api/v1/attendance")
    suspend fun attendance(
        @Query("date") date: String? = null,
        @Query("branch_id") branchId: Long? = null
    ): Response<ApiEnvelope<AttendanceIndexResponseDto>>

    @POST("api/v1/attendance/clock-in")
    suspend fun clockIn(@Body body: Map<String, Any>): Response<ApiEnvelope<Map<String, AttendanceDto>>>

    @POST("api/v1/attendance/clock-out")
    suspend fun clockOut(@Body body: Map<String, Any>): Response<ApiEnvelope<Map<String, AttendanceDto>>>

    // ── Expenses ────────────────────────────────────────────────
    @GET("api/v1/expenses")
    suspend fun expenses(): Response<ApiEnvelope<ExpensesResponseDto>>

    @POST("api/v1/expenses")
    suspend fun storeExpense(@Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, ExpenseDto>>>

    @DELETE("api/v1/expenses/{id}")
    suspend fun deleteExpense(@Path("id") id: Long): Response<ApiEnvelope<Map<String, Any>>>

    // ── Catalog: Categories, Services, Products ─────────────────
    @GET("api/v1/categories")
    suspend fun categories(
        @Query("search") search: String? = null,
        @Query("type") type: String? = null
    ): Response<ApiEnvelope<CategoriesResponseDto>>

    @POST("api/v1/categories")
    suspend fun storeCategory(@Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, CategoryDto>>>

    @PUT("api/v1/categories/{id}")
    suspend fun updateCategory(@Path("id") id: Long, @Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, CategoryDto>>>

    @DELETE("api/v1/categories/{id}")
    suspend fun deleteCategory(@Path("id") id: Long): Response<ApiEnvelope<Map<String, Any>>>

    @GET("api/v1/services")
    suspend fun services(
        @Query("search") search: String? = null,
        @Query("category_id") categoryId: Long? = null,
        @Query("branch_id") branchId: String? = null
    ): Response<ApiEnvelope<ServicesResponseDto>>

    @POST("api/v1/services")
    suspend fun storeService(@Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, ServiceDto>>>

    @PUT("api/v1/services/{id}")
    suspend fun updateService(@Path("id") id: Long, @Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, ServiceDto>>>

    @DELETE("api/v1/services/{id}")
    suspend fun deleteService(@Path("id") id: Long): Response<ApiEnvelope<Map<String, Any>>>

    @GET("api/v1/products")
    suspend fun products(
        @Query("search") search: String? = null,
        @Query("category_id") categoryId: Long? = null
    ): Response<ApiEnvelope<ProductsResponseDto>>

    @POST("api/v1/products")
    suspend fun storeProduct(@Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, ProductDto>>>

    @PUT("api/v1/products/{id}")
    suspend fun updateProduct(@Path("id") id: Long, @Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, ProductDto>>>

    @POST("api/v1/products/{id}/adjust-stock")
    suspend fun adjustStock(@Path("id") id: Long, @Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, ProductDto>>>

    @DELETE("api/v1/products/{id}")
    suspend fun deleteProduct(@Path("id") id: Long): Response<ApiEnvelope<Map<String, Any>>>

    // ── Management: Branches & Users ────────────────────────────
    @GET("api/v1/branches")
    suspend fun branches(
        @Query("search") search: String? = null,
        @Query("page") page: Int = 1
    ): Response<ApiEnvelope<BranchesResponseDto>>

    @POST("api/v1/branches")
    suspend fun storeBranch(@Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, BranchDto>>>

    @PUT("api/v1/branches/{id}")
    suspend fun updateBranch(@Path("id") id: Long, @Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, BranchDto>>>

    @DELETE("api/v1/branches/{id}")
    suspend fun deleteBranch(@Path("id") id: Long): Response<ApiEnvelope<Map<String, Any>>>

    @GET("api/v1/users")
    suspend fun users(
        @Query("search") search: String? = null,
        @Query("role") role: String? = null,
        @Query("branch_id") branchId: Long? = null,
        @Query("page") page: Int = 1
    ): Response<ApiEnvelope<UsersResponseDto>>

    @POST("api/v1/users")
    suspend fun storeUser(@Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, UserDto>>>

    @PUT("api/v1/users/{id}")
    suspend fun updateUser(@Path("id") id: Long, @Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, UserDto>>>

    @DELETE("api/v1/users/{id}")
    suspend fun deleteUser(@Path("id") id: Long): Response<ApiEnvelope<Map<String, Any>>>

    // ── Payroll ─────────────────────────────────────────────────
    @GET("api/v1/payroll")
    suspend fun payroll(
        @Query("period") period: String? = null,
        @Query("start_date") startDate: String? = null,
        @Query("end_date") endDate: String? = null,
        @Query("branch_id") branchId: Long? = null
    ): Response<ApiEnvelope<PayrollIndexResponseDto>>

    @GET("api/v1/payroll/{userId}")
    suspend fun payrollDetail(
        @Path("userId") userId: Long,
        @Query("start_date") startDate: String,
        @Query("end_date") endDate: String
    ): Response<ApiEnvelope<PayrollDetailResponseDto>>

    @POST("api/v1/payroll/generate")
    suspend fun generatePayroll(@Body body: Map<String, Any>): Response<ApiEnvelope<Map<String, Any?>>>

    // ── Ranking ─────────────────────────────────────────────────
    @GET("api/v1/ranking")
    suspend fun ranking(
        @Query("branch_id") branchId: Long? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int = 1
    ): Response<ApiEnvelope<RankingResponseDto>>

    // ── Reports ─────────────────────────────────────────────────
    @GET("api/v1/reports/finance")
    suspend fun financeReport(
        @Query("start_date") startDate: String,
        @Query("end_date") endDate: String,
        @Query("branch_id") branchId: Long? = null,
        @Query("barber_id") barberId: Long? = null
    ): Response<ApiEnvelope<FinanceReportResponseDto>>

    @GET("api/v1/reports/shifts")
    suspend fun shiftReports(
        @Query("branch_id") branchId: Long? = null,
        @Query("date") date: String? = null,
        @Query("status") status: String? = null,
        @Query("page") page: Int = 1
    ): Response<ApiEnvelope<ShiftReportsResponseDto>>

    @GET("api/v1/reports/shifts/{id}")
    suspend fun shiftReportDetail(@Path("id") id: Long): Response<ApiEnvelope<ShiftDetailResponseDto>>

    @PUT("api/v1/reports/shifts/{id}/correct")
    suspend fun correctShift(
        @Path("id") id: Long,
        @Body body: Map<String, Any?>
    ): Response<ApiEnvelope<Map<String, ShiftDto>>>

    @DELETE("api/v1/reports/shifts/{id}")
    suspend fun deleteShiftReport(@Path("id") id: Long): Response<ApiEnvelope<Map<String, Any>>>

    // ── Settings & Promotions ───────────────────────────────────
    @GET("api/v1/settings")
    suspend fun settings(): Response<ApiEnvelope<SettingsResponseDto>>

    @POST("api/v1/settings/ui")
    suspend fun updateBranding(@Body body: Map<String, String?>): Response<ApiEnvelope<Map<String, Any?>>>

    @POST("api/v1/settings/branch/{branchId}")
    suspend fun updateSettingBranch(
        @Path("branchId") branchId: Long,
        @Body body: Map<String, Any?>
    ): Response<ApiEnvelope<Map<String, BranchDto>>>

    @POST("api/v1/settings/loyalty")
    suspend fun updateLoyalty(@Body body: Map<String, Any>): Response<ApiEnvelope<Map<String, Any>>>

    @POST("api/v1/settings/promotions")
    suspend fun storePromotion(@Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, PromotionDto>>>

    @PUT("api/v1/settings/promotions/{id}")
    suspend fun updatePromotion(@Path("id") id: Long, @Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, PromotionDto>>>

    @DELETE("api/v1/settings/promotions/{id}")
    suspend fun deletePromotion(@Path("id") id: Long): Response<ApiEnvelope<Map<String, Any>>>

    // ── System Tools (Super Admin) ──────────────────────────────
    @GET("api/v1/system/feature-access")
    suspend fun featureAccess(): Response<ApiEnvelope<FeatureAccessResponseDto>>

    @PUT("api/v1/system/feature-access")
    suspend fun updateFeatureAccess(@Body body: Map<String, Any>): Response<ApiEnvelope<Map<String, Any?>>>

    @POST("api/v1/system/feature-access/reset")
    suspend fun resetFeatureAccess(): Response<ApiEnvelope<Map<String, Any?>>>

    @GET("api/v1/system/data-cleanup")
    suspend fun dataCleanup(): Response<ApiEnvelope<DataCleanupResponseDto>>

    @POST("api/v1/system/data-cleanup/preview")
    suspend fun previewCleanup(@Body body: Map<String, Any?>): Response<ApiEnvelope<CleanupPreviewResponseDto>>

    @POST("api/v1/system/data-cleanup/execute")
    suspend fun executeCleanup(@Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, Any?>>>

    @GET("api/v1/system/backup")
    suspend fun backups(): Response<ApiEnvelope<BackupResponseDto>>

    @POST("api/v1/system/backup/create")
    suspend fun createBackup(@Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, Any?>>>

    @POST("api/v1/system/backup/restore")
    suspend fun restoreBackup(@Body body: Map<String, Any?>): Response<ApiEnvelope<Map<String, Any?>>>

    @DELETE("api/v1/system/backup/{filename}")
    suspend fun deleteBackup(@Path("filename") filename: String): Response<ApiEnvelope<Map<String, Any>>>
}
