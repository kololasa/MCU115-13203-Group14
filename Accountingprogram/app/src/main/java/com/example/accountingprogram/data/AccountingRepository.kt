package com.example.accountingprogram.data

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

    suspend fun addTransaction(
        type: TransactionType,
        amountCents: Long,
        accountId: Long,
        categoryId: Long,
        note: String,
        timestampMillis: Long,
        toAccountId: Long? = null
    ): Long {
        ensureSeeded()
        val effectiveCategoryId = if (type == TransactionType.TRANSFER) {
            TRANSFER_CATEGORY_ID
        } else {
            categoryId
        }
        val entity = TransactionEntity(
            type = type,
            amountCents = amountCents,
            accountId = accountId,
            categoryId = effectiveCategoryId,
            note = note.trim(),
            timestampMillis = timestampMillis,
            toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null
        )
        return dao.insertTransactionAndUpdateBalance(entity)
    }

    suspend fun restoreTransaction(transaction: TransactionEntity): Long {
        ensureSeeded()
        // Insert with id = 0 so Room assigns a fresh primary key safely while restoring balance
        return dao.insertTransactionAndUpdateBalance(transaction.copy(id = 0L))
    }

    suspend fun updateTransaction(updated: TransactionEntity) {
        ensureSeeded()
        val normalized = if (updated.type == TransactionType.TRANSFER) {
            updated.copy(
                categoryId = TRANSFER_CATEGORY_ID,
                note = updated.note.trim()
            )
        } else {
            updated.copy(
                toAccountId = null,
                note = updated.note.trim()
            )
        }
        dao.updateTransactionAndAdjustBalances(normalized)
    }

    suspend fun deleteTransaction(transactionId: Long) {
        ensureSeeded()
        dao.deleteTransactionAndRevertBalance(transactionId)
    }

    suspend fun setAccountBalance(accountId: Long, newBalanceCents: Long) {
        ensureSeeded()
        dao.setAccountBalance(accountId, newBalanceCents)
    }

    suspend fun resetAllAccountingData() {
        ensureSeeded()
        dao.resetAllAccountingData()
    }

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
            // Expense categories (Warm Japanese Morandi Palette)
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
            // Income categories
            CategoryEntity(11L, "薪資", TransactionType.INCOME, "salary", 0xFF4E9A74.toInt()),
            CategoryEntity(12L, "獎金", TransactionType.INCOME, "bonus", 0xFFD99B4E.toInt()),
            CategoryEntity(13L, "投資", TransactionType.INCOME, "investment", 0xFF5B8FB9.toInt()),
            CategoryEntity(14L, "零用錢", TransactionType.INCOME, "allowance", 0xFFA682B8.toInt()),
            CategoryEntity(15L, "兼職", TransactionType.INCOME, "parttime", 0xFF5BA396.toInt()),
            CategoryEntity(16L, "其他收入", TransactionType.INCOME, "other", 0xFF9E9286.toInt())
        )
    }
}
