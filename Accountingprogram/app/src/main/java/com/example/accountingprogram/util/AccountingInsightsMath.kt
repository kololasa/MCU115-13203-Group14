package com.example.accountingprogram.util

import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.data.RecurringFrequency
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.data.TransactionWithDetails
import java.util.Calendar
import kotlin.math.max
import kotlin.math.roundToLong

data class DayCalendarSummary(
    val dayOfMonth: Int,
    val incomeCents: Long = 0L,
    val expenseCents: Long = 0L,
    val transactionCount: Int = 0
)

enum class BudgetPacingStatus {
    NONE,
    ON_TRACK,
    CAUTION,
    OVER_BUDGET
}

data class BudgetPacingInfo(
    val status: BudgetPacingStatus = BudgetPacingStatus.NONE,
    val spentRatio: Float = 0f,
    val elapsedMonthRatio: Float = 0f,
    val remainingCents: Long = 0L,
    val recommendedDailyCents: Long = 0L,
    val remainingDays: Int = 0,
    val summaryText: String = ""
)

data class MonthlyTrendPoint(
    val year: Int,
    val month: Int,
    val incomeCents: Long,
    val expenseCents: Long
) {
    val netCents: Long get() = incomeCents - expenseCents
    val savingsRate: Float
        get() = if (incomeCents > 0L) (netCents.toFloat() / incomeCents.toFloat()).coerceIn(-1f, 1f) else 0f
    val shortLabel: String get() = "${month}月"
}

data class AssetsOverview(
    val totalAssetsCents: Long = 0L,
    val totalLiabilitiesCents: Long = 0L,
    val netWorthCents: Long = 0L
)

object RecurringScheduleMath {

    /**
     * Computes the initial nextDueMillis >= today's start-of-day (at 09:00) for a new rule.
     */
    fun computeInitialNextDueMillis(
        frequency: RecurringFrequency,
        dayOfPeriod: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        when (frequency) {
            RecurringFrequency.DAILY -> {
                if (cal.timeInMillis < nowMillis) {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            RecurringFrequency.WEEKLY -> {
                val targetDow = dayOfPeriod.coerceIn(Calendar.SUNDAY, Calendar.SATURDAY)
                val currentDow = cal.get(Calendar.DAY_OF_WEEK)
                var diff = (targetDow - currentDow + 7) % 7
                if (diff == 0 && cal.timeInMillis < nowMillis) diff = 7
                cal.add(Calendar.DAY_OF_YEAR, diff)
            }
            RecurringFrequency.MONTHLY -> {
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val clamped = dayOfPeriod.coerceIn(1, maxDay)
                cal.set(Calendar.DAY_OF_MONTH, clamped)
                if (cal.timeInMillis < nowMillis) {
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    cal.add(Calendar.MONTH, 1)
                    val nextMax = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    cal.set(Calendar.DAY_OF_MONTH, dayOfPeriod.coerceIn(1, nextMax))
                }
            }
        }
        return cal.timeInMillis
    }

    /**
     * Advances a rule's nextDueMillis by exactly one cycle.
     */
    fun advanceNextDueMillis(
        currentDueMillis: Long,
        frequency: RecurringFrequency,
        dayOfPeriod: Int
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = currentDueMillis
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        when (frequency) {
            RecurringFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RecurringFrequency.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            RecurringFrequency.MONTHLY -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, 1)
                val nextMax = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                cal.set(Calendar.DAY_OF_MONTH, dayOfPeriod.coerceIn(1, nextMax))
            }
        }
        return cal.timeInMillis
    }

    fun describeSchedule(frequency: RecurringFrequency, dayOfPeriod: Int): String = when (frequency) {
        RecurringFrequency.DAILY -> "每天"
        RecurringFrequency.WEEKLY -> {
            val dowLabel = when (dayOfPeriod) {
                Calendar.SUNDAY -> "日"
                Calendar.MONDAY -> "一"
                Calendar.TUESDAY -> "二"
                Calendar.WEDNESDAY -> "三"
                Calendar.THURSDAY -> "四"
                Calendar.FRIDAY -> "五"
                Calendar.SATURDAY -> "六"
                else -> "一"
            }
            "每週$dowLabel"
        }
        RecurringFrequency.MONTHLY -> "每月 ${dayOfPeriod.coerceIn(1, 28)} 號"
    }
}

object AccountingInsightsMath {

