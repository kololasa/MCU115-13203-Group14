package com.example.accountingprogram.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountingDao {

    // --- Accounts ---

    @Query("SELECT * FROM accounts ORDER BY id ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY id ASC")
    suspend fun getAllAccountsSnapshot(): List<AccountEntity>

    @Query("SELECT COALESCE(MAX(id), 0) FROM accounts")
    suspend fun getMaxAccountId(): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccountsIgnore(accounts: List<AccountEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AccountEntity): Long

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :accountId OR toAccountId = :accountId")
    suspend fun countTransactionsForAccount(accountId: Long): Int

    @Query("DELETE FROM accounts WHERE id = :accountId")
    suspend fun deleteAccountById(accountId: Long)

    @Query("UPDATE accounts SET balanceCents = balanceCents + :deltaCents WHERE id = :accountId")
    suspend fun adjustAccountBalance(accountId: Long, deltaCents: Long)

    @Query("UPDATE accounts SET balanceCents = :newBalanceCents WHERE id = :accountId")
    suspend fun setAccountBalance(accountId: Long, newBalanceCents: Long)

    // --- Categories ---

    @Query("SELECT * FROM categories WHERE type = :type ORDER BY isCustom ASC, id ASC")
    fun observeCategoriesByType(type: TransactionType): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id ASC")
    suspend fun getAllCategoriesSnapshot(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories WHERE type != 'TRANSFER'")
    suspend fun getNonTransferCategoryCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategoriesIgnore(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Query("UPDATE categories SET monthlyBudgetCents = :budgetCents WHERE id = :categoryId")
    suspend fun updateCategoryBudget(categoryId: Long, budgetCents: Long)

    // --- Transactions ---

    @Transaction
    @Query(
        """
        SELECT * FROM transactions
        WHERE timestampMillis >= :startMillis AND timestampMillis < :endMillis
        ORDER BY timestampMillis DESC, id DESC
        """
    )
    fun observeTransactionsInRange(
        startMillis: Long,
        endMillis: Long
    ): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC, id DESC")
    fun observeAllTransactions(): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query("SELECT * FROM transactions ORDER BY timestampMillis DESC, id DESC")
    suspend fun getAllTransactionsSnapshot(): List<TransactionWithDetails>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Insert
    suspend fun insertTransactionRaw(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactionsReplace(transactions: List<TransactionEntity>)

    @Update
    suspend fun updateTransactionRaw(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionByIdRaw(id: Long)

    @Transaction
    suspend fun insertTransactionAndUpdateBalance(transaction: TransactionEntity): Long {
        val insertedId = insertTransactionRaw(transaction)
        for ((accountId, delta) in BalanceMath.applyDeltas(transaction)) {
            adjustAccountBalance(accountId, delta)
        }
        return insertedId
    }

    @Transaction
    suspend fun updateTransactionAndAdjustBalances(updated: TransactionEntity) {
        val existing = getTransactionById(updated.id) ?: return
        for ((accountId, delta) in BalanceMath.revertDeltas(existing)) {
            adjustAccountBalance(accountId, delta)
        }

        updateTransactionRaw(updated)

        for ((accountId, delta) in BalanceMath.applyDeltas(updated)) {
            adjustAccountBalance(accountId, delta)
        }
    }

    @Transaction
    suspend fun deleteTransactionAndRevertBalance(transactionId: Long) {
        val existing = getTransactionById(transactionId) ?: return
        deleteTransactionByIdRaw(transactionId)
        for ((accountId, delta) in BalanceMath.revertDeltas(existing)) {
            adjustAccountBalance(accountId, delta)
        }
    }

    // --- Recurring Rules ---

    @Transaction
    @Query("SELECT * FROM recurring_rules ORDER BY isActive DESC, nextDueMillis ASC, id ASC")
    fun observeRecurringRules(): Flow<List<RecurringRuleWithDetails>>

    @Query("SELECT * FROM recurring_rules ORDER BY id ASC")
    suspend fun getAllRecurringRulesSnapshot(): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules WHERE isActive = 1 AND nextDueMillis <= :nowMillis ORDER BY nextDueMillis ASC")
    suspend fun getDueRecurringRules(nowMillis: Long): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules WHERE id = :id LIMIT 1")
    suspend fun getRecurringRuleById(id: Long): RecurringRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurringRule(rule: RecurringRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringRulesReplace(rules: List<RecurringRuleEntity>)

    @Query("UPDATE recurring_rules SET isActive = :isActive WHERE id = :id")
    suspend fun setRecurringRuleActive(id: Long, isActive: Boolean)

    @Query("UPDATE recurring_rules SET nextDueMillis = :nextDueMillis WHERE id = :id")
    suspend fun updateRecurringRuleNextDue(id: Long, nextDueMillis: Long)

    @Query("DELETE FROM recurring_rules WHERE id = :id")
    suspend fun deleteRecurringRuleById(id: Long)

    // --- Quick Templates ---

    @Transaction
    @Query("SELECT * FROM quick_templates ORDER BY usageCount DESC, id DESC")
    fun observeQuickTemplates(): Flow<List<QuickTemplateWithDetails>>

    @Query("SELECT * FROM quick_templates ORDER BY id ASC")
    suspend fun getAllQuickTemplatesSnapshot(): List<QuickTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuickTemplate(template: QuickTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuickTemplatesReplace(templates: List<QuickTemplateEntity>)

    @Query("UPDATE quick_templates SET usageCount = usageCount + 1 WHERE id = :id")
    suspend fun incrementQuickTemplateUsage(id: Long)

    @Query("DELETE FROM quick_templates WHERE id = :id")
    suspend fun deleteQuickTemplateById(id: Long)

    // --- Reset & Backup Restore ---

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactionsRaw()

    @Query("DELETE FROM recurring_rules")
    suspend fun deleteAllRecurringRulesRaw()

    @Query("DELETE FROM quick_templates")
    suspend fun deleteAllQuickTemplatesRaw()

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategoriesRaw()

    @Query("DELETE FROM accounts")
    suspend fun deleteAllAccountsRaw()

    @Query("UPDATE accounts SET balanceCents = 0")
    suspend fun resetAllAccountBalancesRaw()

    @Transaction
    suspend fun resetAllAccountingData() {
        deleteAllTransactionsRaw()
        deleteAllRecurringRulesRaw()
        deleteAllQuickTemplatesRaw()
        resetAllAccountBalancesRaw()
    }

    @Transaction
    suspend fun replaceAllFromBackup(
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>,
        recurringRules: List<RecurringRuleEntity>,
        quickTemplates: List<QuickTemplateEntity>
    ) {
        deleteAllTransactionsRaw()
        deleteAllRecurringRulesRaw()
        deleteAllQuickTemplatesRaw()
        deleteAllCategoriesRaw()
        deleteAllAccountsRaw()

        for (account in accounts) {
            upsertAccount(account)
        }
        insertCategoriesIgnore(categories)
        for (cat in categories) {
            insertCategory(cat)
        }
        if (transactions.isNotEmpty()) {
            insertTransactionsReplace(transactions)
        }
        if (recurringRules.isNotEmpty()) {
            insertRecurringRulesReplace(recurringRules)
        }
        if (quickTemplates.isNotEmpty()) {
            insertQuickTemplatesReplace(quickTemplates)
        }
    }
}
