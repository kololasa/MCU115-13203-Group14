package com.example.accountingprogram.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.data.AccountType
import com.example.accountingprogram.data.AccountingDatabase
import com.example.accountingprogram.data.AccountingRepository
import com.example.accountingprogram.data.CategoryEntity
import com.example.accountingprogram.data.TransactionEntity
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.data.TransactionWithDetails
import com.example.accountingprogram.reminder.AppPreferences
import com.example.accountingprogram.reminder.ReminderScheduler
import com.example.accountingprogram.util.CsvExporter
import com.example.accountingprogram.util.Formatters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class YearMonthSelection(
    val year: Int,
    val month: Int // 1..12
) {
    fun previous(): YearMonthSelection =
        if (month == 1) YearMonthSelection(year - 1, 12) else YearMonthSelection(year, month - 1)

    fun next(): YearMonthSelection =
        if (month == 12) YearMonthSelection(year + 1, 1) else YearMonthSelection(year, month + 1)
}

data class MonthlySummary(
    val totalIncomeCents: Long = 0L,
    val totalExpenseCents: Long = 0L,
    val transactionCount: Int = 0
) {
    val netCents: Long get() = totalIncomeCents - totalExpenseCents
}

data class ChartBreakdownItem(
    val id: Long,
    val label: String,
    val iconKey: String,
    val colorInt: Int,
    val amountCents: Long,
    val percentage: Float,
    val subtitle: String
)

data class ReminderUiState(
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val message: String
) {
    val formattedTime: String get() = AppPreferences.formatTime(hour, minute)
}

