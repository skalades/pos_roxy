package id.biz.skalades.roxy.data.model

import com.google.gson.annotations.SerializedName

data class ShiftDto(
    val id: Long = 0,
    @SerializedName("branch_id") val branchId: Long? = null,
    @SerializedName("user_id") val userId: Long? = null,
    @SerializedName("opening_balance") val openingBalance: Double = 0.0,
    @SerializedName("closing_balance") val closingBalance: Double? = null,
    @SerializedName("expected_balance") val expectedBalance: Double? = null,
    val difference: Double? = null,
    @SerializedName("opened_at") val openedAt: String? = null,
    @SerializedName("closed_at") val closedAt: String? = null,
    val status: String = "open",
    val notes: String? = null,
    val user: SimpleRef? = null,
    val branch: SimpleRef? = null
)

data class BreakdownItemDto(
    @SerializedName("item_name") val itemName: String? = null,
    val qty: Int = 0,
    val total: Double = 0.0
)

data class BarberCommissionSumDto(
    val name: String? = null,
    val total: Double = 0.0
)

data class DiscountBreakdownDto(
    @SerializedName("trx_number") val trxNumber: String? = null,
    val items: String? = null,
    @SerializedName("discount_amount") val discountAmount: Double = 0.0
)

data class ShiftReportDataDto(
    val id: Long? = null,
    @SerializedName("opening_balance") val openingBalance: Double = 0.0,
    @SerializedName("cash_sales") val cashSales: Double = 0.0,
    @SerializedName("cash_expenses") val cashExpenses: Double = 0.0,
    @SerializedName("expected_balance") val expectedBalance: Double = 0.0,
    @SerializedName("closing_balance") val closingBalance: Double = 0.0,
    val difference: Double = 0.0,
    val notes: String? = null,
    @SerializedName("opened_at") val openedAt: String? = null,
    @SerializedName("closed_at") val closedAt: String? = null,
    @SerializedName("cashier_name") val cashierName: String? = null,
    @SerializedName("branch_name") val branchName: String? = null,
    @SerializedName("payment_summary") val paymentSummary: Map<String, Double>? = emptyMap(),
    @SerializedName("barber_commissions") val barberCommissions: List<BarberCommissionSumDto>? = emptyList(),
    @SerializedName("services_total") val servicesTotal: Double = 0.0,
    @SerializedName("products_total") val productsTotal: Double = 0.0,
    @SerializedName("services_breakdown") val servicesBreakdown: List<BreakdownItemDto>? = emptyList(),
    @SerializedName("products_breakdown") val productsBreakdown: List<BreakdownItemDto>? = emptyList(),
    @SerializedName("total_discount") val totalDiscount: Double = 0.0,
    @SerializedName("discount_breakdown") val discountBreakdown: List<DiscountBreakdownDto>? = emptyList()
)

