package com.example.accountingprogram.ui.settings

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.accountingprogram.R
import com.example.accountingprogram.databinding.FragmentSettingsBinding
import com.example.accountingprogram.reminder.AppPreferences
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.components.showMuntjacBudgetSheet
import com.example.accountingprogram.ui.components.showMuntjacConfirmSheet
import com.example.accountingprogram.ui.components.showMuntjacThemePickerSheet
import com.example.accountingprogram.ui.invoice.InvoiceCheckerBottomSheet
import com.example.accountingprogram.ui.recurring.RecurringTransactionsBottomSheet
import com.example.accountingprogram.util.CsvExporter
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.InvoicePeriod
import com.example.accountingprogram.util.JsonBackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: AccountingViewModel
    private var pendingCsvContent: String? = null
    private var pendingCsvCount: Int = 0
    private var pendingJsonContent: String? = null
    private var pendingJsonTxCount: Int = 0

    private val createCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        val content = pendingCsvContent
        val count = pendingCsvCount
        pendingCsvContent = null
        pendingCsvCount = 0

        if (uri == null || content == null) return@registerForActivityResult
        writeTextToUri(uri, content) { ok ->
            if (ok) {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.export_csv_success, count),
                    Toast.LENGTH_LONG
                ).show()
            } else {
                Toast.makeText(requireContext(), R.string.export_csv_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val createJsonLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val content = pendingJsonContent
        val count = pendingJsonTxCount
        pendingJsonContent = null
        pendingJsonTxCount = 0

        if (uri == null || content == null) return@registerForActivityResult
        writeTextToUri(uri, content) { ok ->
            val msg = if (ok) "已成功匯出完整 JSON 備份（含 $count 筆紀錄）" else "匯出 JSON 備份失敗"
            Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
        }
    }

    private val openJsonLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        readJsonAndConfirmRestore(uri)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(requireActivity())[AccountingViewModel::class.java]

        binding.rowReminderSettings.setOnClickListener {
            if (parentFragmentManager.findFragmentByTag(ReminderSettingsBottomSheet.TAG) == null) {
                ReminderSettingsBottomSheet.newInstance()
                    .show(parentFragmentManager, ReminderSettingsBottomSheet.TAG)
            }
        }

        binding.rowInitialSetup.setOnClickListener {
            if (parentFragmentManager.findFragmentByTag(InitialSetupBottomSheet.TAG) == null) {
                InitialSetupBottomSheet.newInstance(showCloseButton = true)
                    .show(parentFragmentManager, InitialSetupBottomSheet.TAG)
            }
        }

        binding.rowMonthlyBudget.setOnClickListener {
            showBudgetSheet()
        }

        binding.rowCategoryBudgets.setOnClickListener {
            if (parentFragmentManager.findFragmentByTag(CategoryBudgetsBottomSheet.TAG) == null) {
                CategoryBudgetsBottomSheet.newInstance()
                    .show(parentFragmentManager, CategoryBudgetsBottomSheet.TAG)
            }
        }

        binding.rowRecurringRules.setOnClickListener {
            if (parentFragmentManager.findFragmentByTag(RecurringTransactionsBottomSheet.TAG) == null) {
                RecurringTransactionsBottomSheet.newInstance()
                    .show(parentFragmentManager, RecurringTransactionsBottomSheet.TAG)
            }
        }

        binding.rowInvoiceChecker.setOnClickListener {
            if (parentFragmentManager.findFragmentByTag(InvoiceCheckerBottomSheet.TAG) == null) {
                InvoiceCheckerBottomSheet.newInstance()
                    .show(parentFragmentManager, InvoiceCheckerBottomSheet.TAG)
            }
        }

        binding.rowThemeMode.setOnClickListener {
            showThemePickerSheet()
        }

        binding.rowCloudBackup.setOnClickListener {
            if (parentFragmentManager.findFragmentByTag(CloudBackupBottomSheet.TAG) == null) {
                CloudBackupBottomSheet.newInstance()
                    .show(parentFragmentManager, CloudBackupBottomSheet.TAG)
            }
        }

        binding.rowExportCsv.setOnClickListener {
            startCsvExport()
        }

        binding.rowExportJson.setOnClickListener {
            startJsonExport()
        }

        binding.rowImportJson.setOnClickListener {
            openJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }

        binding.rowResetData.setOnClickListener {
            showResetConfirmSheet()
        }

        updateThemeLabel()
        observeState()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.reminderState.collect { reminder ->
                        binding.tvSettingsReminderStatus.text = if (reminder.enabled) {
                            getString(R.string.reminder_status_on, reminder.formattedTime)
                        } else {
                            getString(R.string.reminder_status_off)
                        }
                        val colorRes = if (reminder.enabled) R.color.brand_primary else R.color.text_secondary
                        binding.tvSettingsReminderStatus.setTextColor(
                            ContextCompat.getColor(requireContext(), colorRes)
                        )
                    }
                }
                launch {
                    viewModel.totalAssetsCents.collect { total ->
                        binding.tvSettingsAssetsSummary.text =
                            "目前淨資產 ${Formatters.formatCurrency(total)}"
                    }
                }
                launch {
                    viewModel.monthlyBudgetCents.collect { budget ->
                        binding.tvSettingsBudgetValue.text = if (budget > 0L) {
                            "每月上限 ${Formatters.formatCurrency(budget)}"
                        } else {
                            getString(R.string.budget_not_set)
                        }
                    }
                }
                launch {
                    viewModel.expenseCategories.collect { cats ->
                        val configured = cats.count { it.monthlyBudgetCents > 0L }
                        binding.tvSettingsCategoryBudgets.text = if (configured > 0) {
                            "已為 $configured 個分類設定預算上限"
                        } else {
                            "針對飲食、購物等分類設定上限"
                        }
                    }
                }
                launch {
                    viewModel.recurringRules.collect { rules ->
                        val activeCount = rules.count { it.rule.isActive }
                        binding.tvSettingsRecurringSummary.text = if (rules.isNotEmpty()) {
                            "共 ${rules.size} 筆規則（$activeCount 筆啟用自動入帳）"
                        } else {
                            "設定房租、訂閱與薪資自動入帳"
                        }
                    }
                }
                launch {
                    viewModel.allTransactions.collect { all ->
                        val curPeriod = InvoicePeriod.fromTimestamp()
                        val count = all.count {
                            !it.transaction.invoiceNumber.isNullOrBlank() &&
                                curPeriod.containsTimestamp(it.transaction.timestampMillis)
                        }
                        binding.tvSettingsInvoiceSummary.text = if (count > 0) {
                            "${curPeriod.displayLabel} 已記錄 $count 張發票，點擊一鍵對獎"
                        } else {
                            "依雙月期別自動比對記帳中的發票號碼"
                        }
                    }
                }
                launch {
                    viewModel.cloudBackupState.collect { cloud ->
                        binding.tvSettingsCloudStatus.text = when {
                            !cloud.isBound -> "尚未綁定 · 支援 Google 雲端硬碟自動同步"
                            cloud.isSyncing -> "正在同步至雲端…"
                            cloud.lastSyncTimeMillis > 0L ->
                                "${if (cloud.autoSyncEnabled) "自動同步中" else "已綁定"} · 上次 ${cloud.formattedLastSync}"
                            else -> "已綁定 ${cloud.displayName}"
                        }
                        val colorRes = if (cloud.isBound) R.color.income_color else R.color.text_secondary
                        binding.tvSettingsCloudStatus.setTextColor(
                            ContextCompat.getColor(requireContext(), colorRes)
                        )
                    }
                }
            }
        }
    }

    private fun startCsvExport() {
        viewModel.exportAllTransactionsCsv { csv, count ->
            if (!isAdded) return@exportAllTransactionsCsv
            if (count == 0) {
                Toast.makeText(requireContext(), R.string.export_csv_empty, Toast.LENGTH_SHORT).show()
                return@exportAllTransactionsCsv
            }
            pendingCsvContent = csv
            pendingCsvCount = count
            createCsvLauncher.launch(CsvExporter.suggestedFileName())
        }
    }

    private fun startJsonExport() {
        viewModel.exportFullJsonBackup { json, txCount ->
            if (!isAdded) return@exportFullJsonBackup
            pendingJsonContent = json
            pendingJsonTxCount = txCount
            createJsonLauncher.launch(JsonBackupManager.suggestedFileName())
        }
    }

    private fun readJsonAndConfirmRestore(uri: Uri) {
        val appCtx = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val raw = withContext(Dispatchers.IO) {
                try {
                    appCtx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
            }
            if (!isAdded) return@launch
            if (raw.isNullOrBlank()) {
                Toast.makeText(requireContext(), "無法讀取所選檔案", Toast.LENGTH_SHORT).show()
                return@launch
            }
            showMuntjacConfirmSheet(
                title = "確定還原 JSON 備份？",
                message = "還原將會以備份檔內容覆蓋目前的帳戶、分類、明細、固定收支與範本，確定要繼續嗎？",
                confirmText = "確定還原",
                isDestructive = true
            ) {
                viewModel.importFullJsonBackup(raw) { _, message ->
                    if (isAdded) {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun writeTextToUri(uri: Uri, content: String, onDone: (Boolean) -> Unit) {
        val appCtx = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    appCtx.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            if (isAdded) onDone(ok)
        }
    }

    private fun showBudgetSheet() {
        val ctx = requireContext()
        showMuntjacBudgetSheet(
            title = getString(R.string.budget_dialog_title),
            currentBudgetCents = viewModel.monthlyBudgetCents.value
        ) { cents ->
            viewModel.setMonthlyBudget(cents)
            val msg = if (cents == 0L) R.string.budget_cleared_toast else R.string.budget_saved_toast
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateThemeLabel() {
        val labelRes = when (viewModel.getThemeMode()) {
            AppPreferences.THEME_LIGHT -> R.string.theme_light
            AppPreferences.THEME_DARK -> R.string.theme_dark
            else -> R.string.theme_system
        }
        binding.tvSettingsThemeValue.setText(labelRes)
    }

    private fun showThemePickerSheet() {
        showMuntjacThemePickerSheet(
            currentMode = viewModel.getThemeMode().coerceIn(0, 2)
        ) { selectedMode ->
            viewModel.setThemeMode(selectedMode)
            updateThemeLabel()
        }
    }

    private fun showResetConfirmSheet() {
        showMuntjacConfirmSheet(
            title = getString(R.string.settings_reset_confirm_title),
            message = getString(R.string.settings_reset_confirm_message),
            confirmText = "確定重置",
            isDestructive = true
        ) {
            viewModel.resetAllData()
            Toast.makeText(requireContext(), R.string.settings_reset_done, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
