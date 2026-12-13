package com.example.accountingprogram.util

import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.data.TransactionWithDetails
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExporter {

    private const val UTF8_BOM = "\uFEFF"

    fun buildCsv(transactions: List<TransactionWithDetails>): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.appendLine("日期,類型,分類,轉出/所屬帳戶,轉入帳戶,金額,備註")

        for (item in transactions) {
            val tx = item.transaction
            val dateStr = dateFormat.format(Date(tx.timestampMillis))
            val typeStr = when (tx.type) {
                TransactionType.EXPENSE -> "支出"
                TransactionType.INCOME -> "收入"
                TransactionType.TRANSFER -> "轉帳"
            }
            val categoryStr = item.category.name
            val fromAccountStr = item.account.name
            val toAccountStr = item.toAccount?.name.orEmpty()
            val amountStr = Formatters.formatEditableAmount(tx.amountCents)
            val noteStr = tx.note

            val columns = listOf(
                dateStr,
                typeStr,
                categoryStr,
                fromAccountStr,
                toAccountStr,
                amountStr,
                noteStr
            )
            sb.appendLine(columns.joinToString(",") { escapeCsvField(it) })
        }
        return sb.toString()
    }

    fun suggestedFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val dateStr = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMillis))
        return "簡單記帳_$dateStr.csv"
    }

    internal fun escapeCsvField(raw: String): String {
        val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        return if (needsQuotes) {
            "\"${raw.replace("\"", "\"\"")}\""
        } else {
            raw
        }
    }
}
