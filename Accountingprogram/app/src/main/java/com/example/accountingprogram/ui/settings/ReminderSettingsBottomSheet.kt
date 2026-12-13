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
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.ViewModelProvider
import com.example.accountingprogram.R
import com.example.accountingprogram.databinding.BottomSheetReminderSettingsBinding
import com.example.accountingprogram.reminder.AppPreferences
import com.example.accountingprogram.reminder.ReminderScheduler
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.util.UiMotion.attachBouncePress
import com.example.accountingprogram.util.UiMotion.hapticTick

class ReminderSettingsBottomSheet : DialogFragment() {

    private var _binding: BottomSheetReminderSettingsBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: AccountingViewModel

    private var selectedHour: Int = AppPreferences.DEFAULT_HOUR
    private var selectedMinute: Int = AppPreferences.DEFAULT_MINUTE
    private var pendingTestAfterPermission: Boolean = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (_binding == null) return@registerForActivityResult
        if (granted) {
            if (pendingTestAfterPermission) {
                pendingTestAfterPermission = false
                sendTestNotification()
            }
        } else {
            pendingTestAfterPermission = false
            binding.switchReminderEnabled.isChecked = false
            Toast.makeText(requireContext(), R.string.reminder_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NORMAL, R.style.Theme_Accounting_FullScreenDialog)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetReminderSettingsBinding.inflate(inflater, container, false)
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

        val baseTopPad = binding.topBarReminder.paddingTop
        val baseBottomPad = binding.bottomActionsReminder.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootReminderScreen) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            binding.topBarReminder.updatePadding(top = baseTopPad + sysBars.top)
            binding.bottomActionsReminder.updatePadding(bottom = baseBottomPad + maxOf(sysBars.bottom, ime.bottom))
            insets
        }

        binding.btnBackReminder.setOnClickListener { dismiss() }

        val state = viewModel.reminderState.value
        selectedHour = state.hour
        selectedMinute = state.minute

        binding.switchReminderEnabled.isChecked = state.enabled
        binding.tvSelectedTime.text = AppPreferences.formatTime(selectedHour, selectedMinute)
        binding.etReminderMessage.setText(state.message)

        binding.switchReminderEnabled.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                requestNotificationPermissionIfNeeded(runTestOnGrant = false)
            }
        }

        binding.cardPickTime.setOnClickListener {
            TimePickerDialog(
                requireContext(),
                { _, hourOfDay, minute ->
                    selectedHour = hourOfDay
                    selectedMinute = minute
                    binding.tvSelectedTime.text = AppPreferences.formatTime(hourOfDay, minute)
                },
                selectedHour,
                selectedMinute,
                true
            ).show()
        }

        binding.btnTestNotification.attachBouncePress(0.96f)
        binding.btnSaveReminder.attachBouncePress(0.96f)

        binding.btnTestNotification.setOnClickListener { v ->
            v.hapticTick()
            if (ReminderScheduler.hasNotificationPermission(requireContext())) {
                sendTestNotification()
            } else {
                requestNotificationPermissionIfNeeded(runTestOnGrant = true)
            }
        }

        binding.btnSaveReminder.setOnClickListener { v ->
            v.hapticTick()
            val wantEnabled = binding.switchReminderEnabled.isChecked
            if (wantEnabled && !ReminderScheduler.hasNotificationPermission(requireContext())) {
                Toast.makeText(requireContext(), R.string.reminder_permission_denied, Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val message = binding.etReminderMessage.text?.toString().orEmpty()
            viewModel.saveReminderSettings(
                enabled = wantEnabled,
                hour = selectedHour,
                minute = selectedMinute,
                message = message
            )

            val toastMsg = if (wantEnabled) {
                getString(R.string.reminder_saved_toast, AppPreferences.formatTime(selectedHour, selectedMinute))
            } else {
                getString(R.string.reminder_disabled_toast)
            }
            Toast.makeText(requireContext(), toastMsg, Toast.LENGTH_SHORT).show()
            dismiss()
        }
    }

    private fun requestNotificationPermissionIfNeeded(runTestOnGrant: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ReminderScheduler.hasNotificationPermission(requireContext())
        ) {
            pendingTestAfterPermission = runTestOnGrant
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun sendTestNotification() {
        val message = binding.etReminderMessage.text?.toString().orEmpty()
        val posted = ReminderScheduler.showReminderNotification(requireContext(), message)
        val toastRes = if (posted) R.string.reminder_test_sent else R.string.reminder_permission_denied
        Toast.makeText(requireContext(), toastRes, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "ReminderSettingsBottomSheet"

        fun newInstance(): ReminderSettingsBottomSheet = ReminderSettingsBottomSheet()
    }
}
