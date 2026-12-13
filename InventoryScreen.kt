package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.material3.Surface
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
import com.example.data.PurchasePriority
import com.example.data.PurchaseRequestItem
import com.example.data.StockLevel
import com.example.export.ReportExportManager
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EnumDropdownField
import com.example.ui.components.GlassCard
import com.example.ui.components.SearchFieldBar
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.OfficeSnapshot

@Composable
fun InventoryScreen(
    snapshot: OfficeSnapshot,
    onSaveItem: (InventoryItem) -> Unit,
    onAdjustStock: (String, Double) -> Unit,
    onDeleteItem: (String) -> Unit,
    onSendToPurchaseList: (PurchaseRequestItem) -> Unit
) {
    val context = LocalContext.current
    val currency = snapshot.settings.currencySymbol
    var query by remember { mutableStateOf("") }
    var stockFilter by remember { mutableStateOf<StockLevel?>(null) }
    var categoryFilter by remember { mutableStateOf<InventoryCategory?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<InventoryItem?>(null) }
    var deleting by remember { mutableStateOf<InventoryItem?>(null) }

    val availableCount = snapshot.inventory.count { it.stockLevel == StockLevel.AVAILABLE }
    val lowCount = snapshot.lowStockItems.size
    val outCount = snapshot.outOfStockItems.size

    val filtered = remember(snapshot.inventory, query, stockFilter, categoryFilter) {
        snapshot.inventory.filter { i ->
            val matchQ = query.isBlank() ||
                i.productName.contains(query, ignoreCase = true) ||
                i.supplierName.contains(query, ignoreCase = true) ||
                i.categoryEnum.label.contains(query, ignoreCase = true)
            val matchLevel = stockFilter == null || i.stockLevel == stockFilter
            val matchCat = categoryFilter == null || i.categoryEnum == categoryFilter
            matchQ && matchLevel && matchCat
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier.testTag("add_inventory_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Stock Item")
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
                    title = "Smart Inventory / Stock",
                    subtitle = "Automatic stock status tracking & low-stock alerts",
                    trailing = {
                        OutlinedButton(
                            onClick = {
                                val file = ReportExportManager.exportInventoryCsv(context, filtered)
                                ReportExportManager.shareFile(context, file, "text/csv", "Export Inventory (Excel/CSV)")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("export_inventory_csv_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Excel")
                        }
                    }
                )
            }

            // Three automatic stock category summary cards
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryMiniCard("Available", availableCount.toString(), ProfitGreen, Modifier.weight(1f))
                    SummaryMiniCard("Low Stock", lowCount.toString(), WarningAmber, Modifier.weight(1f))
                    SummaryMiniCard("Out of Stock", outCount.toString(), ExpenseRose, Modifier.weight(1f))
                }
            }

            if (outCount > 0 || lowCount > 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (outCount > 0) ExpenseRose.copy(alpha = 0.12f) else WarningAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, (if (outCount > 0) ExpenseRose else WarningAmber).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Warning,
                                contentDescription = "Stock alert",
                                tint = if (outCount > 0) ExpenseRose else WarningAmber
                            )
                            Text(
                                text = "$outCount item(s) out of stock and $lowCount item(s) running low. Use the cart button on any alert item to add it to Things to Purchase.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            item {
                SearchFieldBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search paper, flex, vinyl, ink, toner...",
                    testTag = "inventory_search_input"
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = stockFilter == null, onClick = { stockFilter = null }, label = { Text("All Status") })
                    StockLevel.entries.forEach { lvl ->
                        FilterChip(
                            selected = stockFilter == lvl,
                            onClick = { stockFilter = if (stockFilter == lvl) null else lvl },
                            label = { Text(lvl.label) }
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = categoryFilter == null, onClick = { categoryFilter = null }, label = { Text("All Materials") })
                    InventoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Inventory2,
                        title = "No inventory items found",
                        subtitle = "Add printing materials such as paper, flex, vinyl, stickers, ink, or toner.",
                        actionLabel = "Add Item",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val lvlColor = when (item.stockLevel) {
                        StockLevel.AVAILABLE -> ProfitGreen
                        StockLevel.LOW -> WarningAmber
                        StockLevel.OUT_OF_STOCK -> ExpenseRose
                    }
                    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = lvlColor.copy(alpha = 0.35f)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.productName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${item.categoryEnum.label} • Supplier: ${item.supplierName.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(item.stockLevel.label, lvlColor)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(
                                        "Stock: ${MoneyUtils.formatQty(item.availableStock, item.unit)}  (Min: ${MoneyUtils.formatQty(item.minStockLevel)})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = lvlColor
                                    )
                                    Text(
                                        "Price: ${MoneyUtils.format(item.purchasePrice, currency)} • Last: ${DateUtils.displayDate(item.lastPurchaseDate)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onAdjustStock(item.id, (item.availableStock - 1.0).coerceAtLeast(0.0)) },
                                        modifier = Modifier.testTag("stock_minus_button")
                                    ) { Icon(Icons.Rounded.Remove, contentDescription = "Decrease stock") }
                                    Text(MoneyUtils.formatQty(item.availableStock), style = MaterialTheme.typography.titleSmall)
                                    IconButton(
                                        onClick = { onAdjustStock(item.id, item.availableStock + 1.0) },
                                        modifier = Modifier.testTag("stock_plus_button")
                                    ) { Icon(Icons.Rounded.Add, contentDescription = "Increase stock") }
                                }
                                Row {
                                    if (item.stockLevel != StockLevel.AVAILABLE) {
                                        IconButton(
                                            onClick = {
                                                onSendToPurchaseList(
                                                    PurchaseRequestItem(
                                                        itemName = item.productName,
                                                        category = item.category,
                                                        requiredQuantity = maxOf(item.minStockLevel * 2 - item.availableStock, 1.0),
                                                        unit = item.unit,
                                                        estimatedPrice = item.purchasePrice,
                                                        priority = if (item.stockLevel == StockLevel.OUT_OF_STOCK) PurchasePriority.URGENT.name else PurchasePriority.HIGH.name,
                                                        supplierName = item.supplierName
                                                    )
                                                )
                                            },
                                            modifier = Modifier.testTag("send_to_purchase_button")
                                        ) {
                                            Icon(Icons.Rounded.AddShoppingCart, contentDescription = "Add to Things to Purchase", tint = WarningAmber)
                                        }
                                    }
                                    IconButton(onClick = { editing = item }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit Item") }
                                    IconButton(onClick = { deleting = item }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete Item", tint = ExpenseRose) }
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
        InventoryFormDialog(
            initial = InventoryItem(lastPurchaseDate = DateUtils.todayIso()),
            onDismiss = { showCreate = false },
            onSave = { onSaveItem(it); showCreate = false }
        )
    }
    editing?.let { item ->
        InventoryFormDialog(
            initial = item,
            onDismiss = { editing = null },
            onSave = { onSaveItem(it); editing = null }
        )
    }
    deleting?.let { item ->
        ConfirmDeleteDialog(
            title = "Delete Stock Item",
            message = "Remove '${item.productName}' from inventory?",
            onConfirm = { onDeleteItem(item.id); deleting = null },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun InventoryFormDialog(
    initial: InventoryItem,
    onDismiss: () -> Unit,
    onSave: (InventoryItem) -> Unit
) {
    var name by remember { mutableStateOf(initial.productName) }
    var category by remember { mutableStateOf(initial.categoryEnum) }
    var stock by remember { mutableStateOf(initial.availableStock.toString().removeSuffix(".0")) }
    var minStock by remember { mutableStateOf(initial.minStockLevel.toString().removeSuffix(".0")) }
    var unit by remember { mutableStateOf(initial.unit.ifBlank { "pcs" }) }
    var price by remember { mutableStateOf(if (initial.purchasePrice == 0.0) "" else initial.purchasePrice.toString().removeSuffix(".0")) }
    var supplier by remember { mutableStateOf(initial.supplierName) }
    var lastDate by remember { mutableStateOf(initial.lastPurchaseDate.ifBlank { DateUtils.todayIso() }) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add Inventory Item" else "Edit Stock Item") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                EnumDropdownField(label = "Category", selected = category, options = InventoryCategory.entries, optionLabel = { it.label }, onSelected = { category = it }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = stock, onValueChange = { stock = it }, label = { Text("Available *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minStock, onValueChange = { minStock = it }, label = { Text("Min Level *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Unit Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                DatePickerField(label = "Last Purchase Date", isoDate = lastDate, onDateSelected = { lastDate = it })
                if (err != null) Text(err ?: "", color = ExpenseRose, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val s = stock.toDoubleOrNull() ?: -1.0
                    val m = minStock.toDoubleOrNull() ?: -1.0
                    val p = price.toDoubleOrNull() ?: 0.0
                    when {
                        name.isBlank() -> err = "Product name is required"
                        s < 0.0 -> err = "Available stock cannot be negative"
                        m < 0.0 -> err = "Minimum stock cannot be negative"
                        else -> onSave(
                            initial.copy(
                                productName = name.trim(),
                                category = category.name,
                                availableStock = s,
                                minStockLevel = m,
                                unit = unit.trim().ifBlank { "pcs" },
                                purchasePrice = p.coerceAtLeast(0.0),
                                supplierName = supplier.trim(),
                                lastPurchaseDate = lastDate
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_inventory_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