data class ShiftIndexResponseDto(
    @SerializedName("current_shift") val currentShift: ShiftDto? = null,
    @SerializedName("last_closed_shift") val lastClosedShift: ShiftDto? = null,
    @SerializedName("last_closed_data") val lastClosedData: ShiftReportDataDto? = null,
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

data class CategoryDto(
    val id: Long = 0,
    val name: String = "",
    val type: String = "service",
    val description: String? = null,
    @SerializedName("is_active") val isActive: Boolean = true
)

data class ServiceDto(
    val id: Long = 0,
    @SerializedName("branch_id") val branchId: Long? = null,
    @SerializedName("category_id") val categoryId: Long? = null,
    val name: String = "",
    val description: String? = null,
    val price: Double = 0.0,
    @SerializedName("duration_minutes") val durationMinutes: Int = 30,
    @SerializedName("commission_rate") val commissionRate: Double? = 0.0,
    @SerializedName("is_active") val isActive: Boolean = true,
    @SerializedName("requires_barber") val requiresBarber: Boolean = true,
    @SerializedName("requires_nail_technician") val requiresNailTechnician: Boolean = false,
    val category: CategoryDto? = null,
    val branch: SimpleRef? = null
)

data class ProductDto(
    val id: Long = 0,
    @SerializedName("branch_id") val branchId: Long? = null,
    @SerializedName("category_id") val categoryId: Long? = null,
    val name: String = "",
    val description: String? = null,
    val price: Double = 0.0,
    @SerializedName("cost_price") val costPrice: Double = 0.0,
    @SerializedName("stock_quantity") val stockQuantity: Int = 0,
    @SerializedName("min_stock_level") val minStockLevel: Int = 5,
    val barcode: String? = null,
    @SerializedName("is_active") val isActive: Boolean = true,
    val category: CategoryDto? = null,
    val branch: SimpleRef? = null
)

data class CustomerDto(
    val id: Long = 0,
    @SerializedName("branch_id") val branchId: Long? = null,
    val name: String = "",
    val phone: String? = null,
    val email: String? = null,
    val address: String? = null,
    @SerializedName("is_active") val isActive: Boolean = true,
    @SerializedName("transactions_count") val transactionsCount: Int = 0,
    @SerializedName("transactions_sum_total_amount") val transactionsSumTotalAmount: Double = 0.0,
    val branch: SimpleRef? = null,
    val creator: SimpleRef? = null
)

data class PromotionDto(
    val id: Long = 0,
    val name: String = "",
    @SerializedName("discount_type") val discountType: String = "percentage",
    @SerializedName("discount_value") val discountValue: Double = 0.0,
    @SerializedName("start_date") val startDate: String? = null,
    @SerializedName("end_date") val endDate: String? = null,
    @SerializedName("branch_id") val branchId: Long? = null,
    @SerializedName("is_active") val isActive: Boolean = true,
    val branch: SimpleRef? = null
)

data class PosInitResponseDto(
    val services: List<ServiceDto> = emptyList(),
    val categories: List<CategoryDto> = emptyList(),
    val barbers: List<UserDto> = emptyList(),
    @SerializedName("nail_technicians") val nailTechnicians: List<UserDto> = emptyList(),
    @SerializedName("current_shift") val currentShift: ShiftDto? = null,
    @SerializedName("tax_rate") val taxRate: Double = 10.0,
    @SerializedName("enable_tax") val enableTax: Boolean = true,
    @SerializedName("member_discount_rate") val memberDiscountRate: Double = 0.0,
    @SerializedName("active_promotions") val activePromotions: List<PromotionDto> = emptyList(),
    val branch: BranchDto? = null
)

data class TransactionItemDto(
    val id: Long = 0,
    @SerializedName("item_type") val itemType: String? = null,
    @SerializedName("item_id") val itemId: Long? = null,
    @SerializedName("item_name") val itemName: String? = null,
    @SerializedName("barber_id") val barberId: Long? = null,
    @SerializedName("nail_technician_id") val nailTechnicianId: Long? = null,
    val quantity: Int = 1,
    @SerializedName("unit_price") val unitPrice: Double = 0.0,
    @SerializedName("total_price") val totalPrice: Double = 0.0,
    @SerializedName("commission_rate") val commissionRate: Double = 0.0,
    @SerializedName("commission_amount") val commissionAmount: Double = 0.0,
    @SerializedName("nail_commission_amount") val nailCommissionAmount: Double = 0.0,
    val barber: SimpleRef? = null,
    @SerializedName("nail_technician") val nailTechnician: SimpleRef? = null,
    val transaction: TransactionDto? = null
)

data class TransactionDto(
    val id: Long = 0,
    @SerializedName("transaction_number") val transactionNumber: String? = null,
    @SerializedName("branch_id") val branchId: Long? = null,
    @SerializedName("cashier_id") val cashierId: Long? = null,
    @SerializedName("customer_id") val customerId: Long? = null,
    val subtotal: Double? = 0.0,
    @SerializedName("tax_amount") val taxAmount: Double? = 0.0,
    @SerializedName("discount_amount") val discountAmount: Double? = 0.0,
    @SerializedName("total_amount") val totalAmount: Double? = 0.0,
    @SerializedName("total_commission") val totalCommission: Double? = 0.0,
    @SerializedName("payment_method") val paymentMethod: String? = "cash",
    @SerializedName("amount_paid") val amountPaid: Double? = 0.0,
    @SerializedName("change_amount") val changeAmount: Double? = 0.0,
    val status: String? = "completed",
    val notes: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    val customer: SimpleRef? = null,
    val cashier: SimpleRef? = null,
    val branch: SimpleRef? = null,
    val items: List<TransactionItemDto>? = emptyList()
)

data class TransactionEditMetaDto(
    val transaction: TransactionDto,
    val barbers: List<SimpleRef> = emptyList(),
    @SerializedName("nail_technicians") val nailTechnicians: List<SimpleRef> = emptyList()
)

data class CartItem(
    val uid: String,
    val id: Long,
    val name: String,
    val type: String, // service | product
    val price: Double,
    val quantity: Int = 1,
    val barberId: Long? = null,
    val barberName: String? = null,
    val nailTechnicianId: Long? = null,
    val nailTechnicianName: String? = null,
    val requiresBarber: Boolean = false,
    val requiresNailTechnician: Boolean = false,
    val maxStock: Int? = null
)

data class StoreTransactionItemPayload(
    val id: Long,
    val name: String,
    val type: String,
    val quantity: Int,
    val price: Double,
    @SerializedName("barber_id") val barberId: Long? = null,
    @SerializedName("nail_technician_id") val nailTechnicianId: Long? = null
)

data class StoreTransactionPayload(
    val items: List<StoreTransactionItemPayload>,
    @SerializedName("customer_id") val customerId: Long? = null,
    @SerializedName("payment_method") val paymentMethod: String,
    val subtotal: Double,
    @SerializedName("tax_amount") val taxAmount: Double,
    @SerializedName("discount_amount") val discountAmount: Double,
    @SerializedName("manual_discount_type") val manualDiscountType: String? = null,
    @SerializedName("manual_discount_value") val manualDiscountValue: Double? = null,
    @SerializedName("total_amount") val totalAmount: Double,
    @SerializedName("amount_paid") val amountPaid: Double,
    @SerializedName("change_amount") val changeAmount: Double,
    val notes: String? = null
)
