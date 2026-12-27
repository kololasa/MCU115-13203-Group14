package com.example.accountingprogram.util

import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.data.AccountType
import com.example.accountingprogram.data.CategoryEntity
import com.example.accountingprogram.data.QuickTemplateEntity
import com.example.accountingprogram.data.RecurringFrequency
import com.example.accountingprogram.data.RecurringRuleEntity
import com.example.accountingprogram.data.TransactionEntity
import com.example.accountingprogram.data.TransactionType
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AccountingBackupPayload(
    val version: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val monthlyBudgetCents: Long = 0L,
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val recurringRules: List<RecurringRuleEntity> = emptyList(),
    val quickTemplates: List<QuickTemplateEntity> = emptyList()
)

object JsonBackupManager {

    fun suggestedFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(nowMillis))
        return "山羌記帳_完整備份_$stamp.json"
    }

    fun serialize(payload: AccountingBackupPayload): String {
        val root = JSONObject()
        root.put("app", "Accountingprogram")
        root.put("version", payload.version)
        root.put("exportedAtMillis", payload.exportedAtMillis)
        root.put("monthlyBudgetCents", payload.monthlyBudgetCents)

        val accountsArr = JSONArray()
        for (acc in payload.accounts) {
            accountsArr.put(
                JSONObject().apply {
                    put("id", acc.id)
                    put("type", acc.type.name)
                    put("name", acc.name)
                    put("balanceCents", acc.balanceCents)
                    put("colorInt", acc.colorInt)
                }
            )
        }
        root.put("accounts", accountsArr)

        val categoriesArr = JSONArray()
        for (cat in payload.categories) {
            categoriesArr.put(
                JSONObject().apply {
                    put("id", cat.id)
                    put("name", cat.name)
                    put("type", cat.type.name)
                    put("iconKey", cat.iconKey)
                    put("colorInt", cat.colorInt)
                    put("isCustom", cat.isCustom)
                    put("monthlyBudgetCents", cat.monthlyBudgetCents)
                }
            )
        }
        root.put("categories", categoriesArr)

        val txArr = JSONArray()
        for (tx in payload.transactions) {
            txArr.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("type", tx.type.name)
                    put("amountCents", tx.amountCents)
                    put("accountId", tx.accountId)
                    put("categoryId", tx.categoryId)
                    put("note", tx.note)
                    put("timestampMillis", tx.timestampMillis)
                    if (tx.toAccountId != null) put("toAccountId", tx.toAccountId)
                    if (!tx.invoiceNumber.isNullOrBlank()) put("invoiceNumber", tx.invoiceNumber)
                }
            )
        }
        root.put("transactions", txArr)

        val rulesArr = JSONArray()
        for (rule in payload.recurringRules) {
            rulesArr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("title", rule.title)
                    put("type", rule.type.name)
                    put("amountCents", rule.amountCents)
                    put("accountId", rule.accountId)
                    if (rule.toAccountId != null) put("toAccountId", rule.toAccountId)
                    put("categoryId", rule.categoryId)
                    put("note", rule.note)
                    put("frequency", rule.frequency.name)
                    put("dayOfPeriod", rule.dayOfPeriod)
                    put("nextDueMillis", rule.nextDueMillis)
                    put("isActive", rule.isActive)
                }
            )
        }
        root.put("recurringRules", rulesArr)

        val tplArr = JSONArray()
        for (tpl in payload.quickTemplates) {
            tplArr.put(
                JSONObject().apply {
                    put("id", tpl.id)
                    put("name", tpl.name)
                    put("type", tpl.type.name)
                    put("amountCents", tpl.amountCents)
                    put("accountId", tpl.accountId)
                    if (tpl.toAccountId != null) put("toAccountId", tpl.toAccountId)
                    put("categoryId", tpl.categoryId)
                    put("note", tpl.note)
                    put("usageCount", tpl.usageCount)
                }
            )
        }
        root.put("quickTemplates", tplArr)

        return root.toString(2)
    }

    fun deserialize(rawJson: String): Result<AccountingBackupPayload> = runCatching {
        val root = JSONObject(rawJson)
        val version = root.optInt("version", 1)
        val exportedAt = root.optLong("exportedAtMillis", System.currentTimeMillis())
        val monthlyBudget = root.optLong("monthlyBudgetCents", 0L).coerceAtLeast(0L)

        val accounts = mutableListOf<AccountEntity>()
        val accountsArr = root.getJSONArray("accounts")
        for (i in 0 until accountsArr.length()) {
            val obj = accountsArr.getJSONObject(i)
            val type = runCatching { AccountType.valueOf(obj.getString("type")) }
                .getOrDefault(AccountType.BANK)
            accounts.add(
                AccountEntity(
                    id = obj.getLong("id"),
                    type = type,
                    name = obj.getString("name"),
                    balanceCents = obj.optLong("balanceCents", 0L),
                    colorInt = obj.optInt("colorInt", type.colorHex)
                )
            )
        }
        require(accounts.isNotEmpty()) { "備份檔缺少帳戶資料" }

        val categories = mutableListOf<CategoryEntity>()
        val categoriesArr = root.getJSONArray("categories")
        for (i in 0 until categoriesArr.length()) {
            val obj = categoriesArr.getJSONObject(i)
            categories.add(
                CategoryEntity(
                    id = obj.getLong("id"),
                    name = obj.getString("name"),
                    type = TransactionType.valueOf(obj.getString("type")),
                    iconKey = obj.optString("iconKey", "other"),
                    colorInt = obj.optInt("colorInt", 0xFF9E9286.toInt()),
                    isCustom = obj.optBoolean("isCustom", false),
                    monthlyBudgetCents = obj.optLong("monthlyBudgetCents", 0L).coerceAtLeast(0L)
                )
            )
        }
        require(categories.isNotEmpty()) { "備份檔缺少分類資料" }

        val validAccountIds = accounts.map { it.id }.toHashSet()
        val validCategoryIds = categories.map { it.id }.toHashSet()

        val transactions = mutableListOf<TransactionEntity>()
        val txArr = root.optJSONArray("transactions") ?: JSONArray()
        for (i in 0 until txArr.length()) {
            val obj = txArr.getJSONObject(i)
            val accountId = obj.getLong("accountId")
            val categoryId = obj.getLong("categoryId")
            val toAccountId = if (obj.has("toAccountId") && !obj.isNull("toAccountId")) {
                obj.getLong("toAccountId").takeIf { it in validAccountIds }
            } else {
                null
            }
            if (accountId !in validAccountIds || categoryId !in validCategoryIds) continue
            transactions.add(
                TransactionEntity(
                    id = obj.optLong("id", 0L),
                    type = TransactionType.valueOf(obj.getString("type")),
                    amountCents = obj.getLong("amountCents").coerceAtLeast(0L),
                    accountId = accountId,
                    categoryId = categoryId,
                    note = obj.optString("note", ""),
                    timestampMillis = obj.getLong("timestampMillis"),
                    toAccountId = toAccountId,
                    invoiceNumber = obj.optString("invoiceNumber", "").takeIf { it.isNotBlank() }
                )
            )
        }

        val rules = mutableListOf<RecurringRuleEntity>()
        val rulesArr = root.optJSONArray("recurringRules") ?: JSONArray()
        for (i in 0 until rulesArr.length()) {
            val obj = rulesArr.getJSONObject(i)
            val accountId = obj.getLong("accountId")
            val categoryId = obj.getLong("categoryId")
            if (accountId !in validAccountIds || categoryId !in validCategoryIds) continue
            val toAccountId = if (obj.has("toAccountId") && !obj.isNull("toAccountId")) {
                obj.getLong("toAccountId").takeIf { it in validAccountIds }
            } else {
                null
            }
            rules.add(
                RecurringRuleEntity(
                    id = obj.optLong("id", 0L),
                    title = obj.getString("title"),
                    type = TransactionType.valueOf(obj.getString("type")),
                    amountCents = obj.getLong("amountCents").coerceAtLeast(0L),
                    accountId = accountId,
                    toAccountId = toAccountId,
                    categoryId = categoryId,
                    note = obj.optString("note", ""),
                    frequency = runCatching { RecurringFrequency.valueOf(obj.getString("frequency")) }
                        .getOrDefault(RecurringFrequency.MONTHLY),
                    dayOfPeriod = obj.optInt("dayOfPeriod", 1),
                    nextDueMillis = obj.getLong("nextDueMillis"),
                    isActive = obj.optBoolean("isActive", true)
                )
            )
        }

        val templates = mutableListOf<QuickTemplateEntity>()
        val tplArr = root.optJSONArray("quickTemplates") ?: JSONArray()
        for (i in 0 until tplArr.length()) {
            val obj = tplArr.getJSONObject(i)
            val accountId = obj.getLong("accountId")
            val categoryId = obj.getLong("categoryId")
            if (accountId !in validAccountIds || categoryId !in validCategoryIds) continue
            val toAccountId = if (obj.has("toAccountId") && !obj.isNull("toAccountId")) {
                obj.getLong("toAccountId").takeIf { it in validAccountIds }
            } else {
                null
            }
            templates.add(
                QuickTemplateEntity(
                    id = obj.optLong("id", 0L),
                    name = obj.getString("name"),
                    type = TransactionType.valueOf(obj.getString("type")),
                    amountCents = obj.getLong("amountCents").coerceAtLeast(0L),
                    accountId = accountId,
                    toAccountId = toAccountId,
                    categoryId = categoryId,
                    note = obj.optString("note", ""),
                    usageCount = obj.optInt("usageCount", 0)
                )
            )
        }

        AccountingBackupPayload(
            version = version,
            exportedAtMillis = exportedAt,
            monthlyBudgetCents = monthlyBudget,
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            recurringRules = rules,
            quickTemplates = templates
        )
    }
}
