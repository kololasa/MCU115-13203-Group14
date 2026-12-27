package com.example.accountingprogram.util

import java.util.Calendar
import java.util.Locale

data class InvoicePeriod(
    val year: Int,
    val startMonth: Int // 1, 3, 5, 7, 9, 11
) {
    val endMonth: Int get() = startMonth + 1
    val key: String get() = "${year}_${startMonth}_${endMonth}"
    val displayLabel: String get() = "${year}年 ${startMonth}–${endMonth}月"

    fun previous(): InvoicePeriod =
        if (startMonth <= 1) InvoicePeriod(year - 1, 11) else InvoicePeriod(year, startMonth - 2)

    fun next(): InvoicePeriod =
        if (startMonth >= 11) InvoicePeriod(year + 1, 1) else InvoicePeriod(year, startMonth + 2)

    fun containsTimestamp(timestampMillis: Long): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        return y == year && (m == startMonth || m == endMonth)
    }

    companion object {
        fun fromTimestamp(timestampMillis: Long = System.currentTimeMillis()): InvoicePeriod {
            val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            val oddStart = if (month % 2 == 0) month - 1 else month
            return InvoicePeriod(year, oddStart)
        }
    }
}

enum class InvoicePrizeTier(val label: String, val prizeNtd: Int) {
    SPECIAL("特別獎", 10_000_000),
    GRAND("特獎", 2_000_000),
    FIRST("頭獎", 200_000),
    SECOND("二獎", 40_000),
    THIRD("三獎", 10_000),
    FOURTH("四獎", 4_000),
    FIFTH("五獎", 1_000),
    SIXTH("六獎", 200)
}

data class InvoiceWinningNumbers(
    val specialPrize: String = "",
    val grandPrize: String = "",
    val firstPrizes: List<String> = emptyList(),
    val extraSixPrizes: List<String> = emptyList()
) {
    fun hasAnyValidNumber(): Boolean =
        specialPrize.length == 8 ||
            grandPrize.length == 8 ||
            firstPrizes.any { it.length == 8 } ||
            extraSixPrizes.any { it.length == 3 }
}

object TaiwanInvoiceMatcher {

    private val fullPattern = Regex("^[A-Z]{2}[0-9]{8}$")
    private val digitsOnlyPattern = Regex("^[0-9]{8}$")

    /**
     * Normalizes user-entered Taiwan Uniform Invoice numbers:
     * - "ab12345678" / "AB-12345678" / "AB 12345678" -> "AB-12345678"
     * - "12345678" -> "12345678"
     * Returns null if format is invalid.
     */
    fun normalize(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val compact = raw.trim()
            .uppercase(Locale.US)
            .replace("-", "")
            .replace(" ", "")
        return when {
            fullPattern.matches(compact) -> "${compact.substring(0, 2)}-${compact.substring(2)}"
            digitsOnlyPattern.matches(compact) -> compact
            else -> null
        }
    }

    /**
     * Extracts the 8 numeric digits from a valid invoice string, or null if invalid.
     */
    fun extractEightDigits(invoiceNumber: String?): String? {
        val normalized = normalize(invoiceNumber) ?: return null
        val digits = normalized.filter { it.isDigit() }
        return digits.takeIf { it.length == 8 }
    }

    /**
     * Matches a single invoice against Taiwan Ministry of Finance rules and returns the
     * highest qualifying prize tier, or null if not a winner.
     */
    fun matchInvoice(
        invoiceNumber: String?,
        winning: InvoiceWinningNumbers
    ): InvoicePrizeTier? {
        val digits = extractEightDigits(invoiceNumber) ?: return null
        var best: InvoicePrizeTier? = null

        fun consider(tier: InvoicePrizeTier) {
            if (best == null || tier.prizeNtd > best!!.prizeNtd) {
                best = tier
            }
        }

        val cleanSpecial = winning.specialPrize.filter { it.isDigit() }
        if (cleanSpecial.length == 8 && digits == cleanSpecial) {
            consider(InvoicePrizeTier.SPECIAL)
        }

        val cleanGrand = winning.grandPrize.filter { it.isDigit() }
        if (cleanGrand.length == 8 && digits == cleanGrand) {
            consider(InvoicePrizeTier.GRAND)
        }

        for (rawFirst in winning.firstPrizes) {
            val first = rawFirst.filter { it.isDigit() }
            if (first.length != 8) continue
            val matchedTier = when {
                digits == first -> InvoicePrizeTier.FIRST
                digits.takeLast(7) == first.takeLast(7) -> InvoicePrizeTier.SECOND
                digits.takeLast(6) == first.takeLast(6) -> InvoicePrizeTier.THIRD
                digits.takeLast(5) == first.takeLast(5) -> InvoicePrizeTier.FOURTH
                digits.takeLast(4) == first.takeLast(4) -> InvoicePrizeTier.FIFTH
                digits.takeLast(3) == first.takeLast(3) -> InvoicePrizeTier.SIXTH
                else -> null
            }
            if (matchedTier != null) consider(matchedTier)
        }

        for (rawExtra in winning.extraSixPrizes) {
            val extra = rawExtra.filter { it.isDigit() }
            if (extra.length == 3 && digits.takeLast(3) == extra) {
                consider(InvoicePrizeTier.SIXTH)
            }
        }

        return best
    }
}
