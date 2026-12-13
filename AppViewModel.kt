package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BusinessSettings
import com.example.data.CustomerRecord
import com.example.data.CustomerSummary
import com.example.data.DailyClosingRecord
import com.example.data.DateUtils
import com.example.data.ExpenseRecord
import com.example.data.FinancialSummary
import com.example.data.InventoryItem
import com.example.data.MasterPrintersRepository
import com.example.data.OrderRecord
import com.example.data.OrderStatus
import com.example.data.PurchaseRecord
import com.example.data.PurchaseRequestItem
import com.example.data.PurchaseRequestStatus
import com.example.data.StockLevel
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class OfficeSnapshot(
    val orders: List<OrderRecord> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val purchases: List<PurchaseRecord> = emptyList(),
    val inventory: List<InventoryItem> = emptyList(),
    val purchaseRequests: List<PurchaseRequestItem> = emptyList(),
    val customers: List<CustomerRecord> = emptyList(),
    val dailyClosings: List<DailyClosingRecord> = emptyList(),
    val settings: BusinessSettings = BusinessSettings()
) {
    val lowStockItems: List<InventoryItem>
        get() = inventory.filter { it.stockLevel == StockLevel.LOW }

    val outOfStockItems: List<InventoryItem>
        get() = inventory.filter { it.stockLevel == StockLevel.OUT_OF_STOCK }

    val activePurchaseRequests: List<PurchaseRequestItem>
        get() = purchaseRequests.filter { it.statusEnum != PurchaseRequestStatus.PURCHASED }

    val totalAlertsCount: Int
        get() = lowStockItems.size + outOfStockItems.size

    fun summaryForDate(isoDate: String): FinancialSummary {
        val dayOrders = orders.filter { it.orderDate == isoDate }
        val dayExpenses = expenses.filter { it.expenseDate == isoDate }
        val dayPurchases = purchases.filter { it.purchaseDate == isoDate }
        return buildSummary(dayOrders, dayExpenses, dayPurchases)
    }

    fun summaryForLastDays(days: Int): FinancialSummary {
        val rangeOrders = orders.filter { DateUtils.isWithinLastDays(it.orderDate, days) }
        val rangeExpenses = expenses.filter { DateUtils.isWithinLastDays(it.expenseDate, days) }
        val rangePurchases = purchases.filter { DateUtils.isWithinLastDays(it.purchaseDate, days) }
        return buildSummary(rangeOrders, rangeExpenses, rangePurchases)
    }

    fun summaryForCurrentMonth(): FinancialSummary {
        val mOrders = orders.filter { DateUtils.isInCurrentMonth(it.orderDate) }
        val mExpenses = expenses.filter { DateUtils.isInCurrentMonth(it.expenseDate) }
        val mPurchases = purchases.filter { DateUtils.isInCurrentMonth(it.purchaseDate) }
        return buildSummary(mOrders, mExpenses, mPurchases)
    }

    fun summaryAllTime(): FinancialSummary =
        buildSummary(orders, expenses, purchases)

    private fun buildSummary(
        oList: List<OrderRecord>,
        eList: List<ExpenseRecord>,
        pList: List<PurchaseRecord>
    ): FinancialSummary {
        val uniqueCustomers = oList
            .map { "${it.customerName.trim().lowercase()}|${it.customerPhone.trim()}" }
            .toSet().size
        val sales = oList.sumOf { it.totalAmount }
        val received = oList.sumOf { it.amountReceived }
        val remaining = oList.sumOf { it.remainingBalance }
        val exp = eList.sumOf { it.amount }
        val pur = pList.sumOf { it.totalAmount }
        val completed = oList.count {
            it.orderStatusEnum == OrderStatus.COMPLETED || it.orderStatusEnum == OrderStatus.DELIVERED
        }
        val pending = oList.size - completed
        return FinancialSummary(
            totalCustomers = uniqueCustomers,
            totalOrders = oList.size,
            totalSales = sales,
            totalReceived = received,
            totalRemaining = remaining,
            totalExpenses = exp,
            totalPurchases = pur,
            netProfit = sales - exp - pur,
            completedOrders = completed,
            pendingOrders = pending
        )
    }

    val customerSummaries: List<CustomerSummary>
        get() = customers.map { cust ->
            val matchedOrders = orders.filter { ord ->
                (ord.customerId.isNotBlank() && ord.customerId == cust.id) ||
                    (ord.customerName.equals(cust.name, ignoreCase = true) &&
                        (cust.phone.isBlank() || ord.customerPhone.isBlank() || ord.customerPhone == cust.phone))
            }.sortedByDescending { it.orderDate }
            CustomerSummary(
                customer = cust,
                totalOrders = matchedOrders.size,
                totalSpent = matchedOrders.sumOf { it.totalAmount },
                pendingPayments = matchedOrders.sumOf { it.remainingBalance },
                orders = matchedOrders
            )
        }.sortedByDescending { it.totalSpent }
}

private fun <T> Flow<T>.unwrapFirestoreErrors(): Flow<T> = catch { error ->
    val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    throw firestoreError ?: error
}

