package com.example.accountingprogram

import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.data.AccountType
import com.example.accountingprogram.data.BalanceMath
import com.example.accountingprogram.data.CategoryEntity
import com.example.accountingprogram.data.TransactionEntity
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.data.TransactionWithDetails
import com.example.accountingprogram.reminder.AppPreferences
import com.example.accountingprogram.reminder.ReminderScheduler
import com.example.accountingprogram.ui.AccountingViewModel
import java.util.Calendar
import com.example.accountingprogram.ui.YearMonthSelection
import com.example.accountingprogram.util.CsvExporter
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.KeypadCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountingCoreUnitTest {

    @Test
    fun keypadCalculator_handlesDigitsDecimalsAndArithmetic() {
        val calc = KeypadCalculator()
        assertEquals("0", calc.getDisplayExpression())
        assertEquals(0L, calc.evaluateToCents())

        calc.inputDigit('1')
        calc.inputDigit('2')
        calc.inputDecimal()
        calc.inputDigit('5')
        // Duplicate decimal ignored
        calc.inputDecimal()
        // Max 2 decimal places enforced
        calc.inputDigit('5')
        calc.inputDigit('9')
        assertEquals("12.55", calc.getRawExpression())
        assertEquals(1255L, calc.evaluateToCents())

        calc.inputOperator('+')
        assertTrue(calc.hasOperator())
        // Replacing trailing operator
        calc.inputOperator('-')
        assertEquals("12.55-", calc.getRawExpression())
        calc.inputOperator('+')
        calc.inputDigit('7')
        calc.inputDecimal()
        calc.inputDigit('4')
        calc.inputDigit('5')
        assertEquals(2000L, calc.evaluateToCents())

        val collapsed = calc.evaluateAndCollapse()
        assertEquals(2000L, collapsed)
        assertEquals("20", calc.getRawExpression())
        assertFalse(calc.hasOperator())
    }

    @Test
    fun keypadCalculator_handlesSubtractionBackspaceAndClear() {
        val calc = KeypadCalculator()
        calc.setInitialAmountCents(15050L)
        assertEquals("150.5", calc.getRawExpression())

        calc.inputOperator('-')
        calc.inputDigit('5')
        calc.inputDigit('0')
        assertEquals(10050L, calc.evaluateToCents())

        calc.backspace()
        assertEquals("150.5-5", calc.getRawExpression())
        assertEquals(14550L, calc.evaluateToCents())

        calc.clear()
        assertEquals("0", calc.getRawExpression())
        assertEquals(0L, calc.evaluateToCents())
    }

    @Test
    fun balanceMath_revertsAndAppliesCorrectlyOnEditAndDelete() {
        var bankBalance = 100_000L // NT$1,000
        var cashBalance = 50_000L  // NT$500

        // Add expense of NT$200 from Cash
        val tx = TransactionEntity(
            id = 1L,
            type = TransactionType.EXPENSE,
            amountCents = 20_000L,
            accountId = AccountType.CASH.defaultId,
            categoryId = 1L,
            timestampMillis = 1L
        )
        cashBalance += BalanceMath.signedDeltaCents(tx.type, tx.amountCents)
        assertEquals(30_000L, cashBalance)

        // Edit: change account to Bank and amount to NT$350
        cashBalance += -BalanceMath.signedDeltaCents(tx.type, tx.amountCents)
        val edited = tx.copy(accountId = AccountType.BANK.defaultId, amountCents = 35_000L)
        bankBalance += BalanceMath.signedDeltaCents(edited.type, edited.amountCents)
        assertEquals(50_000L, cashBalance)
        assertEquals(65_000L, bankBalance)

        // Delete edited transaction -> Bank returns to NT$1,000
        bankBalance += -BalanceMath.signedDeltaCents(edited.type, edited.amountCents)
        assertEquals(100_000L, bankBalance)
    }

    @Test
    fun formatters_formatAndParseCurrencyAccurately() {
        assertEquals("NT$1,250", Formatters.formatCurrency(125_000L))
        assertEquals("NT$12.5", Formatters.formatCurrency(1_250L))
        assertEquals("-NT$80", Formatters.formatCurrency(-8_000L))
        assertEquals("+NT$500", Formatters.formatCurrency(50_000L, showPlusSign = true))

        assertEquals(125_050L, Formatters.parseCurrencyToCents("1,250.5"))
        assertEquals(-5000L, Formatters.parseCurrencyToCents("-50"))
        assertNull(Formatters.parseCurrencyToCents("abc"))
        assertNull(Formatters.parseCurrencyToCents(""))
    }

    @Test
    fun yearMonthSelection_rollsOverYearsCorrectly() {
        assertEquals(YearMonthSelection(2025, 12), YearMonthSelection(2026, 1).previous())
        assertEquals(YearMonthSelection(2027, 1), YearMonthSelection(2026, 12).next())
    }

    @Test
    fun breakdownBuilders_calculatePercentagesCorrectly() {
        val bank = AccountEntity(1L, AccountType.BANK, "銀行存款", 70_000L, 0xFF2563EB.toInt())
        val cash = AccountEntity(2L, AccountType.CASH, "實體現金", 20_000L, 0xFF10B981.toInt())
        val coins = AccountEntity(3L, AccountType.COINS, "零錢", 10_000L, 0xFFF59E0B.toInt())

        val assetBreakdown = AccountingViewModel.buildAssetBreakdown(listOf(bank, cash, coins))
        assertEquals(3, assetBreakdown.size)
        assertEquals(0.7f, assetBreakdown[0].percentage, 0.001f)
        assertEquals(0.2f, assetBreakdown[1].percentage, 0.001f)
        assertEquals(0.1f, assetBreakdown[2].percentage, 0.001f)

        val food = CategoryEntity(1L, "飲食", TransactionType.EXPENSE, "food", 0xFFEF4444.toInt())
        val transport = CategoryEntity(2L, "交通", TransactionType.EXPENSE, "transport", 0xFF3B82F6.toInt())
        val txs = listOf(
            TransactionWithDetails(
                TransactionEntity(1L, TransactionType.EXPENSE, 30_000L, 2L, 1L, "", 100L),
                cash,
                food
            ),
            TransactionWithDetails(
                TransactionEntity(2L, TransactionType.EXPENSE, 10_000L, 2L, 2L, "", 200L),
                cash,
                transport
            )
        )
        val expenseBreakdown = AccountingViewModel.buildCategoryBreakdown(txs, TransactionType.EXPENSE)
        assertEquals(2, expenseBreakdown.size)
        assertEquals("飲食", expenseBreakdown[0].label)
        assertEquals(0.75f, expenseBreakdown[0].percentage, 0.001f)
        assertEquals("交通", expenseBreakdown[1].label)
        assertEquals(0.25f, expenseBreakdown[1].percentage, 0.001f)
    }

    @Test
    fun reminderScheduler_computesNextTriggerTodayOrTomorrow() {
        assertEquals("09:05", AppPreferences.formatTime(9, 5))
        assertEquals("21:00", AppPreferences.formatTime(21, 0))

        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 14, 15, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // 21:00 is still in the future -> schedules for today (Dec 14)
        val todayTrigger = ReminderScheduler.computeNextTriggerMillis(21, 0, nowCal.timeInMillis)
        val todayCal = Calendar.getInstance().apply { timeInMillis = todayTrigger }
        assertEquals(14, todayCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(21, todayCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, todayCal.get(Calendar.MINUTE))

        // 08:00 has already passed -> schedules for tomorrow (Dec 15)
        val tomorrowTrigger = ReminderScheduler.computeNextTriggerMillis(8, 0, nowCal.timeInMillis)
        val tomorrowCal = Calendar.getInstance().apply { timeInMillis = tomorrowTrigger }
        assertEquals(15, tomorrowCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, tomorrowCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, tomorrowCal.get(Calendar.MINUTE))
    }

    @Test
    fun transferBalanceMath_movesMoneyBetweenAccountsWithoutChangingTotalAssets() {
        val balances = mutableMapOf(
            AccountType.BANK.defaultId to 500_000L, // NT$5,000
            AccountType.CASH.defaultId to 100_000L  // NT$1,000
        )
        val transfer = TransactionEntity(
            id = 10L,
            type = TransactionType.TRANSFER,
            amountCents = 200_000L, // NT$2,000 Bank -> Cash
            accountId = AccountType.BANK.defaultId,
            toAccountId = AccountType.CASH.defaultId,
            categoryId = 17L,
            timestampMillis = 1000L
        )

        for ((id, delta) in BalanceMath.applyDeltas(transfer)) {
            balances[id] = (balances[id] ?: 0L) + delta
        }
        assertEquals(300_000L, balances[AccountType.BANK.defaultId])
        assertEquals(300_000L, balances[AccountType.CASH.defaultId])
        assertEquals(600_000L, balances.values.sum())

        // Revert transfer (e.g. delete) restores original balances
        for ((id, delta) in BalanceMath.revertDeltas(transfer)) {
            balances[id] = (balances[id] ?: 0L) + delta
        }
        assertEquals(500_000L, balances[AccountType.BANK.defaultId])
        assertEquals(100_000L, balances[AccountType.CASH.defaultId])
    }

    @Test
    fun csvExporter_includesBomAndEscapesSpecialCharacters() {
        val bank = AccountEntity(1L, AccountType.BANK, "銀行存款", 50_000L, 0xFF5B8FB9.toInt())
        val cash = AccountEntity(2L, AccountType.CASH, "實體現金", 20_000L, 0xFF5A9E7C.toInt())
        val food = CategoryEntity(1L, "飲食", TransactionType.EXPENSE, "food", 0xFFD97264.toInt())
        val transferCat = CategoryEntity(17L, "帳戶轉帳", TransactionType.TRANSFER, "transfer", 0xFF7B87B8.toInt())

        val rows = listOf(
            TransactionWithDetails(
                TransactionEntity(1L, TransactionType.EXPENSE, 12_550L, 2L, 1L, "午餐, \"牛肉麵\"", 1_700_000_000_000L),
                cash,
                food,
                null
            ),
            TransactionWithDetails(
                TransactionEntity(2L, TransactionType.TRANSFER, 200_000L, 1L, 17L, "ATM提款", 1_700_000_100_000L, toAccountId = 2L),
                bank,
                transferCat,
                cash
            )
        )

        val csv = CsvExporter.buildCsv(rows)
        assertTrue(csv.startsWith("\uFEFF日期,類型,分類,轉出/所屬帳戶,轉入帳戶,金額,備註"))
        assertTrue(csv.contains("支出,飲食,實體現金,,125.5,\"午餐, \"\"牛肉麵\"\"\""))
        assertTrue(csv.contains("轉帳,帳戶轉帳,銀行存款,實體現金,2000,ATM提款"))
    }
}
