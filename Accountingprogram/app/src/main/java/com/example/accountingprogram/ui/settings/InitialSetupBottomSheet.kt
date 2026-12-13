package com.example.accountingprogram.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.ViewModelProvider
import com.example.accountingprogram.R
import com.example.accountingprogram.data.AccountType
import com.example.accountingprogram.databinding.BottomSheetInitialSetupBinding
import com.example.accountingprogram.reminder.AppPreferences
import com.example.accountingprogram.reminder.ReminderScheduler
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.UiMotion.attachBouncePress
import com.example.accountingprogram.util.UiMotion.hapticTick

class InitialSetupBottomSheet : DialogFragment() {

    private var _binding: BottomSheetInitialSetupBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: AccountingViewModel

    private var selectedHour: Int = AppPreferences.DEFAULT_HOUR
    private var selectedMinute: Int = AppPreferences.DEFAULT_MINUTE
    private var showCloseButton: Boolean = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted && _binding != null) {
            binding.switchInitReminder.isChecked = false
            Toast.makeText(requireContext(), R.string.reminder_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NORMAL, R.style.Theme_Accounting_FullScreenDialog)
        showCloseButton = arguments?.getBoolean(ARG_SHOW_CLOSE, false) ?: false
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetInitialSetupBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.let { window ->
            window.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            WindowCompat.setDecorFitsSystemWindows(window, false)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(requireActivity())[AccountingViewModel::class.java]

        val baseTopPad = binding.topBarSetup.paddingTop
        val baseBottomPad = binding.bottomActionsSetup.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootInitialSetup) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            binding.topBarSetup.updatePadding(top = baseTopPad + sysBars.top)
            binding.bottomActionsSetup.updatePadding(bottom = baseBottomPad + maxOf(sysBars.bottom, ime.bottom))
            insets
        }

        binding.btnCloseSetup.visibility = if (showCloseButton) View.VISIBLE else View.INVISIBLE
        binding.btnCloseSetup.setOnClickListener { dismiss() }
        binding.btnSkipSetup.isVisible = !showCloseButton

        // Pre-fill existing non-zero balances so re-running setup never wipes values unexpectedly
        val accountsByType = viewModel.accounts.value.associateBy { it.type }
        accountsByType[AccountType.BANK]?.balanceCents?.takeIf { it != 0L }?.let {
            binding.etInitBank.setText(Formatters.formatEditableAmount(it))
        }
        accountsByType[AccountType.CASH]?.balanceCents?.takeIf { it != 0L }?.let {
            binding.etInitCash.setText(Formatters.formatEditableAmount(it))
        }
        accountsByType[AccountType.COINS]?.balanceCents?.takeIf { it != 0L }?.let {
            binding.etInitCoins.setText(Formatters.formatEditableAmount(it))
        }

        val currentReminder = viewModel.reminderState.value
        selectedHour = currentReminder.hour
        selectedMinute = currentReminder.minute
        binding.switchInitReminder.isChecked = currentReminder.enabled
        updateReminderTimeText()

        binding.switchInitReminder.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (!ReminderScheduler.hasNotificationPermission(requireContext())) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        binding.tvInitReminderTime.setOnClickListener {
            TimePickerDialog(
                requireContext(),
                { _, hourOfDay, minute ->
                    selectedHour = hourOfDay
                    selectedMinute = minute
                    binding.switchInitReminder.isChecked = true
                    updateReminderTimeText()
                },
                selectedHour,
                selectedMinute,
                true
            ).show()
        }

        binding.btnFinishSetup.attachBouncePress(0.96f)
        binding.btnFinishSetup.setOnClickListener { v ->
            v.hapticTick()
            saveAndFinish()
        }

        binding.btnSkipSetup.setOnClickListener {
            viewModel.markOnboardingCompleted()
            dismiss()
        }
    }

    private fun updateReminderTimeText() {
        val time = AppPreferences.formatTime(selectedHour, selectedMinute)
        binding.tvInitReminderTime.text = "每天 $time（點擊修改時間）"
    }

    private fun saveAndFinish() {
        val bankText = binding.etInitBank.text?.toString()?.trim().orEmpty()
        val cashText = binding.etInitCash.text?.toString()?.trim().orEmpty()
        val coinsText = binding.etInitCoins.text?.toString()?.trim().orEmpty()

        val bankCents = if (bankText.isEmpty()) 0L else Formatters.parseCurrencyToCents(bankText)
        val cashCents = if (cashText.isEmpty()) 0L else Formatters.parseCurrencyToCents(cashText)
        val coinsCents = if (coinsText.isEmpty()) 0L else Formatters.parseCurrencyToCents(coinsText)

        if (bankCents == null || cashCents == null || coinsCents == null) {
            Toast.makeText(requireContext(), R.string.invalid_amount_error, Toast.LENGTH_SHORT).show()
            return
        }

        viewModel.setInitialAccountBalances(bankCents, cashCents, coinsCents)

        val enableReminder = binding.switchInitReminder.isChecked &&
            ReminderScheduler.hasNotificationPermission(requireContext())
        viewModel.saveReminderSettings(
            enabled = enableReminder,
            hour = selectedHour,
            minute = selectedMinute,
            message = viewModel.reminderState.value.message
        )
        viewModel.markOnboardingCompleted()

        Toast.makeText(requireContext(), R.string.initial_setup_saved, Toast.LENGTH_SHORT).show()
        dismiss()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "InitialSetupBottomSheet"
        private const val ARG_SHOW_CLOSE = "arg_show_close"

        fun newInstance(showCloseButton: Boolean = false): InitialSetupBottomSheet {
            return InitialSetupBottomSheet().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_SHOW_CLOSE, showCloseButton)
                }
            }
        }
    }
}
