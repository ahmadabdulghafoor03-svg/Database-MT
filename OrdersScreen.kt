package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.MoneyUtils
import com.example.data.OrderRecord
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.export.ReportExportManager
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EnumDropdownField
import com.example.ui.components.GlassCard
import com.example.ui.components.SearchFieldBar
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Cyan500
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.Purple500
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.OfficeSnapshot

@Composable
fun DailyRecordsScreen(
    snapshot: OfficeSnapshot,
    onSaveOrder: (OrderRecord) -> Unit,
    onDeleteOrder: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = snapshot.settings.currencySymbol
    var selectedDate by remember { mutableStateOf(DateUtils.todayIso()) }

    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var workDetails by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("pcs") }
    var totalAmount by remember { mutableStateOf("") }
    var amountReceived by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var orderStatus by remember { mutableStateOf(OrderStatus.PENDING) }
    var notes by remember { mutableStateOf("") }
    var editingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var deletingOrder by remember { mutableStateOf<OrderRecord?>(null) }

    val totalVal = totalAmount.toDoubleOrNull() ?: 0.0
    val recvVal = (amountReceived.toDoubleOrNull() ?: 0.0).coerceIn(0.0, totalVal.coerceAtLeast(0.0))
    val balanceVal = (totalVal - recvVal).coerceAtLeast(0.0)

    val dayOrders = remember(snapshot.orders, selectedDate) {
        snapshot.orders.filter { it.orderDate == selectedDate }
    }
    val daySummary = snapshot.summaryForDate(selectedDate)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "Daily Customer & Sales Entry",
                subtitle = "Record printing jobs with automatic balance calculation"
            )
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = { customerName = it },
                            label = { Text("Customer Name *") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("daily_customer_name_input")
                        )
                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = { customerPhone = it },
                            label = { Text("Phone Number") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("daily_customer_phone_input")
                        )
                    }

                    DatePickerField(
                        label = "Order Date",
                        isoDate = selectedDate,
                        onDateSelected = { selectedDate = it },
                        testTag = "daily_order_date_field"
                    )

                    OutlinedTextField(
                        value = workDetails,
                        onValueChange = { workDetails = it },
                        label = { Text("Work / Printing Details *") },
                        placeholder = { Text("e.g., 10x5 Flex Banner, Business Cards, Vinyl Stickers") },
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("daily_work_details_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = quantity,
                            onValueChange = { quantity = it },
                            label = { Text("Qty *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("daily_quantity_input")
                        )
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it },
                            label = { Text("Unit") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = totalAmount,
                            onValueChange = { totalAmount = it },
                            label = { Text("Total Amount *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("daily_total_amount_input")
                        )
                        OutlinedTextField(
                            value = amountReceived,
                            onValueChange = { amountReceived = it },
                            label = { Text("Amount Received") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("daily_received_input")
                        )
                    }

                    GlassCard(
                        borderColor = Cyan500.copy(alpha = 0.4f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Remaining Balance (Auto)", style = MaterialTheme.typography.labelLarge)
                            Text(
                                MoneyUtils.format(balanceVal, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (balanceVal > 0) WarningAmber else ProfitGreen
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        EnumDropdownField(
                            label = "Payment Method",
                            selected = paymentMethod,
                            options = PaymentMethod.entries,
                            optionLabel = { it.label },
                            onSelected = { paymentMethod = it },
                            modifier = Modifier.weight(1f)
                        )
                        EnumDropdownField(
                            label = "Order Status",
                            selected = orderStatus,
                            options = OrderStatus.entries,
                            optionLabel = { it.label },
                            onSelected = { orderStatus = it },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (Optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val qty = quantity.toDoubleOrNull() ?: 0.0
                            val tot = totalAmount.toDoubleOrNull() ?: -1.0
                            when {
                                customerName.isBlank() -> onMessage("Please enter customer name")
                                workDetails.isBlank() -> onMessage("Please enter work / printing details")
                                qty <= 0.0 -> onMessage("Quantity must be greater than zero")
                                tot < 0.0 -> onMessage("Please enter a valid total order amount")
                                else -> {
                                    onSaveOrder(
                                        OrderRecord(
                                            customerName = customerName.trim(),
                                            customerPhone = customerPhone.trim(),
                                            orderDate = selectedDate,
                                            workDetails = workDetails.trim(),
                                            quantity = qty,
                                            unit = unit.trim().ifBlank { "pcs" },
                                            totalAmount = tot,
                                            amountReceived = recvVal,
                                            remainingBalance = (tot - recvVal).coerceAtLeast(0.0),
                                            paymentMethod = paymentMethod.name,
                                            orderStatus = orderStatus.name,
                                            notes = notes.trim()
                                        )
                                    )
                                    customerName = ""
                                    customerPhone = ""
                                    workDetails = ""
                                    quantity = "1"
                                    totalAmount = ""
                                    amountReceived = ""
                                    notes = ""
                                    paymentMethod = PaymentMethod.CASH
                                    orderStatus = OrderStatus.PENDING
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_daily_order_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Customer & Order Record")
                    }
                }
            }
        }

        // Day totals summary strip
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryMiniCard("Day Sales", MoneyUtils.formatCompact(daySummary.totalSales, currency), Cyan500, Modifier.weight(1f))
                SummaryMiniCard("Received", MoneyUtils.formatCompact(daySummary.totalReceived, currency), ProfitGreen, Modifier.weight(1f))
                SummaryMiniCard("Balance", MoneyUtils.formatCompact(daySummary.totalRemaining, currency), WarningAmber, Modifier.weight(1f))
            }
        }

        item {
            SectionHeaderRow(
                title = "Entries for ${DateUtils.displayDate(selectedDate)}",
                subtitle = "${dayOrders.size} order(s)"
            )
        }

        if (dayOrders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ShoppingBag,
                    title = "No entries on this date",
                    subtitle = "Submit the form above to record your customer order."
                )
            }
        } else {
            items(dayOrders, key = { it.id }) { ord ->
                OrderRowCard(
                    order = ord,
                    currency = currency,
                    onEdit = { editingOrder = ord },
                    onDelete = { deletingOrder = ord },
                    onSharePdf = {
                        val file = ReportExportManager.generateOrderReceiptPdf(context, ord, snapshot.settings)
                        ReportExportManager.shareFile(context, file, "application/pdf", "Share Order Invoice")
                    }
                )
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }

    editingOrder?.let { order ->
        OrderFormDialog(
            initial = order,
            onDismiss = { editingOrder = null },
            onSave = { updated ->
                onSaveOrder(updated)
                editingOrder = null
            }
        )
    }
    deletingOrder?.let { order ->
        ConfirmDeleteDialog(
            title = "Delete Order",
            message = "Delete order for ${order.customerName}?",
            onConfirm = {
                onDeleteOrder(order.id)
                deletingOrder = null
            },
            onDismiss = { deletingOrder = null }
        )
    }
}

@Composable
fun SalesOrdersScreen(
    snapshot: OfficeSnapshot,
    onSaveOrder: (OrderRecord) -> Unit,
    onDeleteOrder: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = snapshot.settings.currencySymbol
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<OrderStatus?>(null) }
    var dateFilter by remember { mutableStateOf("") }
    var editingOrder by remember { mutableStateOf<OrderRecord?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var deletingOrder by remember { mutableStateOf<OrderRecord?>(null) }

    val filtered = remember(snapshot.orders, query, statusFilter, dateFilter) {
        snapshot.orders.filter { o ->
            val matchQuery = query.isBlank() ||
                o.customerName.contains(query, ignoreCase = true) ||
                o.customerPhone.contains(query, ignoreCase = true) ||
                o.workDetails.contains(query, ignoreCase = true)
            val matchStatus = statusFilter == null || o.orderStatusEnum == statusFilter
            val matchDate = dateFilter.isBlank() || o.orderDate == dateFilter
            matchQuery && matchStatus && matchDate
        }
    }

    val totalSales = filtered.sumOf { it.totalAmount }
    val totalPending = filtered.sumOf { it.remainingBalance }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier.testTag("add_order_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Order")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeaderRow(
                    title = "Sales & Orders",
                    subtitle = "${filtered.size} matching orders",
                    trailing = {
                        OutlinedButton(
                            onClick = {
                                val file = ReportExportManager.exportOrdersCsv(context, filtered)
                                ReportExportManager.shareFile(context, file, "text/csv", "Export Orders (Excel/CSV)")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("export_orders_csv_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Excel")
                        }
                    }
                )
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryMiniCard("Total Sales", MoneyUtils.formatCompact(totalSales, currency), Cyan500, Modifier.weight(1f))
                    SummaryMiniCard("Pending Due", MoneyUtils.formatCompact(totalPending, currency), WarningAmber, Modifier.weight(1f))
                }
            }

            item {
                SearchFieldBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search customer, phone, or printing job...",
                    testTag = "orders_search_input"
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("All") }
                    )
                    OrderStatus.entries.forEach { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            label = { Text(st.label) }
                        )
                    }
                    FilterChip(
                        selected = dateFilter.isNotBlank(),
                        onClick = {
                            dateFilter = if (dateFilter.isBlank()) DateUtils.todayIso() else ""
                        },
                        label = { Text(if (dateFilter.isBlank()) "Today Only" else "Date: ${DateUtils.displayDate(dateFilter)} ×") }
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.ShoppingBag,
                        title = "No orders found",
                        subtitle = "Add a new printing order or clear your active filters.",
                        actionLabel = "Add Order",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { ord ->
                    OrderRowCard(
                        order = ord,
                        currency = currency,
                        onEdit = { editingOrder = ord },
                        onDelete = { deletingOrder = ord },
                        onSharePdf = {
                            val file = ReportExportManager.generateOrderReceiptPdf(context, ord, snapshot.settings)
                            ReportExportManager.shareFile(context, file, "application/pdf", "Share Order Invoice")
                        }
                    )
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showCreate) {
        OrderFormDialog(
            initial = OrderRecord(orderDate = DateUtils.todayIso()),
            onDismiss = { showCreate = false },
            onSave = {
                onSaveOrder(it)
                showCreate = false
            }
        )
    }
    editingOrder?.let { ord ->
        OrderFormDialog(
            initial = ord,
            onDismiss = { editingOrder = null },
            onSave = {
                onSaveOrder(it)
                editingOrder = null
            }
        )
    }
    deletingOrder?.let { ord ->
        ConfirmDeleteDialog(
            title = "Delete Order",
            message = "Permanently delete order for ${ord.customerName}?",
            onConfirm = {
                onDeleteOrder(ord.id)
                deletingOrder = null
            },
            onDismiss = { deletingOrder = null }
        )
    }
}

@Composable
fun SummaryMiniCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier, borderColor = accent.copy(alpha = 0.35f)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OrderRowCard(
    order: OrderRecord,
    currency: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSharePdf: () -> Unit
) {
    val statusColor = when (order.orderStatusEnum) {
        OrderStatus.PENDING -> WarningAmber
        OrderStatus.IN_PROGRESS -> InfoBlue
        OrderStatus.COMPLETED -> ProfitGreen
        OrderStatus.DELIVERED -> Purple500
    }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(order.customerName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${order.customerPhone.ifBlank { "No phone" }}  •  ${DateUtils.displayDate(order.orderDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(order.orderStatusEnum.label, statusColor)
            }

            Text(
                "${order.workDetails} (${MoneyUtils.formatQty(order.quantity, order.unit)})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Total: ${MoneyUtils.format(order.totalAmount, currency)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        "Paid: ${MoneyUtils.format(order.amountReceived, currency)} (${order.paymentMethodEnum.label}) • Due: ${MoneyUtils.format(order.remainingBalance, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (order.remainingBalance > 0) ExpenseRose else ProfitGreen
                    )
                }
                Row {
                    IconButton(onClick = onSharePdf, modifier = Modifier.testTag("share_order_pdf_button")) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Export Invoice PDF", tint = Cyan500)
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_order_button")) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Order")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_order_button")) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete Order", tint = ExpenseRose)
                    }
                }
            }
        }
    }
}

