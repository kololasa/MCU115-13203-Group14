package com.example.accountingprogram.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import androidx.room.TypeConverter

enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER
}

enum class AccountType(val defaultId: Long, val displayName: String, val colorHex: Int) {
    BANK(1L, "銀行存款", 0xFF5B8FB9.toInt()),
    CASH(2L, "實體現金", 0xFF5A9E7C.toInt()),
    COINS(3L, "零錢", 0xFFD99B4E.toInt())
}

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: Long,
    val type: AccountType,
    val name: String,
    val balanceCents: Long = 0L,
    val colorInt: Int
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: TransactionType,
    val iconKey: String,
    val colorInt: Int,
    val isCustom: Boolean = false
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["toAccountId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("accountId"),
        Index("toAccountId"),
        Index("categoryId"),
        Index("timestampMillis")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: TransactionType,
    val amountCents: Long,
    val accountId: Long,
    val categoryId: Long,
    val note: String = "",
    val timestampMillis: Long,
    val toAccountId: Long? = null
)

data class TransactionWithDetails(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "accountId",
        entityColumn = "id"
    )
    val account: AccountEntity,
    @Relation(
        parentColumn = "categoryId",
        entityColumn = "id"
    )
    val category: CategoryEntity,
    @Relation(
        parentColumn = "toAccountId",
        entityColumn = "id"
    )
    val toAccount: AccountEntity? = null
)

class AccountingTypeConverters {
    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun fromAccountType(value: AccountType): String = value.name

    @TypeConverter
    fun toAccountType(value: String): AccountType = AccountType.valueOf(value)
}

object BalanceMath {
    fun signedDeltaCents(type: TransactionType, amountCents: Long): Long {
        require(amountCents >= 0L) { "Amount cents must be non-negative" }
        return when (type) {
            TransactionType.INCOME -> amountCents
            TransactionType.EXPENSE, TransactionType.TRANSFER -> -amountCents
        }
    }

    /**
     * Returns all (accountId, deltaCents) adjustments required to apply [tx].
     * For TRANSFER, deducts from [tx.accountId] and credits [tx.toAccountId].
     */
    fun applyDeltas(tx: TransactionEntity): List<Pair<Long, Long>> {
        require(tx.amountCents >= 0L) { "Amount cents must be non-negative" }
        return when (tx.type) {
            TransactionType.INCOME -> listOf(tx.accountId to tx.amountCents)
            TransactionType.EXPENSE -> listOf(tx.accountId to -tx.amountCents)
            TransactionType.TRANSFER -> {
                val targetId = tx.toAccountId
                if (targetId != null && targetId != tx.accountId) {
                    listOf(
                        tx.accountId to -tx.amountCents,
                        targetId to tx.amountCents
                    )
                } else {
                    emptyList()
                }
            }
        }
    }

    /**
     * Returns the exact inverse deltas to revert [tx] on account balances.
     */
    fun revertDeltas(tx: TransactionEntity): List<Pair<Long, Long>> =
        applyDeltas(tx).map { (accountId, delta) -> accountId to -delta }
}
