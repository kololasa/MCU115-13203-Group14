package com.example.accountingprogram.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CloudBackupSummary(
    val exportedAtMillis: Long,
    val accountCount: Int,
    val categoryCount: Int,
    val transactionCount: Int,
    val recurringRuleCount: Int,
    val templateCount: Int
)

object CloudBackupManager {

    const val DEFAULT_CLOUD_FILENAME = "山羌記帳_雲端自動備份.json"

    /**
     * Takes persistent READ+WRITE permissions for a SAF document URI (Google Drive / OneDrive / local cloud sync).
     */
    fun takePersistablePermissions(context: Context, uri: Uri): Boolean {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        return try {
            context.contentResolver.takePersistableUriPermission(uri, flags)
            true
        } catch (_: SecurityException) {
            // Some SAF providers only grant temporary or partial permissions; fallback to best-effort write test
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                true
            } catch (_: Exception) {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun releasePersistablePermissions(context: Context, uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.releasePersistableUriPermission(uri, flags)
        }
    }

    fun queryDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val colIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (colIdx >= 0 && cursor.moveToFirst()) {
                    cursor.getString(colIdx)?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            } ?: DEFAULT_CLOUD_FILENAME
        } catch (_: Exception) {
            DEFAULT_CLOUD_FILENAME
        }
    }

    suspend fun writeJsonToUri(context: Context, uri: Uri, jsonContent: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val outStream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: context.contentResolver.openOutputStream(uri)
                    ?: error("無法開啟雲端備份檔案寫入串流，請重新綁定雲端位置")
                outStream.use { stream ->
                    stream.write(jsonContent.toByteArray(Charsets.UTF_8))
                    stream.flush()
                }
            }
        }

    suspend fun readJsonFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val inStream = context.contentResolver.openInputStream(uri)
                    ?: error("無法讀取雲端備份檔案，請確認權限或重新連結檔案")
                inStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    val text = reader.readText()
                    require(text.isNotBlank()) { "雲端備份檔案為空" }
                    text
                }
            }
        }

    fun inspectBackupSummary(rawJson: String): Result<CloudBackupSummary> {
        return JsonBackupManager.deserialize(rawJson).map { payload ->
            CloudBackupSummary(
                exportedAtMillis = payload.exportedAtMillis,
                accountCount = payload.accounts.size,
                categoryCount = payload.categories.size,
                transactionCount = payload.transactions.size,
                recurringRuleCount = payload.recurringRules.size,
                templateCount = payload.quickTemplates.size
            )
        }
    }

    fun formatSyncTimestamp(millis: Long): String {
        if (millis <= 0L) return "尚未備份"
        return SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date(millis))
    }
}
