package com.example.domain

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object MessDateUtils {

    private fun isoFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    private fun displayFormat() = SimpleDateFormat("dd MMM yyyy", Locale.US)
    private fun monthDisplayFormat() = SimpleDateFormat("MMMM yyyy", Locale.US)
    private fun timestampFormat() = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)

    fun todayIso(): String = isoFormat().format(Date())

    fun currentMonthPrefix(): String = todayIso().substring(0, 7)

    fun parseIso(isoDate: String): Calendar? {
        return try {
            val date = isoFormat().parse(isoDate) ?: return null
            GregorianCalendar().apply { time = date }
        } catch (_: Exception) {
            null
        }
    }

    fun addDays(isoDate: String, days: Int): String {
        val cal = parseIso(isoDate) ?: GregorianCalendar()
        cal.add(Calendar.DAY_OF_MONTH, days)
        return isoFormat().format(cal.time)
    }

    fun addMonths(yearMonth: String, months: Int): String {
        val cal = parseIso("$yearMonth-01") ?: GregorianCalendar()
        cal.add(Calendar.MONTH, months)
        return isoFormat().format(cal.time).substring(0, 7)
    }

    fun weekRange(anchorIso: String = todayIso()): Pair<String, String> {
        val cal = parseIso(anchorIso) ?: GregorianCalendar()
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        // Week starting Monday
        val diffToMonday = if (dayOfWeek == Calendar.SUNDAY) -6 else Calendar.MONDAY - dayOfWeek
        cal.add(Calendar.DAY_OF_MONTH, diffToMonday)
        val start = isoFormat().format(cal.time)
        cal.add(Calendar.DAY_OF_MONTH, 6)
        val end = isoFormat().format(cal.time)
        return start to end
    }

    fun monthRange(yearMonth: String = currentMonthPrefix()): Pair<String, String> {
        val cal = parseIso("$yearMonth-01") ?: GregorianCalendar()
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val start = "$yearMonth-01"
        val end = "$yearMonth-${maxDay.toString().padStart(2, '0')}"
        return start to end
    }

    fun daysInMonth(yearMonth: String): List<String> {
        val cal = parseIso("$yearMonth-01") ?: return emptyList()
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return (1..maxDay).map { day -> "$yearMonth-${day.toString().padStart(2, '0')}" }
    }

    /**
     * Returns 0 for Sunday, 1 for Monday, ..., 6 for Saturday.
     */
    fun firstDayOfMonthOffset(yearMonth: String): Int {
        val cal = parseIso("$yearMonth-01") ?: return 0
        return cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    }

    fun formatDisplayDate(isoDate: String): String {
        val cal = parseIso(isoDate) ?: return isoDate
        return displayFormat().format(cal.time)
    }

    fun formatMonthLabel(yearMonth: String): String {
        val cal = parseIso("$yearMonth-01") ?: return yearMonth
        return monthDisplayFormat().format(cal.time)
    }

    fun formatTimestamp(millis: Long): String {
        return timestampFormat().format(Date(millis))
    }

    fun millisToIsoDate(millis: Long): String {
        return isoFormat().format(Date(millis))
    }

    fun isWithinRange(date: String, startDate: String?, endDate: String?): Boolean {
        if (startDate != null && date < startDate) return false
        if (endDate != null && date > endDate) return false
        return true
    }

    fun formatTaka(amount: Double): String {
        val isNegative = amount < -0.004
        val absVal = abs(amount)
        val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"))
        val rounded = (absVal * 100.0).roundToLong() / 100.0
        val hasFraction = abs(rounded - rounded.roundToLong()) >= 0.005
        formatter.minimumFractionDigits = if (hasFraction) 2 else 0
        formatter.maximumFractionDigits = if (hasFraction) 2 else 0
        val formatted = formatter.format(rounded)
        return if (isNegative) "-৳$formatted" else "৳$formatted"
    }

    fun formatCompactAmount(amount: Double): String {
        val rounded = (amount * 100.0).roundToLong() / 100.0
        return if (abs(rounded - rounded.roundToLong()) < 0.005) {
            rounded.roundToLong().toString()
        } else {
            String.format(Locale.US, "%.2f", rounded)
        }
    }
}
