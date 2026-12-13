package com.example.accountingprogram

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.example.accountingprogram.databinding.ActivityMainBinding
import com.example.accountingprogram.reminder.AppPreferences
import com.example.accountingprogram.reminder.ReminderScheduler
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.accounts.AccountsFragment
import com.example.accountingprogram.ui.charts.ChartsFragment
import com.example.accountingprogram.ui.entry.AddEditTransactionBottomSheet
import com.example.accountingprogram.ui.settings.InitialSetupBottomSheet
import com.example.accountingprogram.ui.settings.SettingsFragment
import com.example.accountingprogram.ui.transactions.TransactionsFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: AccountingViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        AppPreferences(this).applySavedTheme()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Initialize shared ViewModel eagerly so default accounts & categories seed immediately
        viewModel = ViewModelProvider(this)[AccountingViewModel::class.java]
        ReminderScheduler.ensureNotificationChannel(this)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.fragmentContainer.updatePadding(
                left = systemBars.left,
                top = systemBars.top,
                right = systemBars.right
            )
            binding.bottomNav.updatePadding(
                left = systemBars.left,
                right = systemBars.right,
                bottom = systemBars.bottom
            )
            insets
        }

        if (savedInstanceState == null) {
            switchTab(TAG_TRANSACTIONS) { TransactionsFragment() }
            if (!viewModel.isOnboardingCompleted()) {
                binding.root.post {
                    if (!isFinishing &&
                        supportFragmentManager.findFragmentByTag(InitialSetupBottomSheet.TAG) == null
                    ) {
                        InitialSetupBottomSheet.newInstance(showCloseButton = false)
                            .show(supportFragmentManager, InitialSetupBottomSheet.TAG)
                    }
                }
            }
        } else {
            val isSettingsSelected = binding.bottomNav.selectedItemId == R.id.nav_settings
            binding.fabQuickAdd.isVisible = !isSettingsSelected
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_transactions -> {
                    switchTab(TAG_TRANSACTIONS) { TransactionsFragment() }
                    binding.fabQuickAdd.isVisible = true
                    true
                }
                R.id.nav_accounts -> {
                    switchTab(TAG_ACCOUNTS) { AccountsFragment() }
                    binding.fabQuickAdd.isVisible = true
                    true
                }
                R.id.nav_charts -> {
                    switchTab(TAG_CHARTS) { ChartsFragment() }
                    binding.fabQuickAdd.isVisible = true
                    true
                }
                R.id.nav_settings -> {
                    switchTab(TAG_SETTINGS) { SettingsFragment() }
                    binding.fabQuickAdd.isVisible = false
                    true
                }
                else -> false
            }
        }

        binding.fabQuickAdd.setOnClickListener {
            if (supportFragmentManager.findFragmentByTag(AddEditTransactionBottomSheet.TAG) == null) {
                AddEditTransactionBottomSheet.newAddInstance()
                    .show(supportFragmentManager, AddEditTransactionBottomSheet.TAG)
            }
        }
    }

    private fun switchTab(tag: String, factory: () -> Fragment) {
        val fm = supportFragmentManager
        val transaction = fm.beginTransaction()

        val existing = fm.findFragmentByTag(tag)
        for (fragment in fm.fragments) {
            if (fragment != existing && fragment !is DialogFragment) {
                transaction.hide(fragment)
            }
        }

        if (existing == null) {
            transaction.add(R.id.fragment_container, factory(), tag)
        } else {
            transaction.show(existing)
        }
        transaction.commit()
    }

    companion object {
        private const val TAG_TRANSACTIONS = "tab_transactions"
        private const val TAG_ACCOUNTS = "tab_accounts"
        private const val TAG_CHARTS = "tab_charts"
        private const val TAG_SETTINGS = "tab_settings"
    }
}
