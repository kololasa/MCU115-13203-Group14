package com.example.accountingprogram.util

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {

    private val integerFormat = DecimalFormat("#,##0")
    private val decimalFormat = DecimalFormat("#,##0.##")

    /**
     * Formats cents into "$1,250" or "$12.5" (with optional leading sign).
     */
    fun formatCurrency(cents: Long, showPlusSign: Boolean = false): String {
        val isNegative = cents < 0L
        val absCents = abs(cents)
        val amountStr = formatAmountNumber(absCents)
        return when {
            isNegative -> "-$$amountStr"
            showPlusSign && absCents > 0L -> "+$$amountStr"
            else -> "$$amountStr"
        }
    }

    /**
     * Formats non-negative cents into plain number string like "1,250" or "12.5".
     */
    fun formatAmountNumber(absCents: Long): String {
        val whole = absCents / 100L
        val remainder = absCents % 100L
        return if (remainder == 0L) {
            integerFormat.format(whole)
        } else {
            decimalFormat.format(absCents / 100.0)
        }
    }

    /**
     * Formats cents into plain editable string without commas, e.g. "1250" or "12.5".
     */
    fun formatEditableAmount(cents: Long): String {
        val sign = if (cents < 0L) "-" else ""
        val absCents = abs(cents)
        val whole = absCents / 100L
        val remainder = absCents % 100L
        return if (remainder == 0L) {
            "$sign$whole"
        } else {
            val formattedDecimal = String.format(Locale.US, "%02d", remainder).trimEnd('0')
            "$sign$whole.$formattedDecimal"
        }
    }

    /**
     * Parses a user-entered signed or unsigned decimal string into cents. Returns null if invalid.
     */
    fun parseCurrencyToCents(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == "." || cleaned == "-.") return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (!parsed.isFinite()) return null
        return Math.round(parsed * 100.0)
    }

    fun formatYearMonth(year: Int, monthOneBased: Int): String {
        return "${year}年 ${monthOneBased}月"
    }

    fun formatDateShort(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("MM/dd (E)", Locale.TRADITIONAL_CHINESE)
        return sdf.format(Date(timestampMillis))
    }

    fun formatDayGroupKey(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(timestampMillis))
    }

    fun formatDayHeader(timestampMillis: Long): String {
        val datePart = SimpleDateFormat("M月d日", Locale.TRADITIONAL_CHINESE).format(Date(timestampMillis))
        val todayKey = formatDayGroupKey(System.currentTimeMillis())
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayKey = formatDayGroupKey(yesterdayCal.timeInMillis)
        val targetKey = formatDayGroupKey(timestampMillis)

        return when (targetKey) {
            todayKey -> "$datePart 今天"
            yesterdayKey -> "$datePart 昨天"
            else -> {
                val week = SimpleDateFormat("E", Locale.TRADITIONAL_CHINESE).format(Date(timestampMillis))
                "$datePart $week"
            }
        }
    }

    fun formatDateChipLabel(timestampMillis: Long): String {
        val datePart = SimpleDateFormat("M月d日 (E)", Locale.TRADITIONAL_CHINESE).format(Date(timestampMillis))
        val todayKey = formatDayGroupKey(System.currentTimeMillis())
        return if (formatDayGroupKey(timestampMillis) == todayKey) {
            "今天 $datePart"
        } else {
            datePart
        }
    }

    fun formatDateFull(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy/MM/dd (E)", Locale.TRADITIONAL_CHINESE)
        return sdf.format(Date(timestampMillis))
    }

    fun formatPercent(fraction: Float): String {
        val pct = fraction * 100f
        return if (pct < 0.1f && pct > 0f) "<0.1%" else String.format(Locale.US, "%.1f%%", pct)
    }

    /**
     * Returns [startInclusiveMillis, endExclusiveMillis) for the given 1-based month.
     */
    fun monthRangeMillis(year: Int, monthOneBased: Int): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthOneBased - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }
}
