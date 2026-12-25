package id.biz.skalades.roxy.data.repository

import android.net.Uri
import id.biz.skalades.roxy.core.network.ApiClient
import id.biz.skalades.roxy.core.network.safeApiCall
import id.biz.skalades.roxy.core.storage.SessionStore
import id.biz.skalades.roxy.data.model.StoreTransactionPayload
import kotlinx.coroutines.flow.SharedFlow

class RoxyRepository(
    val sessionStore: SessionStore,
    val apiClient: ApiClient
) {
    private val api get() = apiClient.service()
    val sessionExpired: SharedFlow<Unit> get() = apiClient.sessionExpired

    fun setBaseUrl(url: String) {
        sessionStore.baseUrl = url
        apiClient.reset()
    }

    // Auth & Profile
    suspend fun login(email: String, password: String) = safeApiCall {
        api.login(mapOf("email" to email, "password" to password, "device_name" to "roxy-android"))
    }
    suspend fun logout() = safeApiCall { api.logout() }
    suspend fun me() = safeApiCall { api.me() }
    suspend fun updateProfile(name: String, email: String) = safeApiCall {
        api.updateProfile(mapOf("name" to name, "email" to email))
    }
    suspend fun updatePassword(current: String, newPw: String, confirm: String) = safeApiCall {
        api.updatePassword(mapOf("current_password" to current, "password" to newPw, "password_confirmation" to confirm))
    }
    suspend fun deleteProfile(password: String) = safeApiCall { api.deleteProfile(mapOf("password" to password)) }

    // Dashboard & Commissions
    suspend fun dashboard(period: String = "today", start: String? = null, end: String? = null) =
        safeApiCall { api.dashboard(period, start, end) }
    suspend fun myCommissions(filter: String = "today", start: String? = null, end: String? = null) =
        safeApiCall { api.myCommissions(filter, start, end) }

    // Shifts
    suspend fun shifts() = safeApiCall { api.shifts() }
    suspend fun openShift(openingBalance: Double, notes: String?) =
        safeApiCall { api.openShift(mapOf("opening_balance" to openingBalance, "notes" to notes)) }
    suspend fun closeShift(closingBalance: Double, notes: String?) =
        safeApiCall { api.closeShift(mapOf("closing_balance" to closingBalance, "notes" to notes)) }

    // POS
    suspend fun posInit() = safeApiCall { api.posInit() }
    suspend fun posProducts(search: String? = null, categoryId: Long? = null) =
        safeApiCall { api.posProducts(search, categoryId) }
    suspend fun posCustomers(search: String? = null) =
        safeApiCall { api.posCustomers(search) }
    suspend fun createCustomer(name: String, phone: String?, email: String?, address: String?) =
        safeApiCall { api.createCustomer(mapOf("name" to name, "phone" to phone, "email" to email, "address" to address)) }
    suspend fun storeTransaction(payload: StoreTransactionPayload) =
        safeApiCall { api.storeTransaction(payload) }

    // Transactions
    suspend fun transactions(search: String? = null, dateFilter: String? = null, page: Int = 1) =
        safeApiCall { api.transactions(search = search, dateFilter = dateFilter, page = page) }
    suspend fun transactionDetail(id: Long) = safeApiCall { api.transactionDetail(id) }
    suspend fun transactionEditMeta(id: Long) = safeApiCall { api.transactionEditMeta(id) }
    suspend fun updateTransaction(id: Long, items: List<Map<String, Any?>>) =
        safeApiCall { api.updateTransaction(id, mapOf("items" to items)) }
    suspend fun deleteTransaction(id: Long) = safeApiCall { api.deleteTransaction(id) }

    // Attendance
    suspend fun attendance(date: String? = null, branchId: Long? = null) =
        safeApiCall { api.attendance(date, branchId) }
    suspend fun clockIn(photo: String, lat: Double, lng: Double) =
        safeApiCall { api.clockIn(mapOf("photo" to photo, "latitude" to lat, "longitude" to lng)) }
    suspend fun clockOut(photo: String, lat: Double, lng: Double) =
        safeApiCall { api.clockOut(mapOf("photo" to photo, "latitude" to lat, "longitude" to lng)) }

    // Expenses
    suspend fun expenses() = safeApiCall { api.expenses() }
    suspend fun storeExpense(amount: Double, reason: String, notes: String?) =
        safeApiCall { api.storeExpense(mapOf("amount" to amount, "reason" to reason, "notes" to notes)) }
    suspend fun deleteExpense(id: Long) = safeApiCall { api.deleteExpense(id) }

    // Catalog
    suspend fun categories(search: String? = null, type: String? = null) =
        safeApiCall { api.categories(search, type) }
    suspend fun saveCategory(id: Long?, body: Map<String, Any?>) =
        safeApiCall { if (id == null) api.storeCategory(body) else api.updateCategory(id, body) }
    suspend fun deleteCategory(id: Long) = safeApiCall { api.deleteCategory(id) }

    suspend fun services(search: String? = null, categoryId: Long? = null) =
        safeApiCall { api.services(search, categoryId) }
    suspend fun saveService(id: Long?, body: Map<String, Any?>) =
        safeApiCall { if (id == null) api.storeService(body) else api.updateService(id, body) }
    suspend fun deleteService(id: Long) = safeApiCall { api.deleteService(id) }

    suspend fun products(search: String? = null, categoryId: Long? = null) =
        safeApiCall { api.products(search, categoryId) }
    suspend fun saveProduct(id: Long?, body: Map<String, Any?>) =
        safeApiCall { if (id == null) api.storeProduct(body) else api.updateProduct(id, body) }
    suspend fun adjustStock(id: Long, adjustment: Int, reason: String?) =
        safeApiCall { api.adjustStock(id, mapOf("adjustment" to adjustment, "reason" to reason)) }
    suspend fun deleteProduct(id: Long) = safeApiCall { api.deleteProduct(id) }

    // Management
    suspend fun branches(search: String? = null, page: Int = 1) =
        safeApiCall { api.branches(search, page) }
    suspend fun saveBranch(id: Long?, body: Map<String, Any?>) =
        safeApiCall { if (id == null) api.storeBranch(body) else api.updateBranch(id, body) }
    suspend fun deleteBranch(id: Long) = safeApiCall { api.deleteBranch(id) }

    suspend fun users(search: String? = null, role: String? = null, page: Int = 1) =
        safeApiCall { api.users(search, role, page = page) }
    suspend fun saveUser(id: Long?, body: Map<String, Any?>) =
        safeApiCall { if (id == null) api.storeUser(body) else api.updateUser(id, body) }
    suspend fun deleteUser(id: Long) = safeApiCall { api.deleteUser(id) }

    // Payroll & Ranking
    suspend fun payroll(period: String? = null, startDate: String? = null, endDate: String? = null, branchId: Long? = null) =
        safeApiCall { api.payroll(period, startDate, endDate, branchId) }
    suspend fun payrollDetail(userId: Long, startDate: String, endDate: String) =
        safeApiCall { api.payrollDetail(userId, startDate, endDate) }
    suspend fun generatePayroll(userId: Long, period: String) =
        safeApiCall { api.generatePayroll(mapOf("user_id" to userId, "period" to period)) }
    suspend fun ranking(branchId: Long? = null, search: String? = null, page: Int = 1) =
        safeApiCall { api.ranking(branchId, search, page) }

    // Reports
    suspend fun financeReport(startDate: String, endDate: String, branchId: Long? = null, barberId: Long? = null) =
        safeApiCall { api.financeReport(startDate, endDate, branchId, barberId) }
    suspend fun shiftReports(branchId: Long? = null, date: String? = null, status: String? = null, page: Int = 1) =
        safeApiCall { api.shiftReports(branchId, date, status, page) }
    suspend fun shiftReportDetail(id: Long) = safeApiCall { api.shiftReportDetail(id) }
    suspend fun correctShift(id: Long, closingBalance: Double, notes: String?) =
        safeApiCall { api.correctShift(id, mapOf("closing_balance" to closingBalance, "notes" to notes)) }
    suspend fun deleteShiftReport(id: Long) = safeApiCall { api.deleteShiftReport(id) }

    // Settings
    suspend fun settings() = safeApiCall { api.settings() }
    suspend fun updateBranding(body: Map<String, String?>) = safeApiCall { api.updateBranding(body) }
    suspend fun updateSettingBranch(id: Long, body: Map<String, Any?>) = safeApiCall { api.updateSettingBranch(id, body) }
    suspend fun updateLoyalty(rate: Double) = safeApiCall { api.updateLoyalty(mapOf("member_discount_rate" to rate)) }
    suspend fun savePromotion(id: Long?, body: Map<String, Any?>) =
        safeApiCall { if (id == null) api.storePromotion(body) else api.updatePromotion(id, body) }
    suspend fun deletePromotion(id: Long) = safeApiCall { api.deletePromotion(id) }

    // System
    suspend fun featureAccess() = safeApiCall { api.featureAccess() }
    suspend fun updateFeatureAccess(featureKey: String, role: String, enabled: Boolean) =
        safeApiCall { api.updateFeatureAccess(mapOf("feature_key" to featureKey, "role" to role, "is_enabled" to enabled)) }
    suspend fun resetFeatureAccess() = safeApiCall { api.resetFeatureAccess() }

    suspend fun dataCleanup() = safeApiCall { api.dataCleanup() }
    suspend fun previewCleanup(body: Map<String, Any?>) = safeApiCall { api.previewCleanup(body) }
    suspend fun executeCleanup(body: Map<String, Any?>) = safeApiCall { api.executeCleanup(body) }

    suspend fun backups() = safeApiCall { api.backups() }
    suspend fun createBackup(body: Map<String, Any?>) = safeApiCall { api.createBackup(body) }
    suspend fun restoreBackup(body: Map<String, Any?>) = safeApiCall { api.restoreBackup(body) }
    suspend fun deleteBackup(filename: String) = safeApiCall { api.deleteBackup(filename) }

    // Absolute download URLs (properly encoded)
    fun payrollPdfUrl(startDate: String, endDate: String, branchId: Long?): String {
        val builder = Uri.parse("${sessionStore.baseUrl}api/v1/payroll/export").buildUpon()
            .appendQueryParameter("start_date", startDate)
            .appendQueryParameter("end_date", endDate)
        branchId?.let { builder.appendQueryParameter("branch_id", it.toString()) }
        return builder.build().toString()
    }
    fun financePdfUrl(startDate: String, endDate: String, branchId: Long?): String {
        val builder = Uri.parse("${sessionStore.baseUrl}api/v1/reports/finance/export").buildUpon()
            .appendQueryParameter("start_date", startDate)
            .appendQueryParameter("end_date", endDate)
        branchId?.let { builder.appendQueryParameter("branch_id", it.toString()) }
        return builder.build().toString()
    }
    fun backupDownloadUrl(filename: String): String =
        Uri.parse("${sessionStore.baseUrl}api/v1/system/backup/download").buildUpon()
            .appendPath(filename)
            .build()
            .toString()
}
