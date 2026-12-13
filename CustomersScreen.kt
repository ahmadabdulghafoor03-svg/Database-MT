package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustomerRecord
import com.example.data.CustomerSummary
import com.example.data.DateUtils
import com.example.data.MoneyUtils
import com.example.export.ReportExportManager
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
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
fun CustomersScreen(
    snapshot: OfficeSnapshot,
    onSaveCustomer: (CustomerRecord) -> Unit,
    onDeleteCustomer: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = snapshot.settings.currencySymbol
    var query by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CustomerRecord?>(null) }
    var deleting by remember { mutableStateOf<CustomerRecord?>(null) }
    var historyFor by remember { mutableStateOf<CustomerSummary?>(null) }

    val summaries = remember(snapshot, query) {
        snapshot.customerSummaries.filter { s ->
            query.isBlank() ||
                s.customer.name.contains(query, ignoreCase = true) ||
                s.customer.phone.contains(query, ignoreCase = true)
        }
    }

    val totalReceivables = summaries.sumOf { it.pendingPayments }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Customer")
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
                    title = "Customer Database",
                    subtitle = "${summaries.size} customer(s) • Live order history",
                    trailing = {
                        OutlinedButton(
                            onClick = {
                                val file = ReportExportManager.exportCustomersCsv(context, summaries)
                                ReportExportManager.shareFile(context, file, "text/csv", "Export Customers (Excel/CSV)")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("export_customers_csv_button")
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
                    SummaryMiniCard("Total Customers", summaries.size.toString(), Cyan500, Modifier.weight(1f))
                    SummaryMiniCard("Total Pending Due", MoneyUtils.formatCompact(totalReceivables, currency), WarningAmber, Modifier.weight(1f))
                }
            }

            item {
                SearchFieldBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search by customer name or phone...",
                    testTag = "customers_search_input"
                )
            }

            if (summaries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Groups,
                        title = "No customers found",
                        subtitle = "Customers are added automatically when you log daily orders, or add one directly here.",
                        actionLabel = "Add Customer",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(summaries, key = { it.customer.id }) { s ->
                    val c = s.customer
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { historyFor = s }
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        c.phone.ifBlank { "No phone number" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(
                                    label = "${s.totalOrders} Orders",
                                    color = Cyan500
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(
                                        "Spent: ${MoneyUtils.format(s.totalSpent, currency)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ProfitGreen
                                    )
                                    Text(
                                        "Pending: ${MoneyUtils.format(s.pendingPayments, currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (s.pendingPayments > 0) ExpenseRose else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    IconButton(onClick = { historyFor = s }) { Icon(Icons.Rounded.History, contentDescription = "Order History", tint = Cyan500) }
                                    IconButton(onClick = { editing = c }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit Customer") }
                                    IconButton(onClick = { deleting = c }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete Customer", tint = ExpenseRose) }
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
        CustomerFormDialog(
            initial = CustomerRecord(),
            onDismiss = { showCreate = false },
            onSave = { onSaveCustomer(it); showCreate = false }
        )
    }
    editing?.let { c ->
        CustomerFormDialog(
            initial = c,
            onDismiss = { editing = null },
            onSave = { onSaveCustomer(it); editing = null }
        )
    }
    deleting?.let { c ->
        ConfirmDeleteDialog(
            title = "Delete Customer",
            message = "Delete '${c.name}' from the customer database?",
            onConfirm = { onDeleteCustomer(c.id); deleting = null },
            onDismiss = { deleting = null }
        )
    }
    historyFor?.let { s ->
        AlertDialog(
            onDismissRequest = { historyFor = null },
            title = { Text("${s.customer.name} — Order History") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Phone: ${s.customer.phone.ifBlank { "—" }}\nTotal Orders: ${s.totalOrders}  •  Spent: ${MoneyUtils.format(s.totalSpent, currency)}\nPending Due: ${MoneyUtils.format(s.pendingPayments, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    if (s.orders.isEmpty()) {
                        Text("No previous orders yet.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        s.orders.forEach { o ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${DateUtils.displayDate(o.orderDate)} • ${o.orderStatusEnum.label}", style = MaterialTheme.typography.labelMedium, color = Cyan500)
                                Text(o.workDetails, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Total: ${MoneyUtils.format(o.totalAmount, currency)} | Paid: ${MoneyUtils.format(o.amountReceived, currency)} | Due: ${MoneyUtils.format(o.remainingBalance, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (o.remainingBalance > 0) ExpenseRose else ProfitGreen
                                )
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { historyFor = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun CustomerFormDialog(
    initial: CustomerRecord,
    onDismiss: () -> Unit,
    onSave: (CustomerRecord) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var phone by remember { mutableStateOf(initial.phone) }
    var email by remember { mutableStateOf(initial.email) }
    var address by remember { mutableStateOf(initial.address) }
    var notes by remember { mutableStateOf(initial.notes) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add Customer" else "Edit Customer") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                if (err != null) Text(err ?: "", color = ExpenseRose, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) err = "Customer name is required"
                    else onSave(initial.copy(name = name.trim(), phone = phone.trim(), email = email.trim(), address = address.trim(), notes = notes.trim()))
                },
                modifier = Modifier.testTag("save_customer_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
