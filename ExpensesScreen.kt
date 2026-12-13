package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.ReceiptLong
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.ExpenseCategory
import com.example.data.ExpenseRecord
import com.example.data.MoneyUtils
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
import com.example.ui.theme.Purple500
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.OfficeSnapshot

@Composable
fun ExpensesScreen(
    snapshot: OfficeSnapshot,
    onSaveExpense: (ExpenseRecord) -> Unit,
    onDeleteExpense: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = snapshot.settings.currencySymbol
    var query by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf<ExpenseCategory?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ExpenseRecord?>(null) }
    var deleting by remember { mutableStateOf<ExpenseRecord?>(null) }

    val dailyTotal = snapshot.summaryForDate(DateUtils.todayIso()).totalExpenses
    val weeklyTotal = snapshot.summaryForLastDays(7).totalExpenses
    val monthlyTotal = snapshot.summaryForCurrentMonth().totalExpenses

    val filtered = remember(snapshot.expenses, query, categoryFilter) {
        snapshot.expenses.filter { e ->
            val matchQ = query.isBlank() ||
                e.description.contains(query, ignoreCase = true) ||
                e.categoryEnum.label.contains(query, ignoreCase = true)
            val matchC = categoryFilter == null || e.categoryEnum == categoryFilter
            matchQ && matchC
        }
    }

    val catTotals = remember(snapshot.expenses) {
        ExpenseCategory.entries.map { cat ->
            cat to snapshot.expenses.filter { it.categoryEnum == cat }.sumOf { it.amount }
        }.filter { it.second > 0.0 }.sortedByDescending { it.second }
    }
    val maxCatTotal = (catTotals.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier.testTag("add_expense_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Expense")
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
                    title = "Daily Office Expenses",
                    subtitle = "Auto-calculated daily, weekly & monthly totals",
                    trailing = {
                        OutlinedButton(
                            onClick = {
                                val file = ReportExportManager.exportExpensesCsv(context, filtered)
                                ReportExportManager.shareFile(context, file, "text/csv", "Export Expenses (Excel/CSV)")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("export_expenses_csv_button")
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
                    SummaryMiniCard("Daily", MoneyUtils.formatCompact(dailyTotal, currency), ExpenseRose, Modifier.weight(1f))
                    SummaryMiniCard("Weekly (7d)", MoneyUtils.formatCompact(weeklyTotal, currency), WarningAmber, Modifier.weight(1f))
                    SummaryMiniCard("Monthly", MoneyUtils.formatCompact(monthlyTotal, currency), Purple500, Modifier.weight(1f))
                }
            }

            if (catTotals.isNotEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Category Breakdown", style = MaterialTheme.typography.titleMedium)
                            catTotals.forEach { (cat, sum) ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(cat.label, style = MaterialTheme.typography.bodySmall)
                                        Text(MoneyUtils.format(sum, currency), style = MaterialTheme.typography.labelMedium)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((sum / maxCatTotal).toFloat().coerceIn(0.03f, 1f))
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(if (cat == ExpenseCategory.ELECTRICITY) WarningAmber else ExpenseRose)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SearchFieldBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search description or category...",
                    testTag = "expenses_search_input"
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = categoryFilter == null, onClick = { categoryFilter = null }, label = { Text("All") })
                    ExpenseCategory.entries.forEach { cat ->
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
                        icon = Icons.Rounded.ReceiptLong,
                        title = "No expenses recorded",
                        subtitle = "Log tea, bills, transport, staff, or office expenses.",
                        actionLabel = "Add Expense",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { exp ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                StatusBadge(exp.categoryEnum.label, Cyan500)
                                Text(exp.description, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(DateUtils.displayDate(exp.expenseDate), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    MoneyUtils.format(exp.amount, currency),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ExpenseRose
                                )
                                Row {
                                    IconButton(onClick = { editing = exp }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit Expense") }
                                    IconButton(onClick = { deleting = exp }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete Expense", tint = ExpenseRose) }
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
        ExpenseFormDialog(
            initial = ExpenseRecord(expenseDate = DateUtils.todayIso()),
            onDismiss = { showCreate = false },
            onSave = { onSaveExpense(it); showCreate = false }
        )
    }
    editing?.let { exp ->
        ExpenseFormDialog(
            initial = exp,
            onDismiss = { editing = null },
            onSave = { onSaveExpense(it); editing = null }
        )
    }
    deleting?.let { exp ->
        ConfirmDeleteDialog(
            title = "Delete Expense",
            message = "Delete '${exp.description}'?",
            onConfirm = { onDeleteExpense(exp.id); deleting = null },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun ExpenseFormDialog(
    initial: ExpenseRecord,
    onDismiss: () -> Unit,
    onSave: (ExpenseRecord) -> Unit
) {
    var category by remember { mutableStateOf(initial.categoryEnum) }
    var amount by remember { mutableStateOf(if (initial.amount == 0.0) "" else initial.amount.toString().removeSuffix(".0")) }
    var date by remember { mutableStateOf(initial.expenseDate.ifBlank { DateUtils.todayIso() }) }
    var desc by remember { mutableStateOf(initial.description) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Record Expense" else "Edit Expense") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EnumDropdownField(label = "Category", selected = category, options = ExpenseCategory.entries, optionLabel = { it.label }, onSelected = { category = it }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                DatePickerField(label = "Date", isoDate = date, onDateSelected = { date = it })
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description *") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                if (err != null) Text(err ?: "", color = ExpenseRose, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    when {
                        amt <= 0.0 -> err = "Amount must be greater than zero"
                        desc.isBlank() -> err = "Description is required"
                        else -> onSave(initial.copy(category = category.name, amount = amt, expenseDate = date, description = desc.trim()))
                    }
                },
                modifier = Modifier.testTag("save_expense_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