    /**
     * Computes consecutive logging streak ending today (or yesterday if today hasn't been logged yet).
     */
    fun computeLoggingStreakDays(
        allTransactions: List<TransactionWithDetails>,
        todayMillis: Long = System.currentTimeMillis()
    ): Int {
        if (allTransactions.isEmpty()) return 0
        val loggedDays = allTransactions
            .map { dayIndex(it.transaction.timestampMillis) }
            .toHashSet()

        val todayIdx = dayIndex(todayMillis)
        val anchor = when {
            loggedDays.contains(todayIdx) -> todayIdx
            loggedDays.contains(todayIdx - 1) -> todayIdx - 1
            else -> return 0
        }

        var streak = 0
        var cursor = anchor
        while (loggedDays.contains(cursor)) {
            streak++
            cursor--
        }
        return streak
    }

    /**
     * Counts elapsed days in the selected month that had zero expense transactions.
     */
    fun computeNoSpendDaysInMonth(
        monthTransactions: List<TransactionWithDetails>,
        year: Int,
        month: Int,
        todayMillis: Long = System.currentTimeMillis()
    ): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val todayCal = Calendar.getInstance().apply { timeInMillis = todayMillis }
        val todayYear = todayCal.get(Calendar.YEAR)
        val todayMonth = todayCal.get(Calendar.MONTH) + 1

        val elapsedDays = when {
            year > todayYear || (year == todayYear && month > todayMonth) -> 0
            year == todayYear && month == todayMonth -> todayCal.get(Calendar.DAY_OF_MONTH)
            else -> daysInMonth
        }
        if (elapsedDays <= 0) return 0

