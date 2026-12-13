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
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import com.example.data.InventoryCategory
import com.example.data.InventoryItem
import com.example.data.MoneyUtils
import com.example.data.PurchasePaymentStatus
import com.example.data.PurchaseRecord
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
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.OfficeSnapshot

@Composable
fun PurchasingScreen(
    snapshot: OfficeSnapshot,
    onSavePurchase: (PurchaseRecord, Boolean, List<InventoryItem>) -> Unit,
    onDeletePurchase: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = snapshot.settings.currencySymbol
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<PurchasePaymentStatus?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PurchaseRecord?>(null) }
    var deleting by remember { mutableStateOf<PurchaseRecord?>(null) }

    val filtered = remember(snapshot.purchases, query, statusFilter) {
        snapshot.purchases.filter { p ->
            val matchQ = query.isBlank() ||
                p.productName.contains(query, ignoreCase = true) ||
                p.supplierName.contains(query, ignoreCase = true)
            val matchS = statusFilter == null || p.paymentStatusEnum == statusFilter
            matchQ && matchS
        }
    }

    val totalAmount = filtered.sumOf { it.totalAmount }
    val pendingTotal = filtered.filter { it.paymentStatusEnum != PurchasePaymentStatus.PAID }.sumOf { it.totalAmount }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier.testTag("add_purchase_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Purchase")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeaderRow(
                    title = "Office Purchasing Records",
                    subtitle = "Complete material buying history synced with stock",
                    trailing = {
                        OutlinedButton(
                            onClick = {
                                val file = ReportExportManager.exportPurchasesCsv(context, filtered)
                                ReportExportManager.shareFile(context, file, "text/csv", "Export Purchases (Excel/CSV)")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("export_purchases_csv_button")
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
                    SummaryMiniCard("Total Purchased", MoneyUtils.formatCompact(totalAmount, currency), Cyan500, Modifier.weight(1f))
                    SummaryMiniCard("Pending / Partial", MoneyUtils.formatCompact(pendingTotal, currency), WarningAmber, Modifier.weight(1f))
                }
            }

            item {
                SearchFieldBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search product or supplier...",
                    testTag = "purchases_search_input"
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("All") })
                    PurchasePaymentStatus.entries.forEach { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            label = { Text(st.label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.LocalShipping,
                        title = "No purchases recorded",
                        subtitle = "Track flex rolls, paper reams, inks, toners, and supplies.",
                        actionLabel = "Add Purchase",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { p ->
                    val statusColor = when (p.paymentStatusEnum) {
                        PurchasePaymentStatus.PAID -> ProfitGreen
                        PurchasePaymentStatus.PARTIAL -> WarningAmber
                        PurchasePaymentStatus.PENDING -> ExpenseRose
                    }
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.productName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${p.categoryEnum.label} • ${p.supplierName.ifBlank { "No supplier" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(p.paymentStatusEnum.label, statusColor)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(
                                        MoneyUtils.format(p.totalAmount, currency),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        "${MoneyUtils.formatQty(p.quantity)} × ${MoneyUtils.format(p.unitPrice, currency)} • ${DateUtils.displayDate(p.purchaseDate)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    IconButton(onClick = { editing = p }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit Purchase") }
                                    IconButton(onClick = { deleting = p }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete Purchase", tint = ExpenseRose) }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showCreate) {
        PurchaseFormDialog(
            initial = PurchaseRecord(purchaseDate = DateUtils.todayIso()),
            isNew = true,
            onDismiss = { showCreate = false },
            onSave = { rec, sync -> onSavePurchase(rec, sync, snapshot.inventory); showCreate = false }
        )
    }
    editing?.let { p ->
        PurchaseFormDialog(
            initial = p,
            isNew = false,
            onDismiss = { editing = null },
            onSave = { rec, sync -> onSavePurchase(rec, sync, snapshot.inventory); editing = null }
        )
    }
    deleting?.let { p ->
        ConfirmDeleteDialog(
            title = "Delete Purchase",
            message = "Delete purchase record for '${p.productName}'?",
            onConfirm = { onDeletePurchase(p.id); deleting = null },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun PurchaseFormDialog(
    initial: PurchaseRecord,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (PurchaseRecord, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial.productName) }
    var category by remember { mutableStateOf(initial.categoryEnum) }
    var qty by remember { mutableStateOf(if (initial.quantity == 0.0) "1" else initial.quantity.toString().removeSuffix(".0")) }
    var price by remember { mutableStateOf(if (initial.unitPrice == 0.0) "" else initial.unitPrice.toString().removeSuffix(".0")) }
    var supplier by remember { mutableStateOf(initial.supplierName) }
    var date by remember { mutableStateOf(initial.purchaseDate.ifBlank { DateUtils.todayIso() }) }
    var status by remember { mutableStateOf(initial.paymentStatusEnum) }
    var notes by remember { mutableStateOf(initial.notes) }
    var syncStock by remember { mutableStateOf(isNew) }
    var err by remember { mutableStateOf<String?>(null) }

    val totalPreview = (qty.toDoubleOrNull() ?: 0.0) * (price.toDoubleOrNull() ?: 0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "New Purchase" else "Edit Purchase") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product / Material Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                EnumDropdownField(label = "Category", selected = category, options = InventoryCategory.entries, optionLabel = { it.label }, onSelected = { category = it }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Qty *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Unit Price *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Auto Total: ${MoneyUtils.format(totalPreview, "")}".trim(), style = MaterialTheme.typography.titleSmall, color = Cyan500)
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                DatePickerField(label = "Purchase Date", isoDate = date, onDateSelected = { date = it })
                EnumDropdownField(label = "Payment Status", selected = status, options = PurchasePaymentStatus.entries, optionLabel = { it.label }, onSelected = { status = it }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (isNew) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = syncStock, onCheckedChange = { syncStock = it })
                        Text("Automatically add quantity to Inventory stock", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (err != null) Text(err ?: "", color = ExpenseRose, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val q = qty.toDoubleOrNull() ?: 0.0
                    val p = price.toDoubleOrNull() ?: -1.0
                    when {
                        name.isBlank() -> err = "Product name is required"
                        q <= 0.0 -> err = "Quantity must be greater than zero"
                        p < 0.0 -> err = "Enter a valid unit price"
                        else -> onSave(
                            initial.copy(
                                productName = name.trim(),
                                category = category.name,
                                quantity = q,
                                unitPrice = p,
                                totalAmount = q * p,
                                supplierName = supplier.trim(),
                                purchaseDate = date,
                                paymentStatus = status.name,
                                notes = notes.trim()
                            ),
                            syncStock
                        )
                    }
                },
                modifier = Modifier.testTag("save_purchase_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