class AppViewModel(
    private val repository: MasterPrintersRepository,
    val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val baseFlow = combine(
        repository.observeOrders(currentUserId).unwrapFirestoreErrors(),
        repository.observeExpenses(currentUserId).unwrapFirestoreErrors(),
        repository.observePurchases(currentUserId).unwrapFirestoreErrors(),
        repository.observeInventory(currentUserId).unwrapFirestoreErrors(),
        repository.observePurchaseRequests(currentUserId).unwrapFirestoreErrors()
    ) { orders, expenses, purchases, inventory, requests ->
        OfficeSnapshot(
            orders = orders.sortedByDescending { it.orderDate },
            expenses = expenses.sortedByDescending { it.expenseDate },
            purchases = purchases.sortedByDescending { it.purchaseDate },
            inventory = inventory.sortedBy { it.productName.lowercase() },
            purchaseRequests = requests
        )
    }

    private val metaFlow = combine(
        repository.observeCustomers(currentUserId).unwrapFirestoreErrors(),
        repository.observeDailyClosings(currentUserId).unwrapFirestoreErrors(),
        repository.observeSettings(currentUserId).unwrapFirestoreErrors()
    ) { customers, closings, settings ->
        Triple(
            customers.sortedBy { it.name.lowercase() },
            closings.sortedByDescending { it.closingDate },
            settings
        )
    }

    val uiState: StateFlow<UiState<OfficeSnapshot>> = combine(baseFlow, metaFlow) { base, meta ->
        base.copy(
            customers = meta.first,
            dailyClosings = meta.second,
            settings = meta.third
        )
    }
        .map<OfficeSnapshot, UiState<OfficeSnapshot>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Unable to sync business data."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private fun runMutation(successMsg: String, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block()
                    .onSuccess { _events.tryEmit(successMsg) }
                    .onFailure { _events.tryEmit(it.message ?: "Operation failed. Please try again.") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    fun saveOrder(order: OrderRecord) = runMutation(
        if (order.id.isBlank()) "Order saved successfully" else "Order updated"
    ) { repository.saveOrder(order) }

    fun deleteOrder(id: String) = runMutation("Order deleted") {
        repository.deleteOrder(id)
    }

    fun saveExpense(expense: ExpenseRecord) = runMutation(
        if (expense.id.isBlank()) "Expense recorded" else "Expense updated"
    ) { repository.saveExpense(expense) }

    fun deleteExpense(id: String) = runMutation("Expense deleted") {
        repository.deleteExpense(id)
    }

    fun savePurchase(
        purchase: PurchaseRecord,
        syncToInventory: Boolean,
        currentInventory: List<InventoryItem>
    ) = runMutation(
        if (purchase.id.isBlank() && syncToInventory) "Purchase saved & stock updated"
        else if (purchase.id.isBlank()) "Purchase saved"
        else "Purchase updated"
    ) { repository.savePurchase(purchase, syncToInventory, currentInventory) }

    fun deletePurchase(id: String) = runMutation("Purchase deleted") {
        repository.deletePurchase(id)
    }

    fun saveInventoryItem(item: InventoryItem) = runMutation(
        if (item.id.isBlank()) "Inventory item added" else "Stock item updated"
    ) { repository.saveInventoryItem(item) }

    fun adjustStock(itemId: String, newStock: Double) = runMutation("Stock quantity updated") {
        repository.adjustStock(itemId, newStock)
    }

    fun deleteInventoryItem(id: String) = runMutation("Inventory item removed") {
        repository.deleteInventoryItem(id)
    }

    fun savePurchaseRequest(req: PurchaseRequestItem) = runMutation(
        if (req.id.isBlank()) "Added to Things to Purchase" else "Purchase item updated"
    ) { repository.savePurchaseRequest(req) }

    fun markRequestPurchased(
        req: PurchaseRequestItem,
        currentInventory: List<InventoryItem>,
        actualUnitPrice: Double
    ) = runMutation("Marked purchased & inventory restocked") {
        repository.markRequestPurchasedAndRestock(req, currentInventory, actualUnitPrice)
    }

    fun deletePurchaseRequest(id: String) = runMutation("Item removed from list") {
        repository.deletePurchaseRequest(id)
    }

    fun saveCustomer(customer: CustomerRecord) = runMutation(
        if (customer.id.isBlank()) "Customer added" else "Customer updated"
    ) { repository.saveCustomer(customer) }

    fun deleteCustomer(id: String) = runMutation("Customer removed") {
        repository.deleteCustomer(id)
    }

    fun saveDailyClosing(closing: DailyClosingRecord) = runMutation(
        "Daily closing report saved for ${DateUtils.displayDate(closing.closingDate)}"
    ) { repository.saveDailyClosing(closing) }

    fun deleteDailyClosing(id: String) = runMutation("Closing report deleted") {
        repository.deleteDailyClosing(id)
    }

    fun saveSettings(settings: BusinessSettings) = runMutation("Business settings saved") {
        repository.saveSettings(settings)
    }

    fun buildBackupJson(snapshot: OfficeSnapshot): String =
        repository.buildBackupJson(
            orders = snapshot.orders,
            expenses = snapshot.expenses,
            purchases = snapshot.purchases,
            inventory = snapshot.inventory,
            requests = snapshot.purchaseRequests,
            customers = snapshot.customers,
            closings = snapshot.dailyClosings,
            settings = snapshot.settings
        )

    fun restoreBackupJson(json: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.restoreBackupJson(json)
                    .onSuccess { count -> _events.tryEmit("Restored $count records from backup") }
                    .onFailure { _events.tryEmit("Restore failed: ${it.message}") }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
