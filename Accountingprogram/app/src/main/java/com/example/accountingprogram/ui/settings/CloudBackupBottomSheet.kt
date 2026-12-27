package com.example.accountingprogram.ui.settings

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.CloudBackupUiState
import com.example.accountingprogram.ui.components.MuntjacPrimaryCta
import com.example.accountingprogram.ui.components.MuntjacSecondaryCta
import com.example.accountingprogram.ui.components.MuntjacSheetFrame
import com.example.accountingprogram.ui.components.showMuntjacConfirmSheet
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.ui.theme.MuntjacShapes
import com.example.accountingprogram.ui.theme.MuntjacTheme
import com.example.accountingprogram.util.CloudBackupManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class CloudBackupBottomSheet : BottomSheetDialogFragment() {

    private lateinit var viewModel: AccountingViewModel

    private val createCloudFileLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null || !isAdded) return@registerForActivityResult
        viewModel.bindCloudBackupUri(uri, syncImmediately = true) { _, message ->
            if (isAdded) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private val linkExistingCloudFileLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null || !isAdded) return@registerForActivityResult
        viewModel.bindCloudBackupUri(uri, syncImmediately = false) { _, message ->
            if (isAdded) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                confirmRestoreFromBoundCloud()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        viewModel = ViewModelProvider(requireActivity())[AccountingViewModel::class.java]
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AccountingTheme {
                    val state by viewModel.cloudBackupState.collectAsState()
                    CloudBackupSheetContent(
                        state = state,
                        onCreateAndBind = {
                            createCloudFileLauncher.launch(CloudBackupManager.DEFAULT_CLOUD_FILENAME)
                        },
                        onLinkExisting = {
                            linkExistingCloudFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onSyncNow = {
                            viewModel.syncToCloudNow { _, message ->
                                if (isAdded) {
                                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        onRestoreFromCloud = { confirmRestoreFromBoundCloud() },
                        onToggleAutoSync = { enabled -> viewModel.setAutoCloudBackupEnabled(enabled) },
                        onUnbind = {
                            showMuntjacConfirmSheet(
                                title = "解除雲端備份綁定？",
                                message = "解除後將停止自動同步（不會刪除您雲端硬碟上已存好的備份檔案），隨時可以重新綁定。",
                                confirmText = "解除綁定",
                                isDestructive = true
                            ) {
                                viewModel.unbindCloudBackup()
                                if (isAdded) {
                                    Toast.makeText(requireContext(), "已解除雲端備份綁定", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    private fun confirmRestoreFromBoundCloud() {
        viewModel.inspectBoundCloudBackup { result ->
            if (!isAdded) return@inspectBoundCloudBackup
            result.fold(
                onSuccess = { (summary, rawJson) ->
                    val syncTime = CloudBackupManager.formatSyncTimestamp(summary.exportedAtMillis)
                    showMuntjacConfirmSheet(
                        title = "從雲端備份還原帳本？",
                        message = "雲端備份時間：$syncTime\n" +
                            "內含 ${summary.accountCount} 個帳戶、${summary.transactionCount} 筆收支紀錄、${summary.recurringRuleCount} 筆固定收支與 ${summary.templateCount} 個常用範本。\n\n" +
                            "還原將會覆蓋目前手機上的帳本資料，確定要繼續嗎？",
                        confirmText = "立即還原",
                        isDestructive = true
                    ) {
                        viewModel.importFullJsonBackup(rawJson) { _, msg ->
                            if (isAdded) {
                                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },
                onFailure = { err ->
                    Toast.makeText(
                        requireContext(),
                        "無法讀取雲端備份：${err.message ?: "請重新連結檔案"}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }
    }

    companion object {
        const val TAG = "CloudBackupBottomSheet"
        fun newInstance(): CloudBackupBottomSheet = CloudBackupBottomSheet()
    }
}

@Composable
fun CloudBackupSheetContent(
    state: CloudBackupUiState,
    onCreateAndBind: () -> Unit,
    onLinkExisting: () -> Unit,
    onSyncNow: () -> Unit,
    onRestoreFromCloud: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onUnbind: () -> Unit
) {
    MuntjacSheetFrame(
        title = "雲端自動備份與同步",
        subtitle = "免申請帳號，直接透過 Google 雲端硬碟／系統雲端空間自動保護帳本",
        headerAction = if (state.isBound) {
            {
                TextButton(onClick = onUnbind) {
                    Text(
                        text = "解除綁定",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MuntjacTheme.colors.expense
                    )
                }
            }
        } else null,
        bottomBar = {
            if (!state.isBound) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MuntjacPrimaryCta(
                        text = "建立並綁定雲端備份檔",
                        onClick = onCreateAndBind
                    )
                    MuntjacSecondaryCta(
                        text = "連結既有雲端備份檔（換機還原）",
                        onClick = onLinkExisting
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MuntjacSecondaryCta(
                        text = "從雲端還原",
                        onClick = onRestoreFromCloud,
                        modifier = Modifier.weight(1f)
                    )
                    MuntjacPrimaryCta(
                        text = if (state.isSyncing) "同步中…" else "立即備份至雲端",
                        enabled = !state.isSyncing,
                        onClick = onSyncNow,
                        modifier = Modifier.weight(1.3f)
                    )
                }
            }
        }
    ) {
        // Cloud Connection Status Hero Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MuntjacShapes.Card,
            color = if (state.isBound) MuntjacTheme.colors.incomeSoft else MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(
                1.dp,
                if (state.isBound) MuntjacTheme.colors.income.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.isBound) MuntjacTheme.colors.income
                                    else MaterialTheme.colorScheme.primary
                                )
                        )
                        Text(
                            text = when {
                                !state.isBound -> "尚未綁定雲端備份檔"
                                state.isSyncing -> "正在同步至雲端…"
                                state.autoSyncEnabled -> "已連線 · 記帳自動同步中"
                                else -> "已連線 · 手動備份模式"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (state.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MuntjacTheme.colors.income
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (state.isBound) {
                    Text(
                        text = "雲端檔案：${state.displayName.ifBlank { CloudBackupManager.DEFAULT_CLOUD_FILENAME }}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (state.lastSyncTimeMillis > 0L) {
                            "上次備份：${state.formattedLastSync}（共 ${state.lastTxCount} 筆明細）"
                        } else {
                            "尚未執行初次同步，點擊下方「立即備份至雲端」"
                        },
                        fontSize = 12.sp,
                        color = MuntjacTheme.colors.secondaryTextAccessible
                    )
                } else {
                    Text(
                        text = "選擇 Google 雲端硬碟、OneDrive 或手機同步資料夾建立一份備份檔。綁定後每次記帳皆可自動更新，換新手機直接連結該檔即可一鍵還原！",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MuntjacTheme.colors.secondaryTextAccessible
                    )
                }

                if (!state.lastError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "上次同步異常：${state.lastError}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MuntjacTheme.colors.expense
                    )
                }
            }
        }

        if (state.isBound) {
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MuntjacShapes.Card,
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "記帳變動時自動同步",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "新增、修改或刪除明細後自動更新雲端備份檔",
                                fontSize = 12.sp,
                                color = MuntjacTheme.colors.secondaryTextAccessible
                            )
                        }
                        Switch(
                            checked = state.autoSyncEnabled,
                            onCheckedChange = onToggleAutoSync
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onCreateAndBind) {
                            Text("更換備份位置", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = onLinkExisting) {
                            Text("改連其他備份檔", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Android Auto Backup System Layer Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MuntjacShapes.Control,
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Android 系統級 Google 雲端備份：已啟用",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "已設定自動涵蓋山羌記帳資料庫（Room）與個人偏好設定，當手機開啟 Google 系統備份時會雙重守護您的資料。",
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    color = MuntjacTheme.colors.secondaryTextAccessible
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, name = "Cloud Backup Bound Light")
@Composable
private fun CloudBackupBoundLightPreview() {
    AccountingTheme(darkTheme = false) {
        CloudBackupSheetContent(
            state = CloudBackupUiState(
                boundUri = "content://com.google.android.apps.docs.storage/document/1",
                displayName = "山羌記帳_雲端自動備份.json",
                autoSyncEnabled = true,
                isSyncing = false,
                lastSyncTimeMillis = 1_765_725_000_000L,
                lastTxCount = 42
            ),
            onCreateAndBind = {},
            onLinkExisting = {},
            onSyncNow = {},
            onRestoreFromCloud = {},
            onToggleAutoSync = {},
            onUnbind = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 390, name = "Cloud Backup Unbound Dark")
@Composable
private fun CloudBackupUnboundDarkPreview() {
    AccountingTheme(darkTheme = true) {
        CloudBackupSheetContent(
            state = CloudBackupUiState(),
            onCreateAndBind = {},
            onLinkExisting = {},
            onSyncNow = {},
            onRestoreFromCloud = {},
            onToggleAutoSync = {},
            onUnbind = {}
        )
    }
}
