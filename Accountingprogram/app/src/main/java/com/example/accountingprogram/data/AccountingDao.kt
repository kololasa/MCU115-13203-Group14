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

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccountsIgnore(accounts: List<AccountEntity>)

    @Query("UPDATE accounts SET balanceCents = balanceCents + :deltaCents WHERE id = :accountId")
    suspend fun adjustAccountBalance(accountId: Long, deltaCents: Long)

    @Query("UPDATE accounts SET balanceCents = :newBalanceCents WHERE id = :accountId")
    suspend fun setAccountBalance(accountId: Long, newBalanceCents: Long)

    // --- Categories ---

    @Query("SELECT * FROM categories WHERE type = :type ORDER BY isCustom ASC, id ASC")
    fun observeCategoriesByType(type: TransactionType): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT COUNT(*) FROM categories WHERE type != 'TRANSFER'")
    suspend fun getNonTransferCategoryCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategoriesIgnore(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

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
    suspend fun getAllTransactionsSnapshot(): List<TransactionWithDetails>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Insert
    suspend fun insertTransactionRaw(transaction: TransactionEntity): Long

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

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactionsRaw()

    @Query("UPDATE accounts SET balanceCents = 0")
    suspend fun resetAllAccountBalancesRaw()

    @Transaction
    suspend fun resetAllAccountingData() {
        deleteAllTransactionsRaw()
        resetAllAccountBalancesRaw()
    }
}