@Composable
fun OrderFormDialog(
    initial: OrderRecord,
    onDismiss: () -> Unit,
    onSave: (OrderRecord) -> Unit
) {
    var name by remember { mutableStateOf(initial.customerName) }
    var phone by remember { mutableStateOf(initial.customerPhone) }
    var date by remember { mutableStateOf(initial.orderDate.ifBlank { DateUtils.todayIso() }) }
    var details by remember { mutableStateOf(initial.workDetails) }
    var qty by remember { mutableStateOf(initial.quantity.toString().removeSuffix(".0")) }
    var unit by remember { mutableStateOf(initial.unit.ifBlank { "pcs" }) }
    var total by remember { mutableStateOf(if (initial.totalAmount == 0.0) "" else initial.totalAmount.toString().removeSuffix(".0")) }
    var received by remember { mutableStateOf(if (initial.amountReceived == 0.0) "" else initial.amountReceived.toString().removeSuffix(".0")) }
    var method by remember { mutableStateOf(initial.paymentMethodEnum) }
    var status by remember { mutableStateOf(initial.orderStatusEnum) }
    var notes by remember { mutableStateOf(initial.notes) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "New Order" else "Edit Order") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                DatePickerField(label = "Order Date", isoDate = date, onDateSelected = { date = it })
                OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Work Details *") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = total, onValueChange = { total = it }, label = { Text("Total *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = received, onValueChange = { received = it }, label = { Text("Received") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                EnumDropdownField(label = "Payment", selected = method, options = PaymentMethod.entries, optionLabel = { it.label }, onSelected = { method = it }, modifier = Modifier.fillMaxWidth())
                EnumDropdownField(label = "Status", selected = status, options = OrderStatus.entries, optionLabel = { it.label }, onSelected = { status = it }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (errorText != null) {
                    Text(errorText ?: "", color = ExpenseRose, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val q = qty.toDoubleOrNull() ?: 0.0
                    val t = total.toDoubleOrNull() ?: -1.0
                    val r = (received.toDoubleOrNull() ?: 0.0).coerceIn(0.0, t.coerceAtLeast(0.0))
                    when {
                        name.isBlank() -> errorText = "Customer name is required"
                        details.isBlank() -> errorText = "Work details are required"
                        q <= 0 -> errorText = "Quantity must be positive"
                        t < 0 -> errorText = "Total amount must be valid"
                        else -> onSave(
                            initial.copy(
                                customerName = name.trim(),
                                customerPhone = phone.trim(),
                                orderDate = date,
                                workDetails = details.trim(),
                                quantity = q,
                                unit = unit.trim().ifBlank { "pcs" },
                                totalAmount = t,
                                amountReceived = r,
                                remainingBalance = (t - r).coerceAtLeast(0.0),
                                paymentMethod = method.name,
                                orderStatus = status.name,
                                notes = notes.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_order_dialog_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
