package com.example.accountingprogram.ui.settings

import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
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
import com.example.accountingprogram.util.CsvExporter
import com.example.accountingprogram.util.Formatters
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: AccountingViewModel
    private var pendingCsvContent: String? = null
    private var pendingCsvCount: Int = 0

    private val createCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        val content = pendingCsvContent
        val count = pendingCsvCount
        pendingCsvContent = null
        pendingCsvCount = 0

        if (uri == null || content == null) return@registerForActivityResult
        writeCsvToUri(uri, content, count)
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
            showBudgetDialog()
        }

        binding.rowThemeMode.setOnClickListener {
            showThemePickerDialog()
        }

        binding.rowExportCsv.setOnClickListener {
            startCsvExport()
        }

        binding.rowResetData.setOnClickListener {
            showResetConfirmDialog()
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
                            "目前總資產 ${Formatters.formatCurrency(total)}"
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

    private fun writeCsvToUri(uri: Uri, csvContent: String, count: Int) {
        val appCtx = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    appCtx.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csvContent.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            if (!isAdded) return@launch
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

    private fun showBudgetDialog() {
        val ctx = requireContext()
        val currentBudget = viewModel.monthlyBudgetCents.value
        val inputLayout = TextInputLayout(ctx).apply {
            hint = getString(R.string.budget_dialog_hint)
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val editText = TextInputEditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            if (currentBudget > 0L) {
                setText(Formatters.formatEditableAmount(currentBudget))
                selectAll()
            }
        }
        inputLayout.addView(editText)

        val container = FrameLayout(ctx).apply {
            val padH = (20 * resources.displayMetrics.density).toInt()
            val padT = (12 * resources.displayMetrics.density).toInt()
            setPadding(padH, padT, padH, 0)
            addView(inputLayout)
        }

        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.budget_dialog_title)
            .setView(container)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val raw = editText.text?.toString()?.trim().orEmpty()
                if (raw.isEmpty()) {
                    viewModel.setMonthlyBudget(0L)
                    Toast.makeText(ctx, R.string.budget_cleared_toast, Toast.LENGTH_SHORT).show()
                } else {
                    val cents = Formatters.parseCurrencyToCents(raw)
                    if (cents == null || cents < 0L) {
                        Toast.makeText(ctx, R.string.invalid_amount_error, Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.setMonthlyBudget(cents)
                        val msg = if (cents == 0L) R.string.budget_cleared_toast else R.string.budget_saved_toast
                        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun updateThemeLabel() {
        val labelRes = when (viewModel.getThemeMode()) {
            AppPreferences.THEME_LIGHT -> R.string.theme_light
            AppPreferences.THEME_DARK -> R.string.theme_dark
            else -> R.string.theme_system
        }
        binding.tvSettingsThemeValue.setText(labelRes)
    }

    private fun showThemePickerDialog() {
        val options = arrayOf(
            getString(R.string.theme_system),
            getString(R.string.theme_light),
            getString(R.string.theme_dark)
        )
        val current = viewModel.getThemeMode().coerceIn(0, 2)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.settings_theme_title)
            .setSingleChoiceItems(options, current) { dialog, which ->
                viewModel.setThemeMode(which)
                updateThemeLabel()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showResetConfirmDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.settings_reset_confirm_title)
            .setMessage(R.string.settings_reset_confirm_message)
            .setPositiveButton(R.string.confirm) { _, _ ->
                viewModel.resetAllData()
                Toast.makeText(requireContext(), R.string.settings_reset_done, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
