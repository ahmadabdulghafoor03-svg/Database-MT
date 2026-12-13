package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    BANK("Bank"),
    ONLINE("Online");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class OrderStatus(val label: String) {
    PENDING("Pending"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    DELIVERED("Delivered");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ExpenseCategory(val label: String) {
    OFFICE("Office Expenses"),
    TEA_FOOD("Tea & Food"),
    ELECTRICITY("Electricity Bills"),
    TRANSPORT("Transportation"),
    STAFF("Staff Expenses"),
    OTHER("Other Expenses");

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OFFICE
    }
}

enum class InventoryCategory(val label: String) {
    PAPER("Paper"),
    FLEX("Flex"),
    VINYL("Vinyl"),
    STICKERS("Stickers"),
    INK("Ink"),
    TONER("Toner"),
    PRINTING_MATERIALS("Printing Materials"),
    BINDING_MATERIALS("Binding Materials"),
    OFFICE_SUPPLIES("Office Supplies");

    companion object {
        fun fromRaw(raw: String?): InventoryCategory =
            entries.firstOrNull { it.name == raw } ?: OFFICE_SUPPLIES
    }
}

enum class PurchasePaymentStatus(val label: String) {
    PAID("Paid"),
    PENDING("Pending"),
    PARTIAL("Partial");

    companion object {
        fun fromRaw(raw: String?): PurchasePaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PAID
    }
}

enum class PurchasePriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent");

    companion object {
        fun fromRaw(raw: String?): PurchasePriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class PurchaseRequestStatus(val label: String) {
    NEEDED("Needed"),
    ORDERED("Ordered"),
    PURCHASED("Purchased");

    companion object {
        fun fromRaw(raw: String?): PurchaseRequestStatus =
            entries.firstOrNull { it.name == raw } ?: NEEDED
    }
}

enum class StockLevel(val label: String) {
    AVAILABLE("Available"),
    LOW("Low Stock"),
    OUT_OF_STOCK("Out of Stock")
}

enum class NavSection(val title: String, val shortTitle: String) {
    DASHBOARD("Dashboard", "Dashboard"),
    DAILY_RECORDS("Daily Customer Records", "Daily Entry"),
    SALES_ORDERS("Sales & Orders", "Orders"),
    OFFICE_EXPENSES("Office Expenses", "Expenses"),
    PURCHASING("Purchasing Records", "Purchases"),
    INVENTORY("Inventory / Stock", "Inventory"),
    THINGS_TO_PURCHASE("Things to Purchase", "To Purchase"),
    CUSTOMERS("Customer Database", "Customers"),
    PROFIT_LOSS("Profit & Loss", "P&L Reports"),
    DAILY_CLOSING("Daily Closing Report", "Daily Closing"),
    SETTINGS("Settings", "Settings")
}

@Keep
@IgnoreExtraProperties
data class OrderRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val orderDate: String = "",
    val workDetails: String = "",
    val quantity: Double = 1.0,
    val unit: String = "pcs",
    val totalAmount: Double = 0.0,
    val amountReceived: Double = 0.0,
    val remainingBalance: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val orderStatus: String = OrderStatus.PENDING.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val paymentMethodEnum: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val orderStatusEnum: OrderStatus get() = OrderStatus.fromRaw(orderStatus)
}

@Keep
@IgnoreExtraProperties
data class ExpenseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = ExpenseCategory.OFFICE.name,
    val amount: Double = 0.0,
    val expenseDate: String = "",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ExpenseCategory get() = ExpenseCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class PurchaseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productName: String = "",
    val category: String = InventoryCategory.OFFICE_SUPPLIES.name,
    val quantity: Double = 1.0,
    val unitPrice: Double = 0.0,
    val totalAmount: Double = 0.0,
    val supplierName: String = "",
    val purchaseDate: String = "",
    val paymentStatus: String = PurchasePaymentStatus.PAID.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: InventoryCategory get() = InventoryCategory.fromRaw(category)
    val paymentStatusEnum: PurchasePaymentStatus get() = PurchasePaymentStatus.fromRaw(paymentStatus)
}

@Keep
@IgnoreExtraProperties
data class InventoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productName: String = "",
    val category: String = InventoryCategory.OFFICE_SUPPLIES.name,
    val availableStock: Double = 0.0,
    val minStockLevel: Double = 5.0,
    val unit: String = "pcs",
    val purchasePrice: Double = 0.0,
    val supplierName: String = "",
    val lastPurchaseDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: InventoryCategory get() = InventoryCategory.fromRaw(category)
    val stockLevel: StockLevel
        get() = when {
            availableStock <= 0.0 -> StockLevel.OUT_OF_STOCK
            availableStock <= minStockLevel -> StockLevel.LOW
            else -> StockLevel.AVAILABLE
        }
}

@Keep
@IgnoreExtraProperties
data class PurchaseRequestItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemName: String = "",
    val category: String = InventoryCategory.OFFICE_SUPPLIES.name,
    val requiredQuantity: Double = 1.0,
    val unit: String = "pcs",
    val estimatedPrice: Double = 0.0,
    val priority: String = PurchasePriority.MEDIUM.name,
    val purchaseStatus: String = PurchaseRequestStatus.NEEDED.name,
    val supplierName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: InventoryCategory get() = InventoryCategory.fromRaw(category)
    val priorityEnum: PurchasePriority get() = PurchasePriority.fromRaw(priority)
    val statusEnum: PurchaseRequestStatus get() = PurchaseRequestStatus.fromRaw(purchaseStatus)
}

@Keep
@IgnoreExtraProperties
data class CustomerRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyClosingRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val closingDate: String = "",
    val totalCustomers: Long = 0L,
    val totalOrders: Long = 0L,
    val totalSales: Double = 0.0,
    val totalReceived: Double = 0.0,
    val totalRemaining: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val totalPurchases: Double = 0.0,
    val netProfit: Double = 0.0,
    val lowStockCount: Long = 0L,
    val outOfStockCount: Long = 0L,
    val pendingPurchaseCount: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusinessSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "MASTER ADVERTISERS & PRINTERS",
    val ownerName: String = "",
    val phone: String = "",
    val address: String = "",
    val currencySymbol: String = "PKR",
    val taxRatePercent: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CustomerSummary(
    val customer: CustomerRecord,
    val totalOrders: Int,
    val totalSpent: Double,
    val pendingPayments: Double,
    val orders: List<OrderRecord>
)

data class FinancialSummary(
    val totalCustomers: Int = 0,
    val totalOrders: Int = 0,
    val totalSales: Double = 0.0,
    val totalReceived: Double = 0.0,
    val totalRemaining: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val totalPurchases: Double = 0.0,
    val netProfit: Double = 0.0,
    val completedOrders: Int = 0,
    val pendingOrders: Int = 0
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
