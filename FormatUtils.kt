package com.example.data

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object DateUtils {
    private fun formatter() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun displayFormatter() = SimpleDateFormat("dd MMM yyyy", Locale.US)
    private fun shortDayFormatter() = SimpleDateFormat("EEE", Locale.US)

    fun todayIso(): String = formatter().format(Date())

    fun formatDateFromMillis(millis: Long): String = formatter().format(Date(millis))

    fun displayDate(iso: String): String {
        if (iso.isBlank()) return "—"
        return runCatching {
            val d = formatter().parse(iso) ?: return iso
            displayFormatter().format(d)
        }.getOrDefault(iso)
    }

    fun shortDayLabel(iso: String): String {
        return runCatching {
            val d = formatter().parse(iso) ?: return iso.takeLast(2)
            shortDayFormatter().format(d)
        }.getOrDefault(iso.takeLast(2))
    }

    fun daysAgoIso(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return formatter().format(cal.time)
    }

    fun lastNDaysIso(days: Int): List<String> =
        (days - 1 downTo 0).map { daysAgoIso(it) }

    fun currentMonthPrefix(): String = todayIso().take(7) // YYYY-MM

    fun isWithinLastDays(isoDate: String, days: Int): Boolean {
        if (isoDate.length != 10) return false
        val cutoff = daysAgoIso(days - 1)
        val today = todayIso()
        return isoDate in cutoff..today
    }

    fun isInCurrentMonth(isoDate: String): Boolean =
        isoDate.startsWith(currentMonthPrefix())

    fun isValidIsoDate(isoDate: String): Boolean =
        Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(isoDate)
}

object MoneyUtils {
    fun format(amount: Double, currency: String = "PKR"): String {
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = if (abs(amount - amount.toLong()) < 0.005) 0 else 2
        }
        val sign = if (amount < 0) "-" else ""
        return "$sign$currency ${nf.format(abs(amount))}"
    }

    fun formatCompact(amount: Double, currency: String = "PKR"): String {
        val sign = if (amount < 0) "-" else ""
        val a = abs(amount)
        val body = when {
            a >= 1_000_000 -> String.format(Locale.US, "%.1fM", a / 1_000_000.0)
            a >= 1_000 -> String.format(Locale.US, "%.1fK", a / 1_000.0)
            else -> String.format(Locale.US, "%.0f", a)
        }
        return "$sign$currency $body"
    }

    fun formatQty(qty: Double, unit: String = ""): String {
        val qStr = if (abs(qty - qty.toLong()) < 0.001) qty.toLong().toString()
        else String.format(Locale.US, "%.2f", qty)
        return if (unit.isBlank()) qStr else "$qStr $unit"
    }
}
