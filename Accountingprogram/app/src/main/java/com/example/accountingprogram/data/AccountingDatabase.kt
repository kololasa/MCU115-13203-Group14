package com.example.accountingprogram.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        RecurringRuleEntity::class,
        QuickTemplateEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(AccountingTypeConverters::class)
abstract class AccountingDatabase : RoomDatabase() {

    abstract fun accountingDao(): AccountingDao

    companion object {
        @Volatile
        private var INSTANCE: AccountingDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN toAccountId INTEGER DEFAULT NULL REFERENCES accounts(id) ON DELETE RESTRICT"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_transactions_toAccountId ON transactions(toAccountId)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE categories ADD COLUMN monthlyBudgetCents INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recurring_rules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        type TEXT NOT NULL,
                        amountCents INTEGER NOT NULL,
                        accountId INTEGER NOT NULL,
                        toAccountId INTEGER,
                        categoryId INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        frequency TEXT NOT NULL,
                        dayOfPeriod INTEGER NOT NULL,
                        nextDueMillis INTEGER NOT NULL,
                        isActive INTEGER NOT NULL,
                        FOREIGN KEY(accountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(toAccountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(categoryId) REFERENCES categories(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_rules_accountId ON recurring_rules(accountId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_rules_toAccountId ON recurring_rules(toAccountId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_rules_categoryId ON recurring_rules(categoryId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_rules_nextDueMillis ON recurring_rules(nextDueMillis)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS quick_templates (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        type TEXT NOT NULL,
                        amountCents INTEGER NOT NULL,
                        accountId INTEGER NOT NULL,
                        toAccountId INTEGER,
                        categoryId INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        usageCount INTEGER NOT NULL,
                        FOREIGN KEY(accountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(toAccountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(categoryId) REFERENCES categories(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_quick_templates_accountId ON quick_templates(accountId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_quick_templates_toAccountId ON quick_templates(toAccountId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_quick_templates_categoryId ON quick_templates(categoryId)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN invoiceNumber TEXT DEFAULT NULL"
                )
            }
        }

        fun getInstance(context: Context): AccountingDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AccountingDatabase::class.java,
                    "accounting_program.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
