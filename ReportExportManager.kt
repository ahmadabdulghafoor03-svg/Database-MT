package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.BusinessSettings
import com.example.data.CustomerSummary
import com.example.data.DateUtils
import com.example.data.ExpenseRecord
import com.example.data.FinancialSummary
import com.example.data.InventoryItem
import com.example.data.MoneyUtils
import com.example.data.OrderRecord
import com.example.data.PurchaseRecord
import com.example.data.PurchaseRequestItem
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ReportExportManager {
    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun printPdfFile(context: Context, file: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun generateSimpleReportPdf(
        context: Context,
        fileName: String,
        business: BusinessSettings,
        reportTitle: String,
        subtitle: String,
        sections: List<Pair<String, List<Pair<String, String>>>>,
        footerLines: List<String> = emptyList()
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595 // A4
        val pageHeight = 842
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val navyPaint = Paint().apply { color = Color.parseColor("#0B1437") }
        val accentPaint = Paint().apply { color = Color.parseColor("#06B6D4") }
        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 10f
        }
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1f
        }

        fun drawHeader(c: Canvas) {
            c.drawRect(0f, 0f, pageWidth.toFloat(), 86f, navyPaint)
            c.drawRect(0f, 82f, pageWidth.toFloat(), 86f, accentPaint)
            c.drawText(business.businessName.ifBlank { "MASTER ADVERTISERS & PRINTERS" }, 32f, 36f, headerTitlePaint)
            c.drawText("$reportTitle  •  $subtitle", 32f, 56f, headerSubPaint)
            val contact = listOf(business.phone, business.address).filter { it.isNotBlank() }.joinToString("  |  ")
            if (contact.isNotBlank()) c.drawText(contact, 32f, 72f, headerSubPaint)
        }

        drawHeader(canvas)
        var y = 114f

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 48f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                drawHeader(canvas)
                y = 114f
            }
        }

        sections.forEach { (title, rows) ->
            ensureSpace(44f)
            canvas.drawText(title.uppercase(), 32f, y, sectionTitlePaint)
            y += 6f
            canvas.drawLine(32f, y, pageWidth - 32f, y, accentPaint)
            y += 18f

            rows.forEach { (k, v) ->
                ensureSpace(20f)
                canvas.drawText(k.take(64), 36f, y, labelPaint)
                canvas.drawText(v.take(36), pageWidth - 36f, y, valuePaint)
                y += 5f
                canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
                y += 14f
            }
            y += 12f
        }

        if (footerLines.isNotEmpty()) {
            ensureSpace(footerLines.size * 16f + 24f)
            footerLines.forEach { line ->
                canvas.drawText(line, 32f, y, labelPaint)
                y += 14f
            }
        }

        val pageNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "Generated by Master Printers  •  ${DateUtils.todayIso()}  •  Page $pageNum",
            pageWidth / 2f,
            pageHeight - 20f,
            pageNumPaint
        )

        doc.finishPage(page)
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateDailyClosingPdf(
        context: Context,
        dateIso: String,
        business: BusinessSettings,
        summary: FinancialSummary,
        lowStock: List<InventoryItem>,
        outOfStock: List<InventoryItem>,
        neededItems: List<PurchaseRequestItem>,
        notes: String
    ): File {
        val c = business.currencySymbol
        val sections = mutableListOf<Pair<String, List<Pair<String, String>>>>()
        sections.add(
            "Financial & Activity Summary" to listOf(
                "Total Customers Today" to summary.totalCustomers.toString(),
                "Total Orders Today" to summary.totalOrders.toString(),
                "Completed / Delivered Orders" to summary.completedOrders.toString(),
                "Pending / In-Progress Orders" to summary.pendingOrders.toString(),
                "Total Sales / Income" to MoneyUtils.format(summary.totalSales, c),
                "Total Money Received" to MoneyUtils.format(summary.totalReceived, c),
                "Total Remaining Payments" to MoneyUtils.format(summary.totalRemaining, c),
                "Total Office Expenses" to MoneyUtils.format(summary.totalExpenses, c),
                "Total Office Purchases" to MoneyUtils.format(summary.totalPurchases, c),
                "Today's Net Profit" to MoneyUtils.format(summary.netProfit, c)
            )
        )
        val stockRows = mutableListOf<Pair<String, String>>()
        outOfStock.forEach { stockRows.add("OUT: ${it.productName}" to "0 ${it.unit} (Min ${it.minStockLevel})") }
        lowStock.forEach { stockRows.add("LOW: ${it.productName}" to MoneyUtils.formatQty(it.availableStock, it.unit)) }
        if (stockRows.isEmpty()) stockRows.add("All inventory levels healthy" to "OK")
        sections.add("Items Running Out / Low Stock" to stockRows)

        val needRows = if (neededItems.isEmpty()) {
            listOf("No pending items to purchase" to "OK")
        } else {
            neededItems.map {
                "${it.itemName} (${it.priorityEnum.label})" to "${MoneyUtils.formatQty(it.requiredQuantity, it.unit)} • Est ${MoneyUtils.format(it.estimatedPrice * it.requiredQuantity, c)}"
            }
        }
        sections.add("Items That Need Purchasing" to needRows)

        val footer = if (notes.isNotBlank()) listOf("Closing Notes: $notes") else emptyList()
        return generateSimpleReportPdf(
            context = context,
            fileName = "Daily_Closing_$dateIso.pdf",
            business = business,
            reportTitle = "Daily Closing Report",
            subtitle = DateUtils.displayDate(dateIso),
            sections = sections,
            footerLines = footer
        )
    }

    fun generateProfitLossPdf(
        context: Context,
        periodTitle: String,
        business: BusinessSettings,
        dailyProfit: Double,
        weeklyProfit: Double,
        monthlyProfit: Double,
        totalSales: Double,
        totalExpenses: Double,
        totalPurchases: Double,
        outstandingPayments: Double
    ): File {
        val c = business.currencySymbol
        return generateSimpleReportPdf(
            context = context,
            fileName = "Profit_Loss_${DateUtils.todayIso()}.pdf",
            business = business,
            reportTitle = "Profit & Loss Statement",
            subtitle = periodTitle,
            sections = listOf(
                "Profit Overview" to listOf(
                    "Daily Net Profit" to MoneyUtils.format(dailyProfit, c),
                    "Weekly Net Profit (7 Days)" to MoneyUtils.format(weeklyProfit, c),
                    "Monthly Net Profit" to MoneyUtils.format(monthlyProfit, c)
                ),
                "Selected Period Breakdown ($periodTitle)" to listOf(
                    "Total Sales / Income" to MoneyUtils.format(totalSales, c),
                    "Total Office Expenses" to MoneyUtils.format(totalExpenses, c),
                    "Total Material Purchases" to MoneyUtils.format(totalPurchases, c),
                    "Net Profit / Loss" to MoneyUtils.format(totalSales - totalExpenses - totalPurchases, c),
                    "Outstanding Customer Receivables" to MoneyUtils.format(outstandingPayments, c)
                )
            )
        )
    }

    fun generateOrderReceiptPdf(
        context: Context,
        order: OrderRecord,
        business: BusinessSettings
    ): File {
        val c = business.currencySymbol
        return generateSimpleReportPdf(
            context = context,
            fileName = "Order_${order.orderDate}_${order.customerName.replace(" ", "_").take(18)}.pdf",
            business = business,
            reportTitle = "Customer Order Invoice",
            subtitle = DateUtils.displayDate(order.orderDate),
            sections = listOf(
                "Customer Details" to listOf(
                    "Customer Name" to order.customerName,
                    "Phone Number" to order.customerPhone.ifBlank { "—" },
                    "Order Status" to order.orderStatusEnum.label,
                    "Payment Method" to order.paymentMethodEnum.label
                ),
                "Printing & Billing Details" to listOf(
                    "Work Details" to order.workDetails,
                    "Quantity" to MoneyUtils.formatQty(order.quantity, order.unit),
                    "Total Order Amount" to MoneyUtils.format(order.totalAmount, c),
                    "Amount Received" to MoneyUtils.format(order.amountReceived, c),
                    "Remaining Balance" to MoneyUtils.format(order.remainingBalance, c)
                )
            ),
            footerLines = if (order.notes.isNotBlank()) listOf("Notes: ${order.notes}") else emptyList()
        )
    }

    private fun csvCell(v: String): String {
        val escaped = v.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun writeCsvFile(context: Context, fileName: String, headers: List<String>, rows: List<List<String>>): File {
        val outFile = File(exportsDir(context), fileName)
        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel opens Unicode cleanly
        sb.append('\uFEFF')
        sb.appendLine(headers.joinToString(",") { csvCell(it) })
        rows.forEach { r -> sb.appendLine(r.joinToString(",") { csvCell(it) }) }
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }

    fun exportOrdersCsv(context: Context, orders: List<OrderRecord>): File =
        writeCsvFile(
            context,
            "Orders_${DateUtils.todayIso()}.csv",
            listOf("Date", "Customer", "Phone", "Work Details", "Quantity", "Unit", "Total", "Received", "Balance", "Payment", "Status", "Notes"),
            orders.map {
                listOf(
                    it.orderDate, it.customerName, it.customerPhone, it.workDetails,
                    it.quantity.toString(), it.unit, it.totalAmount.toString(),
                    it.amountReceived.toString(), it.remainingBalance.toString(),
                    it.paymentMethodEnum.label, it.orderStatusEnum.label, it.notes
                )
            }
        )

    fun exportExpensesCsv(context: Context, expenses: List<ExpenseRecord>): File =
        writeCsvFile(
            context,
            "Expenses_${DateUtils.todayIso()}.csv",
            listOf("Date", "Category", "Amount", "Description"),
            expenses.map { listOf(it.expenseDate, it.categoryEnum.label, it.amount.toString(), it.description) }
        )

    fun exportPurchasesCsv(context: Context, purchases: List<PurchaseRecord>): File =
        writeCsvFile(
            context,
            "Purchases_${DateUtils.todayIso()}.csv",
            listOf("Date", "Product", "Category", "Qty", "Unit Price", "Total", "Supplier", "Status", "Notes"),
            purchases.map {
                listOf(
                    it.purchaseDate, it.productName, it.categoryEnum.label,
                    it.quantity.toString(), it.unitPrice.toString(), it.totalAmount.toString(),
                    it.supplierName, it.paymentStatusEnum.label, it.notes
                )
            }
        )

    fun exportInventoryCsv(context: Context, items: List<InventoryItem>): File =
        writeCsvFile(
            context,
            "Inventory_${DateUtils.todayIso()}.csv",
            listOf("Product", "Category", "Available", "Min Level", "Unit", "Status", "Price", "Supplier", "Last Purchase"),
            items.map {
                listOf(
                    it.productName, it.categoryEnum.label, it.availableStock.toString(),
                    it.minStockLevel.toString(), it.unit, it.stockLevel.label,
                    it.purchasePrice.toString(), it.supplierName, it.lastPurchaseDate
                )
            }
        )

    fun exportCustomersCsv(context: Context, customers: List<CustomerSummary>): File =
        writeCsvFile(
            context,
            "Customers_${DateUtils.todayIso()}.csv",
            listOf("Name", "Phone", "Email", "Total Orders", "Total Spent", "Pending Balance", "Address"),
            customers.map {
                listOf(
                    it.customer.name, it.customer.phone, it.customer.email,
                    it.totalOrders.toString(), it.totalSpent.toString(),
                    it.pendingPayments.toString(), it.customer.address
                )
            }
        )

    fun writeBackupJsonFile(context: Context, json: String): File {
        val outFile = File(exportsDir(context), "MasterPrinters_Backup_${DateUtils.todayIso()}.json")
        outFile.writeText(json, Charsets.UTF_8)
        return outFile
    }
}
