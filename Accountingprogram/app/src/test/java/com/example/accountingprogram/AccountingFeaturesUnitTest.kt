package com.example.accountingprogram

import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.data.AccountType
import com.example.accountingprogram.data.CategoryEntity
import com.example.accountingprogram.data.QuickTemplateEntity
import com.example.accountingprogram.data.RecurringFrequency
import com.example.accountingprogram.data.RecurringRuleEntity
import com.example.accountingprogram.data.TransactionEntity
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.data.TransactionWithDetails
import com.example.accountingprogram.util.AccountingBackupPayload
import com.example.accountingprogram.util.AccountingInsightsMath
import com.example.accountingprogram.util.BudgetPacingStatus
import com.example.accountingprogram.util.JsonBackupManager
import com.example.accountingprogram.util.RecurringScheduleMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AccountingFeaturesUnitTest {

    private val bank = AccountEntity(1L, AccountType.BANK, "銀行存款", 100_000L, AccountType.BANK.colorHex)
    private val cash = AccountEntity(2L, AccountType.CASH, "實體現金", 30_000L, AccountType.CASH.colorHex)
    private val card = AccountEntity(11L, AccountType.CREDIT_CARD, "玉山信用卡", -20_000L, AccountType.CREDIT_CARD.colorHex)
    private val food = CategoryEntity(1L, "飲食", TransactionType.EXPENSE, "food", 0xFFD97264.toInt(), monthlyBudgetCents = 500_000L)
    private val salary = CategoryEntity(11L, "薪資", TransactionType.INCOME, "salary", 0xFF4E9A74.toInt())

    private fun millisOf(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
        }.timeInMillis

    private fun tx(
        id: Long,
        type: TransactionType,
        amountCents: Long,
        year: Int,
        month: Int,
        day: Int
    ): TransactionWithDetails {
        val cat = if (type == TransactionType.INCOME) salary else food
        return TransactionWithDetails(
            transaction = TransactionEntity(
                id = id,
                type = type,
                amountCents = amountCents,
                accountId = cash.id,
                categoryId = cat.id,
                timestampMillis = millisOf(year, month, day)
            ),
            account = cash,
            category = cat
        )
    }

    @Test
    fun loggingStreak_countsConsecutiveDaysAndSupportsYesterdayGrace() {
        val today = millisOf(2026, 12, 14, 10)
        val txs = listOf(
            tx(1, TransactionType.EXPENSE, 10_000L, 2026, 12, 13),
            tx(2, TransactionType.EXPENSE, 12_000L, 2026, 12, 12),
            tx(3, TransactionType.INCOME, 50_000L, 2026, 12, 11),
            // Gap on Dec 10
            tx(4, TransactionType.EXPENSE, 5_000L, 2026, 12, 9)
        )
        assertEquals(3, AccountingInsightsMath.computeLoggingStreakDays(txs, today))

        // Add a transaction today -> streak becomes 4
        val withToday = txs + tx(5, TransactionType.EXPENSE, 8_000L, 2026, 12, 14)
        assertEquals(4, AccountingInsightsMath.computeLoggingStreakDays(withToday, today))
    }

    @Test
    fun noSpendDays_ignoresIncomeAndCountsOnlyZeroExpenseDays() {
        val today = millisOf(2026, 12, 10, 18) // 10 elapsed days in Dec
        val txs = listOf(
            tx(1, TransactionType.EXPENSE, 10_000L, 2026, 12, 1),
            tx(2, TransactionType.EXPENSE, 15_000L, 2026, 12, 1), // same day
            tx(3, TransactionType.EXPENSE, 8_000L, 2026, 12, 5),
            tx(4, TransactionType.INCOME, 500_000L, 2026, 12, 6) // income does NOT count as spending
        )
        // 10 elapsed days - 2 expense days (Dec 1, Dec 5) = 8 no-spend days
        assertEquals(8, AccountingInsightsMath.computeNoSpendDaysInMonth(txs, 2026, 12, today))
    }

    @Test
    fun dailyCalendarSummaries_aggregatesIncomeAndExpensePerDay() {
        val txs = listOf(
            tx(1, TransactionType.EXPENSE, 12_000L, 2026, 12, 5),
            tx(2, TransactionType.EXPENSE, 8_000L, 2026, 12, 5),
            tx(3, TransactionType.INCOME, 100_000L, 2026, 12, 5),
            tx(4, TransactionType.EXPENSE, 5_000L, 2026, 12, 8)
        )
        val map = AccountingInsightsMath.buildDailyCalendarSummaries(txs, 2026, 12)
        assertEquals(2, map.size)
        assertEquals(20_000L, map[5]?.expenseCents)
        assertEquals(100_000L, map[5]?.incomeCents)
        assertEquals(3, map[5]?.transactionCount)
        assertEquals(5_000L, map[8]?.expenseCents)
    }

    @Test
    fun budgetPacing_detectsOnTrackCautionAndOverBudget() {
        val midMonth = millisOf(2026, 12, 10, 12) // 10/31 ≈ 32% elapsed
        val budget = 1_000_000L // $10,000

        val onTrack = AccountingInsightsMath.computeBudgetPacing(250_000L, budget, 2026, 12, midMonth)
        assertEquals(BudgetPacingStatus.ON_TRACK, onTrack.status)
        assertTrue(onTrack.recommendedDailyCents > 0L)

        val caution = AccountingInsightsMath.computeBudgetPacing(600_000L, budget, 2026, 12, midMonth)
        assertEquals(BudgetPacingStatus.CAUTION, caution.status)

        val over = AccountingInsightsMath.computeBudgetPacing(1_200_000L, budget, 2026, 12, midMonth)
        assertEquals(BudgetPacingStatus.OVER_BUDGET, over.status)
        assertEquals(-200_000L, over.remainingCents)
    }

    @Test
    fun monthlyTrend_rollsOverYearBoundaryChronologically() {
        val txs = listOf(
            tx(1, TransactionType.INCOME, 300_000L, 2025, 11, 5),
            tx(2, TransactionType.EXPENSE, 100_000L, 2025, 11, 10),
            tx(3, TransactionType.INCOME, 400_000L, 2026, 2, 5),
            tx(4, TransactionType.EXPENSE, 200_000L, 2026, 2, 15)
        )
        val trend = AccountingInsightsMath.buildMonthlyTrend(txs, endYear = 2026, endMonth = 2, monthsCount = 6)
        assertEquals(6, trend.size)
        assertEquals(2025 to 9, trend.first().year to trend.first().month)
        assertEquals(2026 to 2, trend.last().year to trend.last().month)

        val nov = trend.first { it.year == 2025 && it.month == 11 }
        assertEquals(300_000L, nov.incomeCents)
        assertEquals(100_000L, nov.expenseCents)
        assertEquals(200_000L, nov.netCents)

        val feb = trend.last()
        assertEquals(0.5f, feb.savingsRate, 0.001f)
    }

    @Test
    fun assetsOverview_separatesAssetsLiabilitiesAndNetWorth() {
        val overview = AccountingInsightsMath.computeAssetsOverview(listOf(bank, cash, card))
        assertEquals(130_000L, overview.totalAssetsCents)
        assertEquals(20_000L, overview.totalLiabilitiesCents)
        assertEquals(110_000L, overview.netWorthCents)
    }

    @Test
    fun recurringScheduleMath_advancesMonthlyAndWeeklyAccurately() {
        val jan28 = millisOf(2026, 1, 28, 9)
        val nextMonth = RecurringScheduleMath.advanceNextDueMillis(jan28, RecurringFrequency.MONTHLY, 28)
        val cal = Calendar.getInstance().apply { timeInMillis = nextMonth }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))

        val nextWeek = RecurringScheduleMath.advanceNextDueMillis(jan28, RecurringFrequency.WEEKLY, Calendar.WEDNESDAY)
        val weekCal = Calendar.getInstance().apply { timeInMillis = nextWeek }
        assertEquals(Calendar.FEBRUARY, weekCal.get(Calendar.MONTH))
        assertEquals(4, weekCal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun jsonBackupManager_roundTripsFullPayloadAndRejectsMalformedJson() {
        val payload = AccountingBackupPayload(
            version = 1,
            exportedAtMillis = 1_765_000_000_000L,
            monthlyBudgetCents = 1_500_000L,
            accounts = listOf(bank, cash, card),
            categories = listOf(food, salary),
            transactions = listOf(
                TransactionEntity(1L, TransactionType.EXPENSE, 15_000L, cash.id, food.id, "牛肉麵", 1_765_000_000_000L)
            ),
            recurringRules = listOf(
                RecurringRuleEntity(
                    id = 1L,
                    title = "Netflix",
                    type = TransactionType.EXPENSE,
                    amountCents = 39_000L,
                    accountId = card.id,
                    categoryId = food.id,
                    frequency = RecurringFrequency.MONTHLY,
                    dayOfPeriod = 15,
                    nextDueMillis = 1_766_000_000_000L,
                    isActive = true
                )
            ),
            quickTemplates = listOf(
                QuickTemplateEntity(
                    id = 1L,
                    name = "早餐拿鐵",
                    type = TransactionType.EXPENSE,
                    amountCents = 8_500L,
                    accountId = cash.id,
                    categoryId = food.id,
                    note = "拿鐵",
                    usageCount = 3
                )
            )
        )

        val json = JsonBackupManager.serialize(payload)
        val restored = JsonBackupManager.deserialize(json).getOrThrow()

        assertEquals(payload.monthlyBudgetCents, restored.monthlyBudgetCents)
        assertEquals(3, restored.accounts.size)
        assertEquals(AccountType.CREDIT_CARD, restored.accounts[2].type)
        assertEquals(500_000L, restored.categories[0].monthlyBudgetCents)
        assertEquals(1, restored.transactions.size)
        assertEquals("牛肉麵", restored.transactions[0].note)
        assertEquals(1, restored.recurringRules.size)
        assertEquals("Netflix", restored.recurringRules[0].title)
        assertEquals(1, restored.quickTemplates.size)
        assertEquals("早餐拿鐵", restored.quickTemplates[0].name)

        assertTrue(JsonBackupManager.deserialize("{invalid json").isFailure)
    }
}
