package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DateUtils
import com.example.data.MoneyUtils
import com.example.data.NavSection
import com.example.data.OrderStatus
import com.example.ui.components.AnimatedKpiCard
import com.example.ui.components.BarSeriesPoint
import com.example.ui.components.DonutBreakdownChart
import com.example.ui.components.DonutSlice
import com.example.ui.components.DualBarTrendChart
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Cyan500
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.Purple500
import com.example.ui.theme.Purple600
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.OfficeSnapshot

@Composable
fun DashboardScreen(
    snapshot: OfficeSnapshot,
    onNavigate: (NavSection) -> Unit
) {
    val today = DateUtils.todayIso()
    val todaySummary = snapshot.summaryForDate(today)
    val allSummary = snapshot.summaryAllTime()
    val currency = snapshot.settings.currencySymbol

    val last7Dates = DateUtils.lastNDaysIso(7)
    val trendPoints = last7Dates.map { d ->
        val s = snapshot.summaryForDate(d)
        BarSeriesPoint(
            label = DateUtils.shortDayLabel(d),
            primary = s.totalSales,
            secondary = s.totalExpenses + s.totalPurchases
        )
    }

    val pendingCount = snapshot.orders.count { it.orderStatusEnum == OrderStatus.PENDING }
    val inProgressCount = snapshot.orders.count { it.orderStatusEnum == OrderStatus.IN_PROGRESS }
    val completedCount = snapshot.orders.count { it.orderStatusEnum == OrderStatus.COMPLETED }
    val deliveredCount = snapshot.orders.count { it.orderStatusEnum == OrderStatus.DELIVERED }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Navy900)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_dashboard_banner_1797197560169),
                        contentDescription = "Master Printers dashboard banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Navy900.copy(alpha = 0.94f),
                                        Navy800.copy(alpha = 0.72f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusBadge(
                            label = "TODAY • ${DateUtils.displayDate(today)}",
                            color = Cyan400
                        )
                        Text(
                            text = snapshot.settings.businessName.ifBlank { "MASTER ADVERTISERS & PRINTERS" },
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 2
                        )
                        Text(
                            text = "Today's Net Profit: ${MoneyUtils.format(todaySummary.netProfit, currency)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (todaySummary.netProfit >= 0) Cyan400 else ExpenseRose
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Button(
                                onClick = { onNavigate(NavSection.DAILY_RECORDS) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Cyan500,
                                    contentColor = Navy900
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("dashboard_new_order_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New Order", fontWeight = FontWeight.Bold)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .clickable { onNavigate(NavSection.DAILY_CLOSING) }
                                    .testTag("dashboard_closing_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Summarize, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text("Daily Closing", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }

            // Low Stock / Out of Stock Alert Banner
            if (snapshot.totalAlertsCount > 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = WarningAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate(NavSection.INVENTORY) }
                            .testTag("dashboard_stock_alert")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = "Stock alert", tint = WarningAmber)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Inventory Alert: ${snapshot.outOfStockItems.size} Out of Stock, ${snapshot.lowStockItems.size} Low Stock",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap to inspect stock levels or move items to Things to Purchase",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 8 Animated KPI Cards Grid
            item {
                SectionHeaderRow(
                    title = "Live Business Metrics",
                    subtitle = "Today's activity paired with total office balances"
                )
            }

            item {
                val cards = listOf(
                    @Composable { mod: Modifier ->
                        AnimatedKpiCard(
                            title = "Today's Customers",
                            valueText = todaySummary.totalCustomers.toString(),
                            subtitle = "${snapshot.customers.size} total saved",
                            icon = Icons.Rounded.Groups,
                            accentStart = InfoBlue,
                            accentEnd = Cyan500,
                            modifier = mod,
                            onClick = { onNavigate(NavSection.CUSTOMERS) }
                        )
                    },
                    @Composable { mod: Modifier ->
                        AnimatedKpiCard(
                            title = "Today's Orders",
                            valueText = todaySummary.totalOrders.toString(),
                            subtitle = "${snapshot.orders.size} all-time",
                            icon = Icons.Rounded.ShoppingBag,
                            accentStart = Purple600,
                            accentEnd = Purple500,
                            modifier = mod,
                            onClick = { onNavigate(NavSection.SALES_ORDERS) }
                        )
                    },
                    @Composable { mod: Modifier ->
                        AnimatedKpiCard(
                            title = "Total Sales / Income",
                            valueText = MoneyUtils.formatCompact(todaySummary.totalSales, currency),
                            subtitle = "All: ${MoneyUtils.formatCompact(allSummary.totalSales, currency)}",
                            icon = Icons.Rounded.Payments,
                            accentStart = Cyan500,
                            accentEnd = InfoBlue,
                            modifier = mod,
                            onClick = { onNavigate(NavSection.SALES_ORDERS) }
                        )
                    },
                    @Composable { mod: Modifier ->
                        AnimatedKpiCard(
                            title = "Total Expenses",
                            valueText = MoneyUtils.formatCompact(todaySummary.totalExpenses, currency),
                            subtitle = "All: ${MoneyUtils.formatCompact(allSummary.totalExpenses, currency)}",
                            icon = Icons.Rounded.ReceiptLong,
                            accentStart = ExpenseRose,
                            accentEnd = Color(0xFFFB7185),
                            modifier = mod,
                            onClick = { onNavigate(NavSection.OFFICE_EXPENSES) }
                        )
                    },
                    @Composable { mod: Modifier ->
                        AnimatedKpiCard(
                            title = "Net Profit",
                            valueText = MoneyUtils.formatCompact(todaySummary.netProfit, currency),
                            subtitle = "All: ${MoneyUtils.formatCompact(allSummary.netProfit, currency)}",
                            icon = Icons.Rounded.TrendingUp,
                            accentStart = if (todaySummary.netProfit >= 0) ProfitGreen else ExpenseRose,
                            accentEnd = Cyan500,
                            modifier = mod,
                            onClick = { onNavigate(NavSection.PROFIT_LOSS) }
                        )
                    },
                    @Composable { mod: Modifier ->
                        AnimatedKpiCard(
                            title = "Pending Payments",
                            valueText = MoneyUtils.formatCompact(allSummary.totalRemaining, currency),
                            subtitle = "Today: ${MoneyUtils.formatCompact(todaySummary.totalRemaining, currency)}",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            accentStart = WarningAmber,
                            accentEnd = Color(0xFFFBBF24),
                            modifier = mod,
                            onClick = { onNavigate(NavSection.SALES_ORDERS) }
                        )
                    },
                    @Composable { mod: Modifier ->
                        AnimatedKpiCard(
                            title = "Completed Orders",
                            valueText = (completedCount + deliveredCount).toString(),
                            subtitle = "$deliveredCount delivered",
                            icon = Icons.Rounded.CheckCircle,
                            accentStart = ProfitGreen,
                            accentEnd = Color(0xFF34D399),
                            modifier = mod,
                            onClick = { onNavigate(NavSection.SALES_ORDERS) }
                        )
                    },
                    @Composable { mod: Modifier ->
                        AnimatedKpiCard(
                            title = "Pending Orders",
                            valueText = (pendingCount + inProgressCount).toString(),
                            subtitle = "$inProgressCount in progress",
                            icon = Icons.Rounded.HourglassTop,
                            accentStart = Purple500,
                            accentEnd = WarningAmber,
                            modifier = mod,
                            onClick = { onNavigate(NavSection.SALES_ORDERS) }
                        )
                    }
                )

                val columns = if (isWide) 4 else 2
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    cards.chunked(columns).forEach { rowCards ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowCards.forEach { card ->
                                card(Modifier.weight(1f))
                            }
                            repeat(columns - rowCards.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Interactive Charts
            item {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        GlassCard(modifier = Modifier.weight(1.3f)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("7-Day Sales vs Outflows", style = MaterialTheme.typography.titleMedium)
                                DualBarTrendChart(
                                    points = trendPoints,
                                    primaryLabel = "Sales",
                                    secondaryLabel = "Expenses + Purchases",
                                    currency = currency
                                )
                            }
                        }
                        GlassCard(modifier = Modifier.weight(1f)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Order Status Breakdown", style = MaterialTheme.typography.titleMedium)
                                DonutBreakdownChart(
                                    slices = listOf(
                                        DonutSlice("Pending", pendingCount.toFloat(), WarningAmber),
                                        DonutSlice("In Progress", inProgressCount.toFloat(), InfoBlue),
                                        DonutSlice("Completed", completedCount.toFloat(), ProfitGreen),
                                        DonutSlice("Delivered", deliveredCount.toFloat(), Purple500)
                                    ),
                                    centerLabel = "Orders",
                                    centerValue = snapshot.orders.size.toString()
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("7-Day Sales vs Outflows", style = MaterialTheme.typography.titleMedium)
                                DualBarTrendChart(
                                    points = trendPoints,
                                    primaryLabel = "Sales",
                                    secondaryLabel = "Expenses + Purchases",
                                    currency = currency
                                )
                            }
                        }
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Order Status Breakdown", style = MaterialTheme.typography.titleMedium)
                                DonutBreakdownChart(
                                    slices = listOf(
                                        DonutSlice("Pending", pendingCount.toFloat(), WarningAmber),
                                        DonutSlice("In Progress", inProgressCount.toFloat(), InfoBlue),
                                        DonutSlice("Completed", completedCount.toFloat(), ProfitGreen),
                                        DonutSlice("Delivered", deliveredCount.toFloat(), Purple500)
                                    ),
                                    centerLabel = "Orders",
                                    centerValue = snapshot.orders.size.toString()
                                )
                            }
                        }
                    }
                }
            }

            // Recent Orders Preview
            item {
                SectionHeaderRow(
                    title = "Recent Orders",
                    trailing = {
                        TextButton(onClick = { onNavigate(NavSection.SALES_ORDERS) }) {
                            Text("View All")
                        }
                    }
                )
            }

            if (snapshot.orders.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "No orders recorded yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "Record your first printing order in Daily Customer Records to activate live analytics.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(snapshot.orders.take(4).size) { idx ->
                    val o = snapshot.orders[idx]
                    val statusColor = when (o.orderStatusEnum) {
                        OrderStatus.PENDING -> WarningAmber
                        OrderStatus.IN_PROGRESS -> InfoBlue
                        OrderStatus.COMPLETED -> ProfitGreen
                        OrderStatus.DELIVERED -> Purple500
                    }
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate(NavSection.SALES_ORDERS) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    o.customerName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${o.workDetails} • ${DateUtils.displayDate(o.orderDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    MoneyUtils.format(o.totalAmount, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                StatusBadge(o.orderStatusEnum.label, statusColor)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
