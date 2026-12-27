package com.example.accountingprogram.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.data.AccountType
import com.example.accountingprogram.data.AccountingDatabase
import com.example.accountingprogram.data.AccountingRepository
import com.example.accountingprogram.data.CategoryEntity
import com.example.accountingprogram.data.QuickTemplateEntity
import com.example.accountingprogram.data.QuickTemplateWithDetails
import com.example.accountingprogram.data.RecurringFrequency
import com.example.accountingprogram.data.RecurringRuleEntity
import com.example.accountingprogram.data.RecurringRuleWithDetails
import com.example.accountingprogram.data.TransactionEntity
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.data.TransactionWithDetails
import com.example.accountingprogram.reminder.AppPreferences
import com.example.accountingprogram.reminder.ReminderScheduler
import com.example.accountingprogram.util.AccountingInsightsMath
import com.example.accountingprogram.util.AssetsOverview
import com.example.accountingprogram.util.BudgetPacingInfo
import com.example.accountingprogram.util.CloudBackupManager
import com.example.accountingprogram.util.CloudBackupSummary
import com.example.accountingprogram.util.CsvExporter
import com.example.accountingprogram.util.DayCalendarSummary
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.InvoiceWinningNumbers
import com.example.accountingprogram.util.JsonBackupManager
import com.example.accountingprogram.util.MonthlyTrendPoint
import com.example.accountingprogram.util.RecurringScheduleMath
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
    val subtitle: String,
    val budgetCents: Long = 0L
)

data class ReminderUiState(
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val message: String
) {
    val formattedTime: String get() = AppPreferences.formatTime(hour, minute)
}