        val spendDays = HashSet<Int>()
        val txCal = Calendar.getInstance()
        for (item in monthTransactions) {
            if (item.transaction.type == TransactionType.EXPENSE) {
                txCal.timeInMillis = item.transaction.timestampMillis
                if (txCal.get(Calendar.YEAR) == year && txCal.get(Calendar.MONTH) + 1 == month) {
                    val d = txCal.get(Calendar.DAY_OF_MONTH)
                    if (d in 1..elapsedDays) spendDays.add(d)
                }
            }
        }
        return (elapsedDays - spendDays.size).coerceAtLeast(0)
    }

    /**
     * Groups a month's transactions into per-day income/expense summaries for calendar visualization.
     */
    fun buildDailyCalendarSummaries(
        monthTransactions: List<TransactionWithDetails>,
        year: Int,
        month: Int
    ): Map<Int, DayCalendarSummary> {
        val map = LinkedHashMap<Int, DayCalendarSummary>()
        val txCal = Calendar.getInstance()
        for (item in monthTransactions) {
            txCal.timeInMillis = item.transaction.timestampMillis
            if (txCal.get(Calendar.YEAR) != year || txCal.get(Calendar.MONTH) + 1 != month) continue
            val day = txCal.get(Calendar.DAY_OF_MONTH)
            val prev = map[day] ?: DayCalendarSummary(day)
            map[day] = when (item.transaction.type) {
                TransactionType.INCOME -> prev.copy(
                    incomeCents = prev.incomeCents + item.transaction.amountCents,
                    transactionCount = prev.transactionCount + 1
                )
                TransactionType.EXPENSE -> prev.copy(
                    expenseCents = prev.expenseCents + item.transaction.amountCents,
                    transactionCount = prev.transactionCount + 1
                )
                TransactionType.TRANSFER -> prev.copy(
                    transactionCount = prev.transactionCount + 1
                )
            }
        }
        return map
    }

    /**
     * Computes budget pacing advice (daily allowance + pace warning) inspired by Copilot / MOZE.
     */
    fun computeBudgetPacing(
        spentCents: Long,
        budgetCents: Long,
        year: Int,
        month: Int,
        todayMillis: Long = System.currentTimeMillis()
    ): BudgetPacingInfo {
        if (budgetCents <= 0L) return BudgetPacingInfo(status = BudgetPacingStatus.NONE)

        val monthCal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val todayCal = Calendar.getInstance().apply { timeInMillis = todayMillis }
        val todayYear = todayCal.get(Calendar.YEAR)
        val todayMonth = todayCal.get(Calendar.MONTH) + 1

        val elapsedDays = when {
            year > todayYear || (year == todayYear && month > todayMonth) -> 0
            year == todayYear && month == todayMonth -> todayCal.get(Calendar.DAY_OF_MONTH)
            else -> daysInMonth
        }
        val remainingDays = max(1, daysInMonth - elapsedDays + 1)
        val spentRatio = spentCents.toFloat() / budgetCents.toFloat()
        val elapsedRatio = elapsedDays.toFloat() / daysInMonth.toFloat()
        val remainingCents = budgetCents - spentCents

        if (remainingCents < 0L) {
            return BudgetPacingInfo(
                status = BudgetPacingStatus.OVER_BUDGET,
                spentRatio = spentRatio,
                elapsedMonthRatio = elapsedRatio,
                remainingCents = remainingCents,
                recommendedDailyCents = 0L,
                remainingDays = remainingDays,
                summaryText = "已超出預算 ${Formatters.formatCurrency(-remainingCents)}，建議減少非必要支出"
            )
        }

        val dailyAllowance = (remainingCents.toDouble() / remainingDays.toDouble()).roundToLong()
        val isCurrentMonth = year == todayYear && month == todayMonth
        val paceDiff = spentRatio - elapsedRatio

        return if (isCurrentMonth && paceDiff > 0.12f) {
            val aheadPct = (paceDiff * 100f).toInt()
            BudgetPacingInfo(
                status = BudgetPacingStatus.CAUTION,
                spentRatio = spentRatio,
                elapsedMonthRatio = elapsedRatio,
                remainingCents = remainingCents,
                recommendedDailyCents = dailyAllowance,
                remainingDays = remainingDays,
                summaryText = "花費偏快 (+$aheadPct%) · 剩餘日均建議 ≤ ${Formatters.formatCurrency(dailyAllowance)}"
            )
        } else {
            val text = if (isCurrentMonth) {
                "進度良好 · 今日起日均可用 ${Formatters.formatCurrency(dailyAllowance)}"
            } else {
                "預算結餘 ${Formatters.formatCurrency(remainingCents)}"
            }
            BudgetPacingInfo(
                status = BudgetPacingStatus.ON_TRACK,
                spentRatio = spentRatio,
                elapsedMonthRatio = elapsedRatio,
                remainingCents = remainingCents,
                recommendedDailyCents = dailyAllowance,
                remainingDays = remainingDays,
                summaryText = text
            )
        }
    }

    /**
     * Builds a chronological [monthsCount]-month income/expense trend ending at ([endYear], [endMonth]).
     */
    fun buildMonthlyTrend(
        allTransactions: List<TransactionWithDetails>,
        endYear: Int,
        endMonth: Int,
        monthsCount: Int = 6
    ): List<MonthlyTrendPoint> {
        require(monthsCount > 0)
        val months = ArrayList<Pair<Int, Int>>(monthsCount)
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, endYear)
            set(Calendar.MONTH, endMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -(monthsCount - 1))
        }
        repeat(monthsCount) {
            months.add(cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1))
            cal.add(Calendar.MONTH, 1)
        }

        val incomeMap = HashMap<Pair<Int, Int>, Long>()
        val expenseMap = HashMap<Pair<Int, Int>, Long>()
        val monthSet = months.toHashSet()
        val txCal = Calendar.getInstance()

        for (item in allTransactions) {
            txCal.timeInMillis = item.transaction.timestampMillis
            val key = txCal.get(Calendar.YEAR) to (txCal.get(Calendar.MONTH) + 1)
            if (key !in monthSet) continue
            when (item.transaction.type) {
                TransactionType.INCOME -> incomeMap[key] = (incomeMap[key] ?: 0L) + item.transaction.amountCents
                TransactionType.EXPENSE -> expenseMap[key] = (expenseMap[key] ?: 0L) + item.transaction.amountCents
                TransactionType.TRANSFER -> Unit
            }
        }

        return months.map { (y, m) ->
            MonthlyTrendPoint(
                year = y,
                month = m,
                incomeCents = incomeMap[y to m] ?: 0L,
                expenseCents = expenseMap[y to m] ?: 0L
            )
        }
    }

    /**
     * Computes Total Assets, Total Liabilities (credit cards / negative balances), and Net Worth.
     */
    fun computeAssetsOverview(accounts: List<AccountEntity>): AssetsOverview {
        var assets = 0L
        var liabilities = 0L
        for (acc in accounts) {
            if (acc.type.isLiability) {
                if (acc.balanceCents < 0L) {
                    liabilities += -acc.balanceCents
                } else {
                    assets += acc.balanceCents
                }
            } else {
                if (acc.balanceCents >= 0L) {
                    assets += acc.balanceCents
                } else {
                    liabilities += -acc.balanceCents
                }
            }
        }
        return AssetsOverview(
            totalAssetsCents = assets,
            totalLiabilitiesCents = liabilities,
            netWorthCents = assets - liabilities
        )
    }

    private fun dayIndex(timestampMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timestampMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // Use noon-safe epoch day calculation (local calendar date)
        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
        }
        return utcCal.timeInMillis / 86_400_000L
    }
}