@OptIn(ExperimentalCoroutinesApi::class)
class AccountingViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AccountingRepository(
        AccountingDatabase.getInstance(application).accountingDao()
    )
    private val appPrefs = AppPreferences(application)

    private val _reminderState = MutableStateFlow(
        ReminderUiState(
            enabled = appPrefs.isReminderEnabled,
            hour = appPrefs.reminderHour,
            minute = appPrefs.reminderMinute,
            message = appPrefs.reminderMessage
        )
    )
    val reminderState: StateFlow<ReminderUiState> = _reminderState.asStateFlow()

    private val _monthlyBudgetCents = MutableStateFlow(appPrefs.monthlyBudgetCents)
    val monthlyBudgetCents: StateFlow<Long> = _monthlyBudgetCents.asStateFlow()

    private val _selectedYearMonth = MutableStateFlow(
        Formatters.currentYearMonth().let { (y, m) -> YearMonthSelection(y, m) }
    )
    val selectedYearMonth: StateFlow<YearMonthSelection> = _selectedYearMonth.asStateFlow()

    val accounts: StateFlow<List<AccountEntity>> = repository.observeAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalAssetsCents: StateFlow<Long> = accounts
        .map { list -> list.sumOf { it.balanceCents } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val expenseCategories: StateFlow<List<CategoryEntity>> =
        repository.observeCategoriesByType(TransactionType.EXPENSE)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val incomeCategories: StateFlow<List<CategoryEntity>> =
        repository.observeCategoriesByType(TransactionType.INCOME)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val monthlyTransactions: StateFlow<List<TransactionWithDetails>> = selectedYearMonth
        .flatMapLatest { ym ->
            val (start, end) = Formatters.monthRangeMillis(ym.year, ym.month)
            repository.observeTransactionsInRange(start, end)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val monthlySummary: StateFlow<MonthlySummary> = monthlyTransactions
        .map { list ->
            var income = 0L
            var expense = 0L
            for (item in list) {
                when (item.transaction.type) {
                    TransactionType.INCOME -> income += item.transaction.amountCents
                    TransactionType.EXPENSE -> expense += item.transaction.amountCents
                    TransactionType.TRANSFER -> Unit
                }
            }
            MonthlySummary(
                totalIncomeCents = income,
                totalExpenseCents = expense,
                transactionCount = list.size
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthlySummary())

    val expenseBreakdown: StateFlow<List<ChartBreakdownItem>> = monthlyTransactions
        .map { buildCategoryBreakdown(it, TransactionType.EXPENSE) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val incomeBreakdown: StateFlow<List<ChartBreakdownItem>> = monthlyTransactions
        .map { buildCategoryBreakdown(it, TransactionType.INCOME) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val assetBreakdown: StateFlow<List<ChartBreakdownItem>> = accounts
        .map { buildAssetBreakdown(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun previousMonth() {
        _selectedYearMonth.value = _selectedYearMonth.value.previous()
    }

    fun nextMonth() {
        _selectedYearMonth.value = _selectedYearMonth.value.next()
    }

    fun setYearMonth(year: Int, month: Int) {
        if (month in 1..12) {
            _selectedYearMonth.value = YearMonthSelection(year, month)
        }
    }

    fun resetToCurrentMonth() {
        val (y, m) = Formatters.currentYearMonth()
        _selectedYearMonth.value = YearMonthSelection(y, m)
    }

    fun addTransaction(
        type: TransactionType,
        amountCents: Long,
        accountId: Long,
        categoryId: Long,
        note: String,
        timestampMillis: Long,
        toAccountId: Long? = null
    ) {
        viewModelScope.launch {
            repository.addTransaction(
                type = type,
                amountCents = amountCents,
                accountId = accountId,
                categoryId = categoryId,
                note = note,
                timestampMillis = timestampMillis,
                toAccountId = toAccountId
            )
        }
    }

    fun restoreTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            repository.restoreTransaction(transaction)
        }
    }

    fun setMonthlyBudget(budgetCents: Long) {
        val safe = budgetCents.coerceAtLeast(0L)
        appPrefs.monthlyBudgetCents = safe
        _monthlyBudgetCents.value = safe
    }

    fun exportAllTransactionsCsv(onReady: (csvContent: String, count: Int) -> Unit) {
        viewModelScope.launch {
            val all = repository.getAllTransactionsSnapshot()
            val csv = CsvExporter.buildCsv(all)
            onReady(csv, all.size)
        }
    }

    fun updateTransaction(updated: TransactionEntity) {
        viewModelScope.launch {
            repository.updateTransaction(updated)
        }
    }

    fun deleteTransaction(transactionId: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(transactionId)
        }
    }

    fun updateAccountBalance(accountId: Long, newBalanceCents: Long) {
        viewModelScope.launch {
            repository.setAccountBalance(accountId, newBalanceCents)
        }
    }

    fun setInitialAccountBalances(bankCents: Long, cashCents: Long, coinsCents: Long) {
        viewModelScope.launch {
            repository.setAccountBalance(AccountType.BANK.defaultId, bankCents)
            repository.setAccountBalance(AccountType.CASH.defaultId, cashCents)
            repository.setAccountBalance(AccountType.COINS.defaultId, coinsCents)
        }
    }

    fun isOnboardingCompleted(): Boolean = appPrefs.isOnboardingCompleted

    fun markOnboardingCompleted() {
        appPrefs.isOnboardingCompleted = true
    }

    fun getThemeMode(): Int = appPrefs.themeMode

    fun setThemeMode(mode: Int) {
        appPrefs.themeMode = mode
        AppPreferences.applyTheme(mode)
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllAccountingData()
        }
    }

    fun saveReminderSettings(
        enabled: Boolean,
        hour: Int,
        minute: Int,
        message: String
    ) {
        appPrefs.isReminderEnabled = enabled
        appPrefs.reminderHour = hour
        appPrefs.reminderMinute = minute
        appPrefs.reminderMessage = message

        val ctx = getApplication<Application>()
        if (enabled) {
            ReminderScheduler.scheduleDailyReminder(ctx, hour, minute)
        } else {
            ReminderScheduler.cancelDailyReminder(ctx)
        }

        _reminderState.value = ReminderUiState(
            enabled = appPrefs.isReminderEnabled,
            hour = appPrefs.reminderHour,
            minute = appPrefs.reminderMinute,
            message = appPrefs.reminderMessage
        )
    }

    fun addCustomCategory(
        name: String,
        type: TransactionType,
        iconKey: String,
        colorInt: Int,
        onCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val newId = repository.addCustomCategory(name, type, iconKey, colorInt)
            onCreated(newId)
        }
    }

    companion object {
        fun buildCategoryBreakdown(
            transactions: List<TransactionWithDetails>,
            type: TransactionType
        ): List<ChartBreakdownItem> {
            val filtered = transactions.filter { it.transaction.type == type }
            val total = filtered.sumOf { it.transaction.amountCents }
            if (total <= 0L) return emptyList()

            return filtered
                .groupBy { it.category.id }
                .values
                .map { group ->
                    val category = group.first().category
                    val sum = group.sumOf { it.transaction.amountCents }
                    ChartBreakdownItem(
                        id = category.id,
                        label = category.name,
                        iconKey = category.iconKey,
                        colorInt = category.colorInt,
                        amountCents = sum,
                        percentage = sum.toFloat() / total.toFloat(),
                        subtitle = "${group.size} 筆"
                    )
                }
                .sortedByDescending { it.amountCents }
        }

        fun buildAssetBreakdown(accounts: List<AccountEntity>): List<ChartBreakdownItem> {
            val positiveTotal = accounts.sumOf { it.balanceCents.coerceAtLeast(0L) }
            return accounts.map { account ->
                val positiveVal = account.balanceCents.coerceAtLeast(0L)
                val pct = if (positiveTotal > 0L) positiveVal.toFloat() / positiveTotal.toFloat() else 0f
                val iconKey = when (account.type) {
                    com.example.accountingprogram.data.AccountType.BANK -> "bank"
                    com.example.accountingprogram.data.AccountType.CASH -> "cash"
                    com.example.accountingprogram.data.AccountType.COINS -> "coins"
                }
                ChartBreakdownItem(
                    id = account.id,
                    label = account.name,
                    iconKey = iconKey,
                    colorInt = account.type.colorHex,
                    amountCents = account.balanceCents,
                    percentage = pct,
                    subtitle = if (account.balanceCents < 0L) "負餘額（不計入正資產比例）" else Formatters.formatPercent(pct)
                )
            }
        }
    }
}
