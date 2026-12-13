package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DailyClosingRecord
import com.example.data.DateUtils
import com.example.data.MoneyUtils
import com.example.export.ReportExportManager
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Cyan500
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.Purple600
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.OfficeSnapshot

@Composable
fun DailyClosingScreen(
    snapshot: OfficeSnapshot,
    onSaveClosing: (DailyClosingRecord) -> Unit,
    onDeleteClosing: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = snapshot.settings.currencySymbol
    var selectedDate by remember { mutableStateOf(DateUtils.todayIso()) }
    var closingNotes by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<DailyClosingRecord?>(null) }

    val summary = snapshot.summaryForDate(selectedDate)
    val lowStock = snapshot.lowStockItems
    val outStock = snapshot.outOfStockItems
    val neededItems = snapshot.activePurchaseRequests

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "Daily Closing Report",
                subtitle = "End-of-day financial reconciliation & stock checklist"
            )
        }

        item {
            DatePickerField(
                label = "Closing Date",
                isoDate = selectedDate,
                onDateSelected = { selectedDate = it },
                testTag = "closing_date_picker"
            )
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Day Summary • ${DateUtils.displayDate(selectedDate)}", style = MaterialTheme.typography.titleMedium)
                        StatusBadge(
                            if (summary.netProfit >= 0) "Profit" else "Loss",
                            if (summary.netProfit >= 0) ProfitGreen else ExpenseRose
                        )
                    }
                    HorizontalDivider()
                    ReportKeyValRow("Total Customers Today", summary.totalCustomers.toString())
                    ReportKeyValRow("Total Orders Today", summary.totalOrders.toString())
                    ReportKeyValRow("Total Sales", MoneyUtils.format(summary.totalSales, currency), Cyan500)
                    ReportKeyValRow("Total Money Received", MoneyUtils.format(summary.totalReceived, currency), ProfitGreen)
                    ReportKeyValRow("Total Remaining Payments", MoneyUtils.format(summary.totalRemaining, currency), WarningAmber)
                    ReportKeyValRow("Total Expenses", MoneyUtils.format(summary.totalExpenses, currency), ExpenseRose)
                    ReportKeyValRow("Total Purchases", MoneyUtils.format(summary.totalPurchases, currency), Purple600)
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Today's Net Profit", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(
                            MoneyUtils.format(summary.netProfit, currency),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (summary.netProfit >= 0) ProfitGreen else ExpenseRose
                        )
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Items Running Out (${outStock.size + lowStock.size})", style = MaterialTheme.typography.titleMedium)
                    if (outStock.isEmpty() && lowStock.isEmpty()) {
                        Text("All inventory items are comfortably stocked.", style = MaterialTheme.typography.bodySmall, color = ProfitGreen)
                    } else {
                        outStock.forEach { i ->
                            ReportKeyValRow("OUT • ${i.productName}", "0 ${i.unit}", ExpenseRose)
                        }
                        lowStock.forEach { i ->
                            ReportKeyValRow("LOW • ${i.productName}", MoneyUtils.formatQty(i.availableStock, i.unit), WarningAmber)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Items That Need Purchasing (${neededItems.size})", style = MaterialTheme.typography.titleMedium)
                    if (neededItems.isEmpty()) {
                        Text("No pending purchase requests.", style = MaterialTheme.typography.bodySmall, color = ProfitGreen)
                    } else {
                        neededItems.forEach { r ->
                            ReportKeyValRow("${r.itemName} (${r.priorityEnum.label})", MoneyUtils.formatQty(r.requiredQuantity, r.unit), WarningAmber)
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = closingNotes,
                onValueChange = { closingNotes = it },
                label = { Text("Closing Notes / Cash Drawer Verification") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        onSaveClosing(
                            DailyClosingRecord(
                                closingDate = selectedDate,
                                totalCustomers = summary.totalCustomers.toLong(),
                                totalOrders = summary.totalOrders.toLong(),
                                totalSales = summary.totalSales,
                                totalReceived = summary.totalReceived,
                                totalRemaining = summary.totalRemaining,
                                totalExpenses = summary.totalExpenses,
                                totalPurchases = summary.totalPurchases,
                                netProfit = summary.netProfit,
                                lowStockCount = lowStock.size.toLong(),
                                outOfStockCount = outStock.size.toLong(),
                                pendingPurchaseCount = neededItems.size.toLong(),
                                notes = closingNotes.trim()
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_daily_closing_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Save Daily Closing Report")
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            val file = ReportExportManager.generateDailyClosingPdf(
                                context, selectedDate, snapshot.settings, summary, lowStock, outStock, neededItems, closingNotes
                            )
                            ReportExportManager.printPdfFile(context, file, "Daily Closing $selectedDate")
                        },
                        modifier = Modifier.weight(1f).testTag("print_daily_closing_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Print")
                    }
                    Button(
                        onClick = {
                            val file = ReportExportManager.generateDailyClosingPdf(
                                context, selectedDate, snapshot.settings, summary, lowStock, outStock, neededItems, closingNotes
                            )
                            ReportExportManager.shareFile(context, file, "application/pdf", "Share Daily Closing PDF")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Cyan500, contentColor = Color.White),
                        modifier = Modifier.weight(1f).testTag("share_daily_closing_pdf_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export PDF")
                    }
                }
            }
        }

        if (snapshot.dailyClosings.isNotEmpty()) {
            item {
                SectionHeaderRow(title = "Saved Closing History", subtitle = "${snapshot.dailyClosings.size} archived report(s)")
            }
            items(snapshot.dailyClosings, key = { it.id }) { rec ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(DateUtils.displayDate(rec.closingDate), style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${rec.totalCustomers} customers • ${rec.totalOrders} orders • Received ${MoneyUtils.formatCompact(rec.totalReceived, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            MoneyUtils.formatCompact(rec.netProfit, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (rec.netProfit >= 0) ProfitGreen else ExpenseRose
                        )
                        IconButton(onClick = { deleting = rec }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete Closing Report", tint = ExpenseRose)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    deleting?.let { rec ->
        ConfirmDeleteDialog(
            title = "Delete Closing Report",
            message = "Delete saved report for ${DateUtils.displayDate(rec.closingDate)}?",
            onConfirm = { onDeleteClosing(rec.id); deleting = null },
            onDismiss = { deleting = null }
        )
    }
}
