package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class MasterPrintersRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access business records.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeCollection(
        uid: String,
        collectionName: String
    ): Flow<List<T>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$uid/$collectionName"
        emitAll(
            userDoc(uid).collection(collectionName)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        T::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val logErr = firestoreError ?: (error as? Exception)
                    if (logErr != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(logErr, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOrders(uid: String): Flow<List<OrderRecord>> =
        observeCollection(uid, "orders")

    fun observeExpenses(uid: String): Flow<List<ExpenseRecord>> =
        observeCollection(uid, "expenses")

    fun observePurchases(uid: String): Flow<List<PurchaseRecord>> =
        observeCollection(uid, "purchases")

    fun observeInventory(uid: String): Flow<List<InventoryItem>> =
        observeCollection(uid, "inventory")

    fun observePurchaseRequests(uid: String): Flow<List<PurchaseRequestItem>> =
        observeCollection(uid, "purchase_requests")

    fun observeCustomers(uid: String): Flow<List<CustomerRecord>> =
        observeCollection(uid, "customers")

    fun observeDailyClosings(uid: String): Flow<List<DailyClosingRecord>> =
        observeCollection(uid, "daily_closings")

    fun observeSettings(uid: String): Flow<BusinessSettings> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank." }
        val docRef = userDoc(uid).collection("settings").document("profile")
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    snap.toObject(
                        BusinessSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: BusinessSettings(userId = uid)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val logErr = firestoreError ?: (error as? Exception)
                    if (logErr != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(logErr, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    // --- ORDERS ---
    suspend fun saveOrder(order: OrderRecord, autoCreateCustomer: Boolean = true): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders"
        return try {
            val uid = requireUserId()
            val name = order.customerName.trim().take(120)
            val details = order.workDetails.trim().take(500)
            val date = order.orderDate.takeIf { DateUtils.isValidIsoDate(it) } ?: DateUtils.todayIso()
            require(name.isNotEmpty()) { "Customer name is required." }
            require(details.isNotEmpty()) { "Work / printing details are required." }
            require(order.quantity > 0.0) { "Quantity must be greater than zero." }
            require(order.totalAmount >= 0.0) { "Total amount cannot be negative." }

            val received = order.amountReceived.coerceIn(0.0, order.totalAmount)
            val remaining = (order.totalAmount - received).coerceAtLeast(0.0)

            val isNew = order.id.isBlank()
            val docRef = if (isNew) {
                userDoc(uid).collection("orders").document()
            } else {
                userDoc(uid).collection("orders").document(order.id)
            }
            path = docRef.path

            val baseFields = mutableMapOf<String, Any>(
                "customerId" to order.customerId.trim().take(128),
                "customerName" to name,
                "customerPhone" to order.customerPhone.trim().take(40),
                "orderDate" to date,
                "workDetails" to details,
                "quantity" to order.quantity,
                "unit" to order.unit.trim().take(40),
                "totalAmount" to order.totalAmount,
                "amountReceived" to received,
                "remainingBalance" to remaining,
                "paymentMethod" to order.paymentMethodEnum.name,
                "orderStatus" to order.orderStatusEnum.name,
                "notes" to order.notes.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (isNew) {
                baseFields["userId"] = uid
                baseFields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(baseFields).await()

                if (autoCreateCustomer && order.customerId.isBlank()) {
                    val custRef = userDoc(uid).collection("customers").document()
                    val existing = userDoc(uid).collection("customers")
                        .get().await()
                        .toObjects(CustomerRecord::class.java)
                        .any {
                            it.name.equals(name, ignoreCase = true) &&
                                (order.customerPhone.isBlank() || it.phone == order.customerPhone.trim())
                        }
                    if (!existing) {
                        custRef.set(
                            mapOf(
                                "userId" to uid,
                                "name" to name,
                                "phone" to order.customerPhone.trim().take(40),
                                "email" to "",
                                "address" to "",
                                "notes" to "",
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            } else {
                docRef.update(baseFields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (order.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOrder(orderId: String): Result<Unit> =
        deleteDocument("orders", orderId)

    // --- EXPENSES ---
    suspend fun saveExpense(expense: ExpenseRecord): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses"
        return try {
            val uid = requireUserId()
            val desc = expense.description.trim().take(500)
            val date = expense.expenseDate.takeIf { DateUtils.isValidIsoDate(it) } ?: DateUtils.todayIso()
            require(desc.isNotEmpty()) { "Description is required." }
            require(expense.amount > 0.0) { "Expense amount must be greater than zero." }

            val isNew = expense.id.isBlank()
            val docRef = if (isNew) {
                userDoc(uid).collection("expenses").document()
            } else {
                userDoc(uid).collection("expenses").document(expense.id)
            }
            path = docRef.path

            val fields = mutableMapOf<String, Any>(
                "category" to expense.categoryEnum.name,
                "amount" to expense.amount,
                "expenseDate" to date,
                "description" to desc,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                fields["userId"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (expense.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> =
        deleteDocument("expenses", expenseId)

    // --- PURCHASES ---
    suspend fun savePurchase(
        purchase: PurchaseRecord,
        syncToInventory: Boolean = true,
        existingInventory: List<InventoryItem> = emptyList()
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/purchases"
        return try {
            val uid = requireUserId()
            val prodName = purchase.productName.trim().take(150)
            val date = purchase.purchaseDate.takeIf { DateUtils.isValidIsoDate(it) } ?: DateUtils.todayIso()
            require(prodName.isNotEmpty()) { "Product / material name is required." }
            require(purchase.quantity > 0.0) { "Purchase quantity must be greater than zero." }
            require(purchase.unitPrice >= 0.0) { "Unit price cannot be negative." }

            val total = (purchase.quantity * purchase.unitPrice).coerceAtLeast(0.0)
            val isNew = purchase.id.isBlank()
            val docRef = if (isNew) {
                userDoc(uid).collection("purchases").document()
            } else {
                userDoc(uid).collection("purchases").document(purchase.id)
            }
            path = docRef.path

            val fields = mutableMapOf<String, Any>(
                "productName" to prodName,
                "category" to purchase.categoryEnum.name,
                "quantity" to purchase.quantity,
                "unitPrice" to purchase.unitPrice,
                "totalAmount" to total,
                "supplierName" to purchase.supplierName.trim().take(150),
                "purchaseDate" to date,
                "paymentStatus" to purchase.paymentStatusEnum.name,
                "notes" to purchase.notes.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (isNew && syncToInventory) {
                val batch = db.batch()
                fields["userId"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                batch.set(docRef, fields)

                val matched = existingInventory.firstOrNull {
                    it.productName.equals(prodName, ignoreCase = true)
                }
                if (matched != null) {
                    val invRef = userDoc(uid).collection("inventory").document(matched.id)
                    batch.update(
                        invRef,
                        mapOf(
                            "availableStock" to (matched.availableStock + purchase.quantity),
                            "purchasePrice" to purchase.unitPrice,
                            "supplierName" to purchase.supplierName.trim().ifBlank { matched.supplierName }.take(150),
                            "lastPurchaseDate" to date,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val invRef = userDoc(uid).collection("inventory").document()
                    batch.set(
                        invRef,
                        mapOf(
                            "userId" to uid,
                            "productName" to prodName,
                            "category" to purchase.categoryEnum.name,
                            "availableStock" to purchase.quantity,
                            "minStockLevel" to 5.0,
                            "unit" to "pcs",
                            "purchasePrice" to purchase.unitPrice,
                            "supplierName" to purchase.supplierName.trim().take(150),
                            "lastPurchaseDate" to date,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            } else if (isNew) {
                fields["userId"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (purchase.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePurchase(purchaseId: String): Result<Unit> =
        deleteDocument("purchases", purchaseId)

    // --- INVENTORY ---
    suspend fun saveInventoryItem(item: InventoryItem): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory"
        return try {
            val uid = requireUserId()
            val prodName = item.productName.trim().take(150)
            require(prodName.isNotEmpty()) { "Product name is required." }
            require(item.availableStock >= 0.0) { "Stock cannot be negative." }
            require(item.minStockLevel >= 0.0) { "Minimum stock level cannot be negative." }
            require(item.purchasePrice >= 0.0) { "Purchase price cannot be negative." }

            val lastDate = item.lastPurchaseDate.trim().takeIf {
                it.isEmpty() || DateUtils.isValidIsoDate(it)
            } ?: ""

            val isNew = item.id.isBlank()
            val docRef = if (isNew) {
                userDoc(uid).collection("inventory").document()
            } else {
                userDoc(uid).collection("inventory").document(item.id)
            }
            path = docRef.path

            val fields = mutableMapOf<String, Any>(
                "productName" to prodName,
                "category" to item.categoryEnum.name,
                "availableStock" to item.availableStock,
                "minStockLevel" to item.minStockLevel,
                "unit" to item.unit.trim().take(40),
                "purchasePrice" to item.purchasePrice,
                "supplierName" to item.supplierName.trim().take(150),
                "lastPurchaseDate" to lastDate,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                fields["userId"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (item.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustStock(itemId: String, newStock: Double): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/inventory/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Item ID is required." }
            val safeStock = newStock.coerceAtLeast(0.0)
            val docRef = userDoc(uid).collection("inventory").document(itemId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "availableStock" to safeStock,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteInventoryItem(itemId: String): Result<Unit> =
        deleteDocument("inventory", itemId)

    // --- THINGS TO PURCHASE ---
    suspend fun savePurchaseRequest(req: PurchaseRequestItem): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/purchase_requests"
        return try {
            val uid = requireUserId()
            val name = req.itemName.trim().take(150)
            require(name.isNotEmpty()) { "Item name is required." }
            require(req.requiredQuantity > 0.0) { "Required quantity must be greater than zero." }
            require(req.estimatedPrice >= 0.0) { "Estimated price cannot be negative." }

            val isNew = req.id.isBlank()
            val docRef = if (isNew) {
                userDoc(uid).collection("purchase_requests").document()
            } else {
                userDoc(uid).collection("purchase_requests").document(req.id)
            }
            path = docRef.path

            val fields = mutableMapOf<String, Any>(
                "itemName" to name,
                "category" to req.categoryEnum.name,
                "requiredQuantity" to req.requiredQuantity,
                "unit" to req.unit.trim().take(40),
                "estimatedPrice" to req.estimatedPrice,
                "priority" to req.priorityEnum.name,
                "purchaseStatus" to req.statusEnum.name,
                "supplierName" to req.supplierName.trim().take(150),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                fields["userId"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (req.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically marks a Things-to-Purchase item as PURCHASED, records it in Purchasing History,
     * and adds the purchased quantity to Inventory (creating a new stock item if none matches).
     */
    suspend fun markRequestPurchasedAndRestock(
        req: PurchaseRequestItem,
        existingInventory: List<InventoryItem>,
        actualUnitPrice: Double = req.estimatedPrice
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/purchase_requests/${req.id}"
        return try {
            val uid = requireUserId()
            require(req.id.isNotBlank()) { "Request ID is required." }
            val today = DateUtils.todayIso()
            val unitPrice = actualUnitPrice.coerceAtLeast(0.0)
            val totalAmount = unitPrice * req.requiredQuantity

            val batch = db.batch()
            val reqRef = userDoc(uid).collection("purchase_requests").document(req.id)
            path = reqRef.path
            batch.update(
                reqRef,
                mapOf(
                    "purchaseStatus" to PurchaseRequestStatus.PURCHASED.name,
                    "estimatedPrice" to unitPrice,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val purchaseRef = userDoc(uid).collection("purchases").document()
            batch.set(
                purchaseRef,
                mapOf(
                    "userId" to uid,
                    "productName" to req.itemName.trim().take(150),
                    "category" to req.categoryEnum.name,
                    "quantity" to req.requiredQuantity,
                    "unitPrice" to unitPrice,
                    "totalAmount" to totalAmount,
                    "supplierName" to req.supplierName.trim().take(150),
                    "purchaseDate" to today,
                    "paymentStatus" to PurchasePaymentStatus.PAID.name,
                    "notes" to "Purchased from Things to Purchase list",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val matched = existingInventory.firstOrNull {
                it.productName.equals(req.itemName.trim(), ignoreCase = true)
            }
            if (matched != null) {
                val invRef = userDoc(uid).collection("inventory").document(matched.id)
                batch.update(
                    invRef,
                    mapOf(
                        "availableStock" to (matched.availableStock + req.requiredQuantity),
                        "purchasePrice" to unitPrice,
                        "supplierName" to req.supplierName.trim().ifBlank { matched.supplierName }.take(150),
                        "lastPurchaseDate" to today,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val invRef = userDoc(uid).collection("inventory").document()
                batch.set(
                    invRef,
                    mapOf(
                        "userId" to uid,
                        "productName" to req.itemName.trim().take(150),
                        "category" to req.categoryEnum.name,
                        "availableStock" to req.requiredQuantity,
                        "minStockLevel" to 5.0,
                        "unit" to req.unit.trim().ifBlank { "pcs" }.take(40),
                        "purchasePrice" to unitPrice,
                        "supplierName" to req.supplierName.trim().take(150),
                        "lastPurchaseDate" to today,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePurchaseRequest(requestId: String): Result<Unit> =
        deleteDocument("purchase_requests", requestId)

    // --- CUSTOMERS ---
    suspend fun saveCustomer(customer: CustomerRecord): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/customers"
        return try {
            val uid = requireUserId()
            val name = customer.name.trim().take(120)
            require(name.isNotEmpty()) { "Customer name is required." }

            val isNew = customer.id.isBlank()
            val docRef = if (isNew) {
                userDoc(uid).collection("customers").document()
            } else {
                userDoc(uid).collection("customers").document(customer.id)
            }
            path = docRef.path

            val fields = mutableMapOf<String, Any>(
                "name" to name,
                "phone" to customer.phone.trim().take(40),
                "email" to customer.email.trim().take(120),
                "address" to customer.address.trim().take(300),
                "notes" to customer.notes.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                fields["userId"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            } else {
                docRef.update(fields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (customer.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(customerId: String): Result<Unit> =
        deleteDocument("customers", customerId)

    // --- DAILY CLOSINGS ---
    suspend fun saveDailyClosing(closing: DailyClosingRecord): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/daily_closings"
        return try {
            val uid = requireUserId()
            val date = closing.closingDate.takeIf { DateUtils.isValidIsoDate(it) } ?: DateUtils.todayIso()
            val docId = "closing_$date"
            val docRef = userDoc(uid).collection("daily_closings").document(docId)
            path = docRef.path
            val existing = docRef.get().await().exists()

            val fields = mutableMapOf<String, Any>(
                "closingDate" to date,
                "totalCustomers" to closing.totalCustomers.coerceAtLeast(0L),
                "totalOrders" to closing.totalOrders.coerceAtLeast(0L),
                "totalSales" to closing.totalSales.coerceAtLeast(0.0),
                "totalReceived" to closing.totalReceived.coerceAtLeast(0.0),
                "totalRemaining" to closing.totalRemaining.coerceAtLeast(0.0),
                "totalExpenses" to closing.totalExpenses.coerceAtLeast(0.0),
                "totalPurchases" to closing.totalPurchases.coerceAtLeast(0.0),
                "netProfit" to closing.netProfit,
                "lowStockCount" to closing.lowStockCount.coerceAtLeast(0L),
                "outOfStockCount" to closing.outOfStockCount.coerceAtLeast(0L),
                "pendingPurchaseCount" to closing.pendingPurchaseCount.coerceAtLeast(0L),
                "notes" to closing.notes.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing) {
                docRef.update(fields).await()
            } else {
                fields["userId"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDailyClosing(closingId: String): Result<Unit> =
        deleteDocument("daily_closings", closingId)

    // --- SETTINGS ---
    suspend fun saveSettings(settings: BusinessSettings): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/profile"
        return try {
            val uid = requireUserId()
            val bName = settings.businessName.trim().ifBlank { "MASTER ADVERTISERS & PRINTERS" }.take(120)
            val currency = settings.currencySymbol.trim().ifBlank { "PKR" }.take(10)
            val docRef = userDoc(uid).collection("settings").document("profile")
            path = docRef.path
            val exists = docRef.get().await().exists()
            val fields = mutableMapOf<String, Any>(
                "businessName" to bName,
                "ownerName" to settings.ownerName.trim().take(120),
                "phone" to settings.phone.trim().take(40),
                "address" to settings.address.trim().take(300),
                "currencySymbol" to currency,
                "taxRatePercent" to settings.taxRatePercent.coerceIn(0.0, 100.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (exists) {
                docRef.update(fields).await()
            } else {
                fields["userId"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- BACKUP & RESTORE ---
    fun buildBackupJson(
        orders: List<OrderRecord>,
        expenses: List<ExpenseRecord>,
        purchases: List<PurchaseRecord>,
        inventory: List<InventoryItem>,
        requests: List<PurchaseRequestItem>,
        customers: List<CustomerRecord>,
        closings: List<DailyClosingRecord>,
        settings: BusinessSettings
    ): String {
        val root = JSONObject()
        root.put("app", "MASTER ADVERTISERS & PRINTERS")
        root.put("version", 1)
        root.put("exportedOn", DateUtils.todayIso())

        root.put("settings", JSONObject().apply {
            put("businessName", settings.businessName)
            put("ownerName", settings.ownerName)
            put("phone", settings.phone)
            put("address", settings.address)
            put("currencySymbol", settings.currencySymbol)
            put("taxRatePercent", settings.taxRatePercent)
        })

        root.put("orders", JSONArray().apply {
            orders.forEach { o ->
                put(JSONObject().apply {
                    put("customerId", o.customerId)
                    put("customerName", o.customerName)
                    put("customerPhone", o.customerPhone)
                    put("orderDate", o.orderDate)
                    put("workDetails", o.workDetails)
                    put("quantity", o.quantity)
                    put("unit", o.unit)
                    put("totalAmount", o.totalAmount)
                    put("amountReceived", o.amountReceived)
                    put("remainingBalance", o.remainingBalance)
                    put("paymentMethod", o.paymentMethod)
                    put("orderStatus", o.orderStatus)
                    put("notes", o.notes)
                })
            }
        })

        root.put("expenses", JSONArray().apply {
            expenses.forEach { e ->
                put(JSONObject().apply {
                    put("category", e.category)
                    put("amount", e.amount)
                    put("expenseDate", e.expenseDate)
                    put("description", e.description)
                })
            }
        })

        root.put("purchases", JSONArray().apply {
            purchases.forEach { p ->
                put(JSONObject().apply {
                    put("productName", p.productName)
                    put("category", p.category)
                    put("quantity", p.quantity)
                    put("unitPrice", p.unitPrice)
                    put("totalAmount", p.totalAmount)
                    put("supplierName", p.supplierName)
                    put("purchaseDate", p.purchaseDate)
                    put("paymentStatus", p.paymentStatus)
                    put("notes", p.notes)
                })
            }
        })

        root.put("inventory", JSONArray().apply {
            inventory.forEach { i ->
                put(JSONObject().apply {
                    put("productName", i.productName)
                    put("category", i.category)
                    put("availableStock", i.availableStock)
                    put("minStockLevel", i.minStockLevel)
                    put("unit", i.unit)
                    put("purchasePrice", i.purchasePrice)
                    put("supplierName", i.supplierName)
                    put("lastPurchaseDate", i.lastPurchaseDate)
                })
            }
        })

        root.put("purchaseRequests", JSONArray().apply {
            requests.forEach { r ->
                put(JSONObject().apply {
                    put("itemName", r.itemName)
                    put("category", r.category)
                    put("requiredQuantity", r.requiredQuantity)
                    put("unit", r.unit)
                    put("estimatedPrice", r.estimatedPrice)
                    put("priority", r.priority)
                    put("purchaseStatus", r.purchaseStatus)
                    put("supplierName", r.supplierName)
                })
            }
        })

        root.put("customers", JSONArray().apply {
            customers.forEach { c ->
                put(JSONObject().apply {
                    put("name", c.name)
                    put("phone", c.phone)
                    put("email", c.email)
                    put("address", c.address)
                    put("notes", c.notes)
                })
            }
        })

        root.put("dailyClosings", JSONArray().apply {
            closings.forEach { d ->
                put(JSONObject().apply {
                    put("closingDate", d.closingDate)
                    put("totalCustomers", d.totalCustomers)
                    put("totalOrders", d.totalOrders)
                    put("totalSales", d.totalSales)
                    put("totalReceived", d.totalReceived)
                    put("totalRemaining", d.totalRemaining)
                    put("totalExpenses", d.totalExpenses)
                    put("totalPurchases", d.totalPurchases)
                    put("netProfit", d.netProfit)
                    put("lowStockCount", d.lowStockCount)
                    put("outOfStockCount", d.outOfStockCount)
                    put("pendingPurchaseCount", d.pendingPurchaseCount)
                    put("notes", d.notes)
                })
            }
        })

        return root.toString(2)
    }

    suspend fun restoreBackupJson(json: String): Result<Int> {
        return try {
            val uid = requireUserId()
            val root = JSONObject(json)
            var restoredCount = 0

            val writes = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

            root.optJSONObject("settings")?.let { s ->
                val ref = userDoc(uid).collection("settings").document("profile")
                writes.add(
                    ref to mapOf(
                        "userId" to uid,
                        "businessName" to s.optString("businessName", "MASTER ADVERTISERS & PRINTERS").take(120),
                        "ownerName" to s.optString("ownerName", "").take(120),
                        "phone" to s.optString("phone", "").take(40),
                        "address" to s.optString("address", "").take(300),
                        "currencySymbol" to s.optString("currencySymbol", "PKR").ifBlank { "PKR" }.take(10),
                        "taxRatePercent" to s.optDouble("taxRatePercent", 0.0).coerceIn(0.0, 100.0),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            root.optJSONArray("customers")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name", "").trim().take(120)
                    if (name.isEmpty()) continue
                    writes.add(
                        userDoc(uid).collection("customers").document() to mapOf(
                            "userId" to uid,
                            "name" to name,
                            "phone" to o.optString("phone", "").take(40),
                            "email" to o.optString("email", "").take(120),
                            "address" to o.optString("address", "").take(300),
                            "notes" to o.optString("notes", "").take(500),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            root.optJSONArray("orders")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("customerName", "").trim().take(120)
                    val details = o.optString("workDetails", "").trim().take(500)
                    if (name.isEmpty() || details.isEmpty()) continue
                    val total = o.optDouble("totalAmount", 0.0).coerceAtLeast(0.0)
                    val recv = o.optDouble("amountReceived", 0.0).coerceIn(0.0, total)
                    val date = o.optString("orderDate", "").takeIf { DateUtils.isValidIsoDate(it) } ?: DateUtils.todayIso()
                    writes.add(
                        userDoc(uid).collection("orders").document() to mapOf(
                            "userId" to uid,
                            "customerId" to o.optString("customerId", "").take(128),
                            "customerName" to name,
                            "customerPhone" to o.optString("customerPhone", "").take(40),
                            "orderDate" to date,
                            "workDetails" to details,
                            "quantity" to o.optDouble("quantity", 1.0).coerceAtLeast(0.01),
                            "unit" to o.optString("unit", "pcs").take(40),
                            "totalAmount" to total,
                            "amountReceived" to recv,
                            "remainingBalance" to (total - recv).coerceAtLeast(0.0),
                            "paymentMethod" to PaymentMethod.fromRaw(o.optString("paymentMethod")).name,
                            "orderStatus" to OrderStatus.fromRaw(o.optString("orderStatus")).name,
                            "notes" to o.optString("notes", "").take(500),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            root.optJSONArray("expenses")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val desc = o.optString("description", "").trim().take(500)
                    val amt = o.optDouble("amount", 0.0)
                    if (desc.isEmpty() || amt <= 0.0) continue
                    val date = o.optString("expenseDate", "").takeIf { DateUtils.isValidIsoDate(it) } ?: DateUtils.todayIso()
                    writes.add(
                        userDoc(uid).collection("expenses").document() to mapOf(
                            "userId" to uid,
                            "category" to ExpenseCategory.fromRaw(o.optString("category")).name,
                            "amount" to amt,
                            "expenseDate" to date,
                            "description" to desc,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            root.optJSONArray("purchases")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("productName", "").trim().take(150)
                    val qty = o.optDouble("quantity", 0.0)
                    if (name.isEmpty() || qty <= 0.0) continue
                    val price = o.optDouble("unitPrice", 0.0).coerceAtLeast(0.0)
                    val date = o.optString("purchaseDate", "").takeIf { DateUtils.isValidIsoDate(it) } ?: DateUtils.todayIso()
                    writes.add(
                        userDoc(uid).collection("purchases").document() to mapOf(
                            "userId" to uid,
                            "productName" to name,
                            "category" to InventoryCategory.fromRaw(o.optString("category")).name,
                            "quantity" to qty,
                            "unitPrice" to price,
                            "totalAmount" to (qty * price),
                            "supplierName" to o.optString("supplierName", "").take(150),
                            "purchaseDate" to date,
                            "paymentStatus" to PurchasePaymentStatus.fromRaw(o.optString("paymentStatus")).name,
                            "notes" to o.optString("notes", "").take(500),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            root.optJSONArray("inventory")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("productName", "").trim().take(150)
                    if (name.isEmpty()) continue
                    val last = o.optString("lastPurchaseDate", "").takeIf { it.isEmpty() || DateUtils.isValidIsoDate(it) } ?: ""
                    writes.add(
                        userDoc(uid).collection("inventory").document() to mapOf(
                            "userId" to uid,
                            "productName" to name,
                            "category" to InventoryCategory.fromRaw(o.optString("category")).name,
                            "availableStock" to o.optDouble("availableStock", 0.0).coerceAtLeast(0.0),
                            "minStockLevel" to o.optDouble("minStockLevel", 5.0).coerceAtLeast(0.0),
                            "unit" to o.optString("unit", "pcs").take(40),
                            "purchasePrice" to o.optDouble("purchasePrice", 0.0).coerceAtLeast(0.0),
                            "supplierName" to o.optString("supplierName", "").take(150),
                            "lastPurchaseDate" to last,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            root.optJSONArray("purchaseRequests")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("itemName", "").trim().take(150)
                    val qty = o.optDouble("requiredQuantity", 0.0)
                    if (name.isEmpty() || qty <= 0.0) continue
                    writes.add(
                        userDoc(uid).collection("purchase_requests").document() to mapOf(
                            "userId" to uid,
                            "itemName" to name,
                            "category" to InventoryCategory.fromRaw(o.optString("category")).name,
                            "requiredQuantity" to qty,
                            "unit" to o.optString("unit", "pcs").take(40),
                            "estimatedPrice" to o.optDouble("estimatedPrice", 0.0).coerceAtLeast(0.0),
                            "priority" to PurchasePriority.fromRaw(o.optString("priority")).name,
                            "purchaseStatus" to PurchaseRequestStatus.fromRaw(o.optString("purchaseStatus")).name,
                            "supplierName" to o.optString("supplierName", "").take(150),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            // Commit in chunks of 400 to stay safely within Firestore 500-write batch limit
            writes.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, payload) ->
                    batch.set(ref, payload)
                }
                batch.commit().await()
                restoredCount += chunk.size
            }
            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/backup_restore")
            Result.failure(e)
        }
    }

    private suspend fun deleteDocument(collection: String, docId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$collection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID cannot be blank." }
            val docRef = userDoc(uid).collection(collection).document(docId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