data class CloudBackupUiState(
    val boundUri: String? = null,
    val displayName: String = "",
    val autoSyncEnabled: Boolean = true,
    val isSyncing: Boolean = false,
    val lastSyncTimeMillis: Long = 0L,
    val lastTxCount: Int = 0,
    val lastError: String? = null
) {
    val isBound: Boolean get() = !boundUri.isNullOrBlank()
    val formattedLastSync: String get() = CloudBackupManager.formatSyncTimestamp(lastSyncTimeMillis)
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

    private val _autoPostedRecurringCount = MutableStateFlow(0)
    val autoPostedRecurringCount: StateFlow<Int> = _autoPostedRecurringCount.asStateFlow()

    private val _cloudBackupState = MutableStateFlow(
        CloudBackupUiState(
            boundUri = appPrefs.cloudBackupUri,
            displayName = appPrefs.cloudBackupDisplayName,
            autoSyncEnabled = appPrefs.isAutoCloudBackupEnabled,
            lastSyncTimeMillis = appPrefs.lastCloudBackupTimeMillis,
            lastTxCount = appPrefs.lastCloudBackupTxCount
        )
    )
    val cloudBackupState: StateFlow<CloudBackupUiState> = _cloudBackupState.asStateFlow()

    private var autoSyncJob: Job? = null

    val accounts: StateFlow<List<AccountEntity>> = repository.observeAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val assetsOverview: StateFlow<AssetsOverview> = accounts
        .map { AccountingInsightsMath.computeAssetsOverview(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AssetsOverview())

    val totalAssetsCents: StateFlow<Long> = assetsOverview
        .map { it.netWorthCents }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val expenseCategories: StateFlow<List<CategoryEntity>> =
        repository.observeCategoriesByType(TransactionType.EXPENSE)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val incomeCategories: StateFlow<List<CategoryEntity>> =
        repository.observeCategoriesByType(TransactionType.INCOME)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allTransactions: StateFlow<List<TransactionWithDetails>> =
        repository.observeAllTransactions()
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

    val dailyCalendarSummaries: StateFlow<Map<Int, DayCalendarSummary>> =
        combine(monthlyTransactions, selectedYearMonth) { list, ym ->
            AccountingInsightsMath.buildDailyCalendarSummaries(list, ym.year, ym.month)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val budgetPacing: StateFlow<BudgetPacingInfo> =
        combine(monthlySummary, monthlyBudgetCents, selectedYearMonth) { summary, budget, ym ->
            AccountingInsightsMath.computeBudgetPacing(
                spentCents = summary.totalExpenseCents,
                budgetCents = budget,
                year = ym.year,
                month = ym.month
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetPacingInfo())

    val loggingStreakDays: StateFlow<Int> = allTransactions
        .map { AccountingInsightsMath.computeLoggingStreakDays(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val noSpendDaysInMonth: StateFlow<Int> =
        combine(monthlyTransactions, selectedYearMonth) { list, ym ->
            AccountingInsightsMath.computeNoSpendDaysInMonth(list, ym.year, ym.month)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val monthlyTrend: StateFlow<List<MonthlyTrendPoint>> =
        combine(allTransactions, selectedYearMonth) { all, ym ->
            AccountingInsightsMath.buildMonthlyTrend(all, ym.year, ym.month, monthsCount = 6)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recurringRules: StateFlow<List<RecurringRuleWithDetails>> =
        repository.observeRecurringRules()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val quickTemplates: StateFlow<List<QuickTemplateWithDetails>> =
        repository.observeQuickTemplates()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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
            val posted = repository.processDueRecurringRules()
            if (posted > 0) {
                _autoPostedRecurringCount.value = posted
            }
        }
    }

    fun consumeAutoPostedNotice() {
        _autoPostedRecurringCount.value = 0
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

    // --- Transactions ---

    fun addTransaction(
        type: TransactionType,
        amountCents: Long,
        accountId: Long,
        categoryId: Long,
        note: String,
        timestampMillis: Long,
        toAccountId: Long? = null,
        invoiceNumber: String? = null
    ) {
        viewModelScope.launch {
            repository.addTransaction(
                type = type,
                amountCents = amountCents,
                accountId = accountId,
                categoryId = categoryId,
                note = note,
                timestampMillis = timestampMillis,
                toAccountId = toAccountId,
                invoiceNumber = invoiceNumber
            )
            scheduleAutoCloudBackup()
        }
    }

    /**
     * Returns top 5 most frequent historical notes for a given category to enable 1-tap entry.
     */
    fun frequentNotesForCategory(categoryId: Long): List<String> {
        return allTransactions.value
            .asSequence()
            .filter { it.category.id == categoryId && it.transaction.note.isNotBlank() }
            .groupingBy { it.transaction.note.trim() }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key }
    }

    fun loadInvoiceWinningNumbers(periodKey: String): InvoiceWinningNumbers {
        val raw = appPrefs.loadInvoiceWinningNumbers(periodKey)
        return InvoiceWinningNumbers(
            specialPrize = raw.getOrElse(0) { "" },
            grandPrize = raw.getOrElse(1) { "" },
            firstPrizes = raw.getOrElse(2) { "" }
                .split(",", " ", "\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() },
            extraSixPrizes = raw.getOrElse(3) { "" }
                .split(",", " ", "\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        )
    }

    fun saveInvoiceWinningNumbers(periodKey: String, numbers: InvoiceWinningNumbers) {
        appPrefs.saveInvoiceWinningNumbers(
            periodKey = periodKey,
            special = numbers.specialPrize,
            grand = numbers.grandPrize,
            firstsCsv = numbers.firstPrizes.joinToString(","),
            extraSixCsv = numbers.extraSixPrizes.joinToString(",")
        )
    }

    fun restoreTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            repository.restoreTransaction(transaction)
            scheduleAutoCloudBackup()
        }
    }

    fun updateTransaction(updated: TransactionEntity) {
        viewModelScope.launch {
            repository.updateTransaction(updated)
            scheduleAutoCloudBackup()
        }
    }

    fun deleteTransaction(transactionId: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(transactionId)
            scheduleAutoCloudBackup()
        }
    }

    // --- Budgets ---

    fun setMonthlyBudget(budgetCents: Long) {
        val safe = budgetCents.coerceAtLeast(0L)
        appPrefs.monthlyBudgetCents = safe
        _monthlyBudgetCents.value = safe
        scheduleAutoCloudBackup()
    }

    fun updateCategoryBudget(categoryId: Long, budgetCents: Long) {
        viewModelScope.launch {
            repository.updateCategoryBudget(categoryId, budgetCents)
            scheduleAutoCloudBackup()
        }
    }

    // --- Accounts ---

    fun updateAccountBalance(accountId: Long, newBalanceCents: Long) {
        viewModelScope.launch {
            repository.setAccountBalance(accountId, newBalanceCents)
            scheduleAutoCloudBackup()
        }
    }

    fun addCustomAccount(
        name: String,
        type: AccountType,
        balanceCents: Long,
        colorInt: Int,
        onCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = repository.addCustomAccount(name, type, balanceCents, colorInt)
            onCreated(id)
            scheduleAutoCloudBackup()
        }
    }

    fun updateAccount(account: AccountEntity) {
        viewModelScope.launch {
            repository.updateAccount(account)
            scheduleAutoCloudBackup()
        }
    }

    fun deleteAccountIfUnused(accountId: Long, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val deleted = repository.deleteAccountIfUnused(accountId)
            onResult(deleted)
            if (deleted) scheduleAutoCloudBackup()
        }
    }

    fun setInitialAccountBalances(bankCents: Long, cashCents: Long, coinsCents: Long) {
        viewModelScope.launch {
            repository.setAccountBalance(AccountType.BANK.defaultId, bankCents)
            repository.setAccountBalance(AccountType.CASH.defaultId, cashCents)
            repository.setAccountBalance(AccountType.COINS.defaultId, coinsCents)
        }
    }

    // --- Recurring Rules ---

    fun saveRecurringRule(
        existingId: Long = 0L,
        title: String,
        type: TransactionType,
        amountCents: Long,
        accountId: Long,
        toAccountId: Long? = null,
        categoryId: Long,
        note: String = "",
        frequency: RecurringFrequency,
        dayOfPeriod: Int,
        isActive: Boolean = true,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val nextDue = RecurringScheduleMath.computeInitialNextDueMillis(frequency, dayOfPeriod)
            repository.saveRecurringRule(
                RecurringRuleEntity(
                    id = existingId,
                    title = title,
                    type = type,
                    amountCents = amountCents,
                    accountId = accountId,
                    toAccountId = toAccountId,
                    categoryId = categoryId,
                    note = note,
                    frequency = frequency,
                    dayOfPeriod = dayOfPeriod,
                    nextDueMillis = nextDue,
                    isActive = isActive
                )
            )
            onSaved()
        }
    }

    fun setRecurringRuleActive(id: Long, isActive: Boolean) {
        viewModelScope.launch {
            repository.setRecurringRuleActive(id, isActive)
        }
    }

    fun deleteRecurringRule(id: Long) {
        viewModelScope.launch {
            repository.deleteRecurringRule(id)
        }
    }

    fun executeRecurringRuleNow(ruleId: Long, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = repository.executeRecurringRuleNow(ruleId)
            onDone(ok)
        }
    }

    // --- Quick Templates ---

    fun saveQuickTemplate(
        name: String,
        type: TransactionType,
        amountCents: Long,
        accountId: Long,
        toAccountId: Long? = null,
        categoryId: Long,
        note: String = "",
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveQuickTemplate(
                QuickTemplateEntity(
                    name = name,
                    type = type,
                    amountCents = amountCents,
                    accountId = accountId,
                    toAccountId = toAccountId,
                    categoryId = categoryId,
                    note = note
                )
            )
            onSaved()
        }
    }

    fun recordQuickTemplateUsed(templateId: Long) {
        viewModelScope.launch {
            repository.incrementQuickTemplateUsage(templateId)
        }
    }

    fun deleteQuickTemplate(templateId: Long) {
        viewModelScope.launch {
            repository.deleteQuickTemplate(templateId)
        }
    }

    // --- Export / Import ---

    fun exportAllTransactionsCsv(onReady: (csvContent: String, count: Int) -> Unit) {
        viewModelScope.launch {
            val all = repository.getAllTransactionsSnapshot()
            val csv = CsvExporter.buildCsv(all)
            onReady(csv, all.size)
        }
    }

    fun exportFullJsonBackup(onReady: (jsonContent: String, txCount: Int) -> Unit) {
        viewModelScope.launch {
            val payload = repository.buildBackupPayload(_monthlyBudgetCents.value)
            val json = JsonBackupManager.serialize(payload)
            onReady(json, payload.transactions.size)
        }
    }

    fun importFullJsonBackup(
        rawJson: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        viewModelScope.launch {
            val parsed = JsonBackupManager.deserialize(rawJson)
            parsed.fold(
                onSuccess = { payload ->
                    repository.restoreFromBackupPayload(payload)
                    setMonthlyBudget(payload.monthlyBudgetCents)
                    onResult(
                        true,
                        "已還原 ${payload.accounts.size} 個帳戶、${payload.transactions.size} 筆紀錄與 ${payload.recurringRules.size} 筆固定收支"
                    )
                },
                onFailure = { err ->
                    onResult(false, "還原失敗：${err.message ?: "JSON 格式無效"}")
                }
            )
        }
    }

    // --- Cloud Drive Auto Backup & Sync ---

    fun bindCloudBackupUri(
        uri: Uri,
        syncImmediately: Boolean,
        onDone: (success: Boolean, message: String) -> Unit = { _, _ -> }
    ) {
        val ctx = getApplication<Application>()
        CloudBackupManager.takePersistablePermissions(ctx, uri)
        val displayName = CloudBackupManager.queryDisplayName(ctx, uri)

        appPrefs.cloudBackupUri = uri.toString()
        appPrefs.cloudBackupDisplayName = displayName

        _cloudBackupState.value = _cloudBackupState.value.copy(
            boundUri = uri.toString(),
            displayName = displayName,
            lastError = null
        )

        if (syncImmediately) {
            syncToCloudNow(onDone)
        } else {
            onDone(true, "已連結雲端備份檔「$displayName」")
        }
    }

    fun setAutoCloudBackupEnabled(enabled: Boolean) {
        appPrefs.isAutoCloudBackupEnabled = enabled
        _cloudBackupState.value = _cloudBackupState.value.copy(autoSyncEnabled = enabled)
        if (enabled && _cloudBackupState.value.isBound) {
            scheduleAutoCloudBackup()
        }
    }

    fun unbindCloudBackup() {
        autoSyncJob?.cancel()
        val ctx = getApplication<Application>()
        appPrefs.cloudBackupUri?.let { raw ->
            runCatching { CloudBackupManager.releasePersistablePermissions(ctx, Uri.parse(raw)) }
        }
        appPrefs.clearCloudBackupBinding()
        _cloudBackupState.value = CloudBackupUiState(
            boundUri = null,
            displayName = "",
            autoSyncEnabled = appPrefs.isAutoCloudBackupEnabled,
            isSyncing = false,
            lastSyncTimeMillis = 0L,
            lastTxCount = 0,
            lastError = null
        )
    }

    fun syncToCloudNow(
        onDone: (success: Boolean, message: String) -> Unit = { _, _ -> }
    ) {
        val uriStr = _cloudBackupState.value.boundUri
        if (uriStr.isNullOrBlank()) {
            onDone(false, "尚未綁定雲端備份檔案")
            return
        }
        viewModelScope.launch {
            _cloudBackupState.value = _cloudBackupState.value.copy(isSyncing = true, lastError = null)
            val ctx = getApplication<Application>()
            val payload = repository.buildBackupPayload(_monthlyBudgetCents.value)
            val json = JsonBackupManager.serialize(payload)
            val writeResult = CloudBackupManager.writeJsonToUri(ctx, Uri.parse(uriStr), json)

            writeResult.fold(
                onSuccess = {
                    val now = System.currentTimeMillis()
                    appPrefs.lastCloudBackupTimeMillis = now
                    appPrefs.lastCloudBackupTxCount = payload.transactions.size
                    _cloudBackupState.value = _cloudBackupState.value.copy(
                        isSyncing = false,
                        lastSyncTimeMillis = now,
                        lastTxCount = payload.transactions.size,
                        lastError = null
                    )
                    onDone(true, "已備份 ${payload.transactions.size} 筆紀錄至雲端")
                },
                onFailure = { err ->
                    val errMsg = err.message ?: "寫入失敗，請重新綁定雲端檔案"
                    _cloudBackupState.value = _cloudBackupState.value.copy(
                        isSyncing = false,
                        lastError = errMsg
                    )
                    onDone(false, "雲端備份失敗：$errMsg")
                }
            )
        }
    }

    fun inspectBoundCloudBackup(
        onResult: (Result<Pair<CloudBackupSummary, String>>) -> Unit
    ) {
        val uriStr = _cloudBackupState.value.boundUri
        if (uriStr.isNullOrBlank()) {
            onResult(Result.failure(IllegalStateException("尚未綁定雲端備份檔案")))
            return
        }
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val readRes = CloudBackupManager.readJsonFromUri(ctx, Uri.parse(uriStr))
            val inspected = readRes.mapCatching { raw ->
                val summary = CloudBackupManager.inspectBackupSummary(raw).getOrThrow()
                summary to raw
            }
            onResult(inspected)
        }
    }

    private fun scheduleAutoCloudBackup() {
        val current = _cloudBackupState.value
        if (!current.isBound || !current.autoSyncEnabled) return
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch {
            delay(1_500L)
            syncToCloudNow()
        }
    }

    // --- Preferences & Categories ---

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
                    val budgetLabel = if (type == TransactionType.EXPENSE && category.monthlyBudgetCents > 0L) {
                        val pct = ((sum.toDouble() / category.monthlyBudgetCents.toDouble()) * 100.0).toInt()
                        " · 預算 $pct%"
                    } else {
                        ""
                    }
                    ChartBreakdownItem(
                        id = category.id,
                        label = category.name,
                        iconKey = category.iconKey,
                        colorInt = category.colorInt,
                        amountCents = sum,
                        percentage = sum.toFloat() / total.toFloat(),
                        subtitle = "${group.size} 筆$budgetLabel",
                        budgetCents = category.monthlyBudgetCents
                    )
                }
                .sortedByDescending { it.amountCents }
        }

        fun buildAssetBreakdown(accounts: List<AccountEntity>): List<ChartBreakdownItem> {
            val positiveTotal = accounts.sumOf { it.balanceCents.coerceAtLeast(0L) }
            return accounts.map { account ->
                val positiveVal = account.balanceCents.coerceAtLeast(0L)
                val pct = if (positiveTotal > 0L) positiveVal.toFloat() / positiveTotal.toFloat() else 0f
                ChartBreakdownItem(
                    id = account.id,
                    label = account.name,
                    iconKey = account.type.iconKey,
                    colorInt = account.colorInt,
                    amountCents = account.balanceCents,
                    percentage = pct,
                    subtitle = when {
                        account.type.isLiability && account.balanceCents < 0L -> "信用卡待繳（負債）"
                        account.balanceCents < 0L -> "負餘額（不計入正資產比例）"
                        else -> Formatters.formatPercent(pct)
                    }
                )
            }
        }
    }
}
