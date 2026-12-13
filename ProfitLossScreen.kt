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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.MoneyUtils
import com.example.export.ReportExportManager
import com.example.ui.components.AnimatedKpiCard
import com.example.ui.components.BarSeriesPoint
import com.example.ui.components.DualBarTrendChart
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.theme.Cyan500
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.Purple500
import com.example.ui.theme.Purple600
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.OfficeSnapshot

private enum class ProfitRange(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    ALL("All Time")
}

@Composable
fun ProfitLossScreen(snapshot: OfficeSnapshot) {
    val context = LocalContext.current
    val currency = snapshot.settings.currencySymbol
    var range by remember { mutableStateOf(ProfitRange.MONTHLY) }

    val daily = snapshot.summaryForDate(DateUtils.todayIso())
    val weekly = snapshot.summaryForLastDays(7)
    val monthly = snapshot.summaryForCurrentMonth()
    val allTime = snapshot.summaryAllTime()

    val selected = when (range) {
        ProfitRange.DAILY -> daily
        ProfitRange.WEEKLY -> weekly
        ProfitRange.MONTHLY -> monthly
        ProfitRange.ALL -> allTime
    }

    val chartPoints = remember(snapshot, range) {
        val dates = if (range == ProfitRange.WEEKLY || range == ProfitRange.DAILY) {
            DateUtils.lastNDaysIso(7)
        } else {
            DateUtils.lastNDaysIso(10)
        }
        dates.map { d ->
            val s = snapshot.summaryForDate(d)
            BarSeriesPoint(
                label = d.takeLast(2),
                primary = s.totalSales,
                secondary = s.totalExpenses + s.totalPurchases
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "Profit & Loss Reports",
                subtitle = "Live accounting breakdown across all modules",
                trailing = {
                    Button(
                        onClick = {
                            val file = ReportExportManager.generateProfitLossPdf(
                                context = context,
                                periodTitle = range.label,
                                business = snapshot.settings,
                                dailyProfit = daily.netProfit,
                                weeklyProfit = weekly.netProfit,
                                monthlyProfit = monthly.netProfit,
                                totalSales = selected.totalSales,
                                totalExpenses = selected.totalExpenses,
                                totalPurchases = selected.totalPurchases,
                                outstandingPayments = allTime.totalRemaining
                            )
                            ReportExportManager.shareFile(context, file, "application/pdf", "Export Profit & Loss PDF")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("export_pl_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF")
                    }
                }
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProfitRange.entries.forEach { r ->
                    FilterChip(
                        selected = range == r,
                        onClick = { range = r },
                        label = { Text(r.label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Profit horizon cards
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryMiniCard("Daily Profit", MoneyUtils.formatCompact(daily.netProfit, currency), if (daily.netProfit >= 0) ProfitGreen else ExpenseRose, Modifier.weight(1f))
                SummaryMiniCard("Weekly Profit", MoneyUtils.formatCompact(weekly.netProfit, currency), if (weekly.netProfit >= 0) Cyan500 else ExpenseRose, Modifier.weight(1f))
                SummaryMiniCard("Monthly Profit", MoneyUtils.formatCompact(monthly.netProfit, currency), if (monthly.netProfit >= 0) Purple500 else ExpenseRose, Modifier.weight(1f))
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnimatedKpiCard(
                    title = "${range.label} Income",
                    valueText = MoneyUtils.formatCompact(selected.totalSales, currency),
                    subtitle = "Received: ${MoneyUtils.formatCompact(selected.totalReceived, currency)}",
                    icon = Icons.Rounded.TrendingUp,
                    accentStart = Cyan500,
                    accentEnd = InfoBlue,
                    modifier = Modifier.weight(1f)
                )
                AnimatedKpiCard(
                    title = "${range.label} Expenses",
                    valueText = MoneyUtils.formatCompact(selected.totalExpenses, currency),
                    icon = Icons.Rounded.ReceiptLong,
                    accentStart = ExpenseRose,
                    accentEnd = WarningAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnimatedKpiCard(
                    title = "Total Purchases",
                    valueText = MoneyUtils.formatCompact(selected.totalPurchases, currency),
                    icon = Icons.Rounded.ShoppingCart,
                    accentStart = Purple600,
                    accentEnd = Purple500,
                    modifier = Modifier.weight(1f)
                )
                AnimatedKpiCard(
                    title = "Outstanding Due",
                    valueText = MoneyUtils.formatCompact(allTime.totalRemaining, currency),
                    subtitle = "Customer receivables",
                    icon = Icons.Rounded.AccountBalanceWallet,
                    accentStart = WarningAmber,
                    accentEnd = ExpenseRose,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Revenue vs Outflows Trend", style = MaterialTheme.typography.titleMedium)
                    DualBarTrendChart(
                        points = chartPoints,
                        primaryLabel = "Income",
                        secondaryLabel = "Expenses + Purchases",
                        primaryColor = ProfitGreen,
                        secondaryColor = ExpenseRose,
                        currency = currency
                    )
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${range.label} Statement Summary", style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider()
                    ReportKeyValRow("Gross Sales / Income", MoneyUtils.format(selected.totalSales, currency), Cyan500)
                    ReportKeyValRow("Cash/Bank Collected", MoneyUtils.format(selected.totalReceived, currency), ProfitGreen)
                    ReportKeyValRow("Pending Receivables", MoneyUtils.format(selected.totalRemaining, currency), WarningAmber)
                    ReportKeyValRow("Less: Office Expenses", "- ${MoneyUtils.format(selected.totalExpenses, currency)}", ExpenseRose)
                    ReportKeyValRow("Less: Material Purchases", "- ${MoneyUtils.format(selected.totalPurchases, currency)}", ExpenseRose)
                    HorizontalDivider()
                    val profitColor = if (selected.netProfit >= 0) ProfitGreen else ExpenseRose
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Net Profit / (Loss)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(
                            MoneyUtils.format(selected.netProfit, currency),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = profitColor
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
fun ReportKeyValRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = valueColor)
    }
}
