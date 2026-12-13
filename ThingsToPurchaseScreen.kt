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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.InventoryCategory
import com.example.data.InventoryItem
import com.example.data.MoneyUtils
import com.example.data.PurchasePriority
import com.example.data.PurchaseRequestItem
import com.example.data.PurchaseRequestStatus
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EnumDropdownField
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Cyan500
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.OfficeSnapshot

@Composable
fun ThingsToPurchaseScreen(
    snapshot: OfficeSnapshot,
    onSaveRequest: (PurchaseRequestItem) -> Unit,
    onMarkPurchased: (PurchaseRequestItem, List<InventoryItem>, Double) -> Unit,
    onDeleteRequest: (String) -> Unit
) {
    val currency = snapshot.settings.currencySymbol
    var statusFilter by remember { mutableStateOf<PurchaseRequestStatus?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PurchaseRequestItem?>(null) }
    var deleting by remember { mutableStateOf<PurchaseRequestItem?>(null) }
    var confirmingBuy by remember { mutableStateOf<PurchaseRequestItem?>(null) }

    val sorted = remember(snapshot.purchaseRequests, statusFilter) {
        snapshot.purchaseRequests
            .filter { statusFilter == null || it.statusEnum == statusFilter }
            .sortedWith(
                compareBy<PurchaseRequestItem> { it.statusEnum == PurchaseRequestStatus.PURCHASED }
                    .thenByDescending { it.priorityEnum.ordinal }
            )
    }

    val pendingEst = snapshot.activePurchaseRequests.sumOf { it.estimatedPrice * it.requiredQuantity }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier.testTag("add_purchase_request_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Required Item")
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
                    title = "Things to Purchase",
                    subtitle = "Marking purchased auto-updates Purchases & Inventory"
                )
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryMiniCard("Items Needed", snapshot.activePurchaseRequests.size.toString(), WarningAmber, Modifier.weight(1f))
                    SummaryMiniCard("Estimated Budget", MoneyUtils.formatCompact(pendingEst, currency), Cyan500, Modifier.weight(1f))
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("All") })
                    PurchaseRequestStatus.entries.forEach { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            label = { Text(st.label) }
                        )
                    }
                }
            }

            if (sorted.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.PlaylistAddCheck,
                        title = "Purchase list is clear",
                        subtitle = "Add office supplies or printing stock that needs to be replaced soon.",
                        actionLabel = "Add Required Item",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(sorted, key = { it.id }) { req ->
                    val prioColor = when (req.priorityEnum) {
                        PurchasePriority.URGENT -> ExpenseRose
                        PurchasePriority.HIGH -> WarningAmber
                        PurchasePriority.MEDIUM -> InfoBlue
                        PurchasePriority.LOW -> ProfitGreen
                    }
                    val statusColor = when (req.statusEnum) {
                        PurchaseRequestStatus.NEEDED -> WarningAmber
                        PurchaseRequestStatus.ORDERED -> InfoBlue
                        PurchaseRequestStatus.PURCHASED -> ProfitGreen
                    }
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.itemName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${req.categoryEnum.label} • ${MoneyUtils.formatQty(req.requiredQuantity, req.unit)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusBadge(req.priorityEnum.label, prioColor)
                                    StatusBadge(req.statusEnum.label, statusColor)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(
                                        "Est: ${MoneyUtils.format(req.estimatedPrice * req.requiredQuantity, currency)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    if (req.supplierName.isNotBlank()) {
                                        Text("Supplier: ${req.supplierName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (req.statusEnum != PurchaseRequestStatus.PURCHASED) {
                                        Button(
                                            onClick = { confirmingBuy = req },
                                            colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = Color.White),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("mark_purchased_button")
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Bought", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    IconButton(onClick = { editing = req }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit Item") }
                                    IconButton(onClick = { deleting = req }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete Item", tint = ExpenseRose) }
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
        RequestFormDialog(
            initial = PurchaseRequestItem(),
            onDismiss = { showCreate = false },
            onSave = { onSaveRequest(it); showCreate = false }
        )
    }
    editing?.let { req ->
        RequestFormDialog(
            initial = req,
            onDismiss = { editing = null },
            onSave = { onSaveRequest(it); editing = null }
        )
    }
    deleting?.let { req ->
        ConfirmDeleteDialog(
            title = "Remove Required Item",
            message = "Remove '${req.itemName}' from Things to Purchase?",
            onConfirm = { onDeleteRequest(req.id); deleting = null },
            onDismiss = { deleting = null }
        )
    }
    confirmingBuy?.let { req ->
        var actualPrice by remember(req.id) { mutableStateOf(if (req.estimatedPrice == 0.0) "" else req.estimatedPrice.toString().removeSuffix(".0")) }
        AlertDialog(
            onDismissRequest = { confirmingBuy = null },
            title = { Text("Confirm Purchase & Restock") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "This will atomically mark '${req.itemName}' as Purchased, create a Purchasing Record, and add ${MoneyUtils.formatQty(req.requiredQuantity, req.unit)} to Inventory.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = actualPrice,
                        onValueChange = { actualPrice = it },
                        label = { Text("Actual Unit Price ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val unitP = actualPrice.toDoubleOrNull() ?: req.estimatedPrice
                        onMarkPurchased(req, snapshot.inventory, unitP.coerceAtLeast(0.0))
                        confirmingBuy = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_mark_purchased_button")
                ) { Text("Confirm & Update Stock") }
            },
            dismissButton = { TextButton(onClick = { confirmingBuy = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun RequestFormDialog(
    initial: PurchaseRequestItem,
    onDismiss: () -> Unit,
    onSave: (PurchaseRequestItem) -> Unit
) {
    var name by remember { mutableStateOf(initial.itemName) }
    var category by remember { mutableStateOf(initial.categoryEnum) }
    var qty by remember { mutableStateOf(if (initial.requiredQuantity == 0.0) "1" else initial.requiredQuantity.toString().removeSuffix(".0")) }
    var unit by remember { mutableStateOf(initial.unit.ifBlank { "pcs" }) }
    var estPrice by remember { mutableStateOf(if (initial.estimatedPrice == 0.0) "" else initial.estimatedPrice.toString().removeSuffix(".0")) }
    var priority by remember { mutableStateOf(initial.priorityEnum) }
    var status by remember { mutableStateOf(initial.statusEnum) }
    var supplier by remember { mutableStateOf(initial.supplierName) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add Required Item" else "Edit Required Item") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                EnumDropdownField(label = "Category", selected = category, options = InventoryCategory.entries, optionLabel = { it.label }, onSelected = { category = it }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Required Qty *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = estPrice, onValueChange = { estPrice = it }, label = { Text("Estimated Unit Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                EnumDropdownField(label = "Priority", selected = priority, options = PurchasePriority.entries, optionLabel = { it.label }, onSelected = { priority = it }, modifier = Modifier.fillMaxWidth())
                EnumDropdownField(label = "Status", selected = status, options = PurchaseRequestStatus.entries, optionLabel = { it.label }, onSelected = { status = it }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Preferred Supplier") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (err != null) Text(err ?: "", color = ExpenseRose, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val q = qty.toDoubleOrNull() ?: 0.0
                    val p = estPrice.toDoubleOrNull() ?: 0.0
                    when {
                        name.isBlank() -> err = "Item name is required"
                        q <= 0.0 -> err = "Quantity must be greater than zero"
                        else -> onSave(
                            initial.copy(
                                itemName = name.trim(),
                                category = category.name,
                                requiredQuantity = q,
                                unit = unit.trim().ifBlank { "pcs" },
                                estimatedPrice = p.coerceAtLeast(0.0),
                                priority = priority.name,
                                purchaseStatus = status.name,
                                supplierName = supplier.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_purchase_request_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
