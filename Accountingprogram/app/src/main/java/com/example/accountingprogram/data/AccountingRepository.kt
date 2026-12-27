package com.example.accountingprogram.data

import com.example.accountingprogram.util.AccountingBackupPayload
import com.example.accountingprogram.util.RecurringScheduleMath
import com.example.accountingprogram.util.TaiwanInvoiceMatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AccountingRepository(
    private val dao: AccountingDao
) {
    private val seedMutex = Mutex()
    @Volatile
    private var seeded = false

    fun observeAccounts(): Flow<List<AccountEntity>> = dao.observeAccounts()

    fun observeCategoriesByType(type: TransactionType): Flow<List<CategoryEntity>> =
        dao.observeCategoriesByType(type)

    fun observeAllCategories(): Flow<List<CategoryEntity>> = dao.observeAllCategories()

    fun observeTransactionsInRange(
        startMillis: Long,
        endMillis: Long
    ): Flow<List<TransactionWithDetails>> =
        dao.observeTransactionsInRange(startMillis, endMillis)

    fun observeAllTransactions(): Flow<List<TransactionWithDetails>> =
        dao.observeAllTransactions()

    fun observeRecurringRules(): Flow<List<RecurringRuleWithDetails>> =
        dao.observeRecurringRules()

    fun observeQuickTemplates(): Flow<List<QuickTemplateWithDetails>> =
        dao.observeQuickTemplates()

    suspend fun getAllTransactionsSnapshot(): List<TransactionWithDetails> {
        ensureSeeded()
        return dao.getAllTransactionsSnapshot()
    }

    suspend fun ensureSeeded() {
        if (seeded) return
        seedMutex.withLock {
            if (seeded) return
            dao.insertAccountsIgnore(defaultAccounts())
            if (dao.getNonTransferCategoryCount() == 0) {
                dao.insertCategoriesIgnore(defaultCategories())
            }
            // Always ensure built-in Transfer category exists (also covers v1 -> v2 upgrades)
            dao.insertCategoriesIgnore(listOf(transferCategory()))
            seeded = true
        }
    }

    // --- Transactions ---

    suspend fun addTransaction(
        type: TransactionType,
        amountCents: Long,
        accountId: Long,
        categoryId: Long,
        note: String,
        timestampMillis: Long,
        toAccountId: Long? = null,
        invoiceNumber: String? = null
    ): Long {
        ensureSeeded()
        val effectiveCategoryId = if (type == TransactionType.TRANSFER) {
            TRANSFER_CATEGORY_ID
        } else {
            categoryId
        }
        val cleanInvoice = if (type == TransactionType.EXPENSE) {
            TaiwanInvoiceMatcher.normalize(invoiceNumber)
        } else {
            null
        }
        val entity = TransactionEntity(
            type = type,
            amountCents = amountCents,
            accountId = accountId,
            categoryId = effectiveCategoryId,
            note = note.trim(),
            timestampMillis = timestampMillis,
            toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null,
            invoiceNumber = cleanInvoice
        )
        return dao.insertTransactionAndUpdateBalance(entity)
    }

    suspend fun restoreTransaction(transaction: TransactionEntity): Long {
        ensureSeeded()
        return dao.insertTransactionAndUpdateBalance(transaction.copy(id = 0L))
    }

    suspend fun updateTransaction(updated: TransactionEntity) {
        ensureSeeded()
        val normalized = if (updated.type == TransactionType.TRANSFER) {
            updated.copy(
                categoryId = TRANSFER_CATEGORY_ID,
                note = updated.note.trim(),
                invoiceNumber = null
            )
        } else {
            updated.copy(
                toAccountId = null,
                note = updated.note.trim(),
                invoiceNumber = if (updated.type == TransactionType.EXPENSE) {
                    TaiwanInvoiceMatcher.normalize(updated.invoiceNumber)
                } else {
                    null
                }
            )
        }
        dao.updateTransactionAndAdjustBalances(normalized)
    }

    suspend fun deleteTransaction(transactionId: Long) {
        ensureSeeded()
        dao.deleteTransactionAndRevertBalance(transactionId)
    }

    // --- Accounts ---

    suspend fun setAccountBalance(accountId: Long, newBalanceCents: Long) {
        ensureSeeded()
        dao.setAccountBalance(accountId, newBalanceCents)
    }

    suspend fun addCustomAccount(
        name: String,
        type: AccountType,
        balanceCents: Long,
        colorInt: Int
    ): Long {
        ensureSeeded()
        val nextId = (dao.getMaxAccountId().coerceAtLeast(10L)) + 1L
        val entity = AccountEntity(
            id = nextId,
            type = type,
            name = name.trim(),
            balanceCents = balanceCents,
            colorInt = colorInt
        )
        dao.upsertAccount(entity)
        return nextId
    }

    suspend fun updateAccount(account: AccountEntity) {
        ensureSeeded()
        dao.updateAccount(account.copy(name = account.name.trim()))
    }

    /**
     * Deletes an account only if it is a custom account (id > 3) and has zero transactions.
     * Returns true if deleted, false if blocked by existing transactions or default protection.
     */
    suspend fun deleteAccountIfUnused(accountId: Long): Boolean {
        ensureSeeded()
        if (accountId in 1L..3L) return false
        val txCount = dao.countTransactionsForAccount(accountId)
        if (txCount > 0) return false
        dao.deleteAccountById(accountId)
        return true
    }

    // --- Categories ---

    suspend fun addCustomCategory(
        name: String,
        type: TransactionType,
        iconKey: String,
        colorInt: Int
    ): Long {
        ensureSeeded()
        return dao.insertCategory(
            CategoryEntity(
                name = name.trim(),
                type = type,
                iconKey = iconKey,
                colorInt = colorInt,
                isCustom = true
            )
        )
    }

    suspend fun updateCategoryBudget(categoryId: Long, budgetCents: Long) {
        ensureSeeded()
        dao.updateCategoryBudget(categoryId, budgetCents.coerceAtLeast(0L))
    }

    // --- Recurring Rules ---

    suspend fun saveRecurringRule(rule: RecurringRuleEntity): Long {
        ensureSeeded()
        val normalizedCategoryId = if (rule.type == TransactionType.TRANSFER) {
            TRANSFER_CATEGORY_ID
        } else {
            rule.categoryId
        }
        return dao.upsertRecurringRule(
            rule.copy(
                title = rule.title.trim(),
                note = rule.note.trim(),
                categoryId = normalizedCategoryId,
                toAccountId = if (rule.type == TransactionType.TRANSFER) rule.toAccountId else null
            )
        )
    }

    suspend fun setRecurringRuleActive(id: Long, isActive: Boolean) {
        ensureSeeded()
        dao.setRecurringRuleActive(id, isActive)
    }

    suspend fun deleteRecurringRule(id: Long) {
        ensureSeeded()
        dao.deleteRecurringRuleById(id)
    }

    /**
     * Executes any active recurring rules whose nextDueMillis <= [nowMillis].
     * Caps catch-up iterations per rule to 12 to prevent runaway loops if device clock jumps.
     * Returns total number of auto-posted transactions.
     */
    suspend fun processDueRecurringRules(nowMillis: Long = System.currentTimeMillis()): Int {
        ensureSeeded()
        val dueRules = dao.getDueRecurringRules(nowMillis)
        var postedCount = 0
        for (rule in dueRules) {
            var dueAt = rule.nextDueMillis
            var steps = 0
            while (dueAt <= nowMillis && steps < 12) {
                val txNote = rule.note.ifBlank { "${rule.title}（固定自動入帳）" }
                addTransaction(
                    type = rule.type,
                    amountCents = rule.amountCents,
                    accountId = rule.accountId,
                    categoryId = rule.categoryId,
                    note = txNote,
                    timestampMillis = dueAt,
                    toAccountId = rule.toAccountId
                )
                postedCount++
                steps++
                dueAt = RecurringScheduleMath.advanceNextDueMillis(
                    currentDueMillis = dueAt,
                    frequency = rule.frequency,
                    dayOfPeriod = rule.dayOfPeriod
                )
            }
            if (steps > 0) {
                dao.updateRecurringRuleNextDue(rule.id, dueAt)
            }
        }
        return postedCount
    }

    /**
     * Posts a recurring rule immediately at [nowMillis] without skipping its scheduled cadence.
     */
    suspend fun executeRecurringRuleNow(ruleId: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        ensureSeeded()
        val rule = dao.getRecurringRuleById(ruleId) ?: return false
        val txNote = rule.note.ifBlank { "${rule.title}（固定入帳）" }
        addTransaction(
            type = rule.type,
            amountCents = rule.amountCents,
            accountId = rule.accountId,
            categoryId = rule.categoryId,
            note = txNote,
            timestampMillis = nowMillis,
            toAccountId = rule.toAccountId
        )
        return true
    }

    // --- Quick Templates ---

    suspend fun saveQuickTemplate(template: QuickTemplateEntity): Long {
        ensureSeeded()
        val normalizedCategoryId = if (template.type == TransactionType.TRANSFER) {
            TRANSFER_CATEGORY_ID
        } else {
            template.categoryId
        }
        return dao.upsertQuickTemplate(
            template.copy(
                name = template.name.trim(),
                note = template.note.trim(),
                categoryId = normalizedCategoryId,
                toAccountId = if (template.type == TransactionType.TRANSFER) template.toAccountId else null
            )
        )
    }

    suspend fun incrementQuickTemplateUsage(id: Long) {
        ensureSeeded()
        dao.incrementQuickTemplateUsage(id)
    }

    suspend fun deleteQuickTemplate(id: Long) {
        ensureSeeded()
        dao.deleteQuickTemplateById(id)
    }

    // --- Reset & JSON Backup ---

    suspend fun resetAllAccountingData() {
        ensureSeeded()
        dao.resetAllAccountingData()
    }

    suspend fun buildBackupPayload(monthlyBudgetCents: Long): AccountingBackupPayload {
        ensureSeeded()
        return AccountingBackupPayload(
            version = 1,
            exportedAtMillis = System.currentTimeMillis(),
            monthlyBudgetCents = monthlyBudgetCents,
            accounts = dao.getAllAccountsSnapshot(),
            categories = dao.getAllCategoriesSnapshot(),
            transactions = dao.getAllTransactionsSnapshot().map { it.transaction },
            recurringRules = dao.getAllRecurringRulesSnapshot(),
            quickTemplates = dao.getAllQuickTemplatesSnapshot()
        )
    }

    suspend fun restoreFromBackupPayload(payload: AccountingBackupPayload) {
        val safeAccounts = if (payload.accounts.isEmpty()) defaultAccounts() else payload.accounts
        val safeCategories = if (payload.categories.isEmpty()) {
            defaultCategories() + transferCategory()
        } else {
            val hasTransfer = payload.categories.any { it.id == TRANSFER_CATEGORY_ID }
            if (hasTransfer) payload.categories else payload.categories + transferCategory()
        }
        dao.replaceAllFromBackup(
            accounts = safeAccounts,
            categories = safeCategories,
            transactions = payload.transactions,
            recurringRules = payload.recurringRules,
            quickTemplates = payload.quickTemplates
        )
        seeded = true
    }

    companion object {
        const val TRANSFER_CATEGORY_ID = 17L

        fun transferCategory(): CategoryEntity = CategoryEntity(
            id = TRANSFER_CATEGORY_ID,
            name = "帳戶轉帳",
            type = TransactionType.TRANSFER,
            iconKey = "transfer",
            colorInt = 0xFF7B87B8.toInt(),
            isCustom = false
        )

        fun defaultAccounts(): List<AccountEntity> = listOf(
            AccountEntity(
                id = AccountType.BANK.defaultId,
                type = AccountType.BANK,
                name = AccountType.BANK.displayName,
                balanceCents = 0L,
                colorInt = AccountType.BANK.colorHex
            ),
            AccountEntity(
                id = AccountType.CASH.defaultId,
                type = AccountType.CASH,
                name = AccountType.CASH.displayName,
                balanceCents = 0L,
                colorInt = AccountType.CASH.colorHex
            ),
            AccountEntity(
                id = AccountType.COINS.defaultId,
                type = AccountType.COINS,
                name = AccountType.COINS.displayName,
                balanceCents = 0L,
                colorInt = AccountType.COINS.colorHex
            )
        )

        fun defaultCategories(): List<CategoryEntity> = listOf(
            CategoryEntity(1L, "飲食", TransactionType.EXPENSE, "food", 0xFFD97264.toInt()),
            CategoryEntity(2L, "飲品", TransactionType.EXPENSE, "coffee", 0xFFD99559.toInt()),
            CategoryEntity(3L, "交通", TransactionType.EXPENSE, "transport", 0xFF5E8EB5.toInt()),
            CategoryEntity(4L, "購物", TransactionType.EXPENSE, "shopping", 0xFFD47B92.toInt()),
            CategoryEntity(5L, "娛樂", TransactionType.EXPENSE, "entertainment", 0xFF947EB5.toInt()),
            CategoryEntity(6L, "日用", TransactionType.EXPENSE, "daily", 0xFF5BA396.toInt()),
            CategoryEntity(7L, "居家", TransactionType.EXPENSE, "home", 0xFF7B87B8.toInt()),
            CategoryEntity(8L, "醫療", TransactionType.EXPENSE, "medical", 0xFF63A3B8.toInt()),
            CategoryEntity(9L, "教育", TransactionType.EXPENSE, "education", 0xFF88A866.toInt()),
            CategoryEntity(10L, "其他", TransactionType.EXPENSE, "other", 0xFF9E9286.toInt()),
            CategoryEntity(11L, "薪資", TransactionType.INCOME, "salary", 0xFF4E9A74.toInt()),
            CategoryEntity(12L, "獎金", TransactionType.INCOME, "bonus", 0xFFD99B4E.toInt()),
            CategoryEntity(13L, "投資", TransactionType.INCOME, "investment", 0xFF5B8FB9.toInt()),
            CategoryEntity(14L, "零用錢", TransactionType.INCOME, "allowance", 0xFFA682B8.toInt()),
            CategoryEntity(15L, "兼職", TransactionType.INCOME, "parttime", 0xFF5BA396.toInt()),
            CategoryEntity(16L, "其他收入", TransactionType.INCOME, "other", 0xFF9E9286.toInt())
        )
    }
}
