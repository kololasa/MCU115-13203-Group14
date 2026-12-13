package com.example.accountingprogram

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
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
import com.example.accountingprogram.util.UiMotion.attachBouncePress
import com.example.accountingprogram.util.UiMotion.hapticTick
import com.example.accountingprogram.util.UiMotion.popBounce

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: AccountingViewModel
    private var currentTabTag: String = TAG_TRANSACTIONS

    override fun onCreate(savedInstanceState: Bundle?) {
        AppPreferences(this).applySavedTheme()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Initialize shared ViewModel eagerly so default accounts & categories seed immediately
        viewModel = ViewModelProvider(this)[AccountingViewModel::class.java]
        ReminderScheduler.ensureNotificationChannel(this)

        val baseDockBottomPad = binding.bottomDock.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.fragmentContainer.updatePadding(
                left = systemBars.left,
                top = systemBars.top,
                right = systemBars.right
            )
            binding.bottomDock.updatePadding(
                left = systemBars.left,
                right = systemBars.right,
                bottom = baseDockBottomPad + systemBars.bottom
            )
            insets
        }

        currentTabTag = savedInstanceState?.getString(KEY_ACTIVE_TAB) ?: TAG_TRANSACTIONS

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
        }
        updateDockSelection(currentTabTag)

        binding.navTabTransactions.attachBouncePress(0.92f)
        binding.navTabAccounts.attachBouncePress(0.92f)
        binding.navTabCharts.attachBouncePress(0.92f)
        binding.navTabSettings.attachBouncePress(0.92f)
        binding.fabQuickAdd.attachBouncePress(0.90f)

        binding.navTabTransactions.setOnClickListener { v ->
            v.hapticTick()
            switchTab(TAG_TRANSACTIONS, animate = true) { TransactionsFragment() }
        }
        binding.navTabAccounts.setOnClickListener { v ->
            v.hapticTick()
            switchTab(TAG_ACCOUNTS, animate = true) { AccountsFragment() }
        }
        binding.navTabCharts.setOnClickListener { v ->
            v.hapticTick()
            switchTab(TAG_CHARTS, animate = true) { ChartsFragment() }
        }
        binding.navTabSettings.setOnClickListener { v ->
            v.hapticTick()
            switchTab(TAG_SETTINGS, animate = true) { SettingsFragment() }
        }

        binding.fabQuickAdd.setOnClickListener { v ->
            v.hapticTick()
            v.animate().cancel()
            v.animate().rotationBy(90f).setDuration(180L).start()
            if (supportFragmentManager.findFragmentByTag(AddEditTransactionBottomSheet.TAG) == null) {
                AddEditTransactionBottomSheet.newAddInstance()
                    .show(supportFragmentManager, AddEditTransactionBottomSheet.TAG)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_ACTIVE_TAB, currentTabTag)
    }

    private fun switchTab(tag: String, animate: Boolean = false, factory: () -> Fragment) {
        val wasSame = currentTabTag == tag && supportFragmentManager.findFragmentByTag(tag) != null
        currentTabTag = tag
        updateDockSelection(tag, animatePop = animate && !wasSame)
        if (wasSame) return

        val fm = supportFragmentManager
        val transaction = fm.beginTransaction()
        if (animate) {
            transaction.setCustomAnimations(R.anim.tab_fade_in, R.anim.tab_fade_out)
        }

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

    private fun updateDockSelection(activeTag: String, animatePop: Boolean = false) {
        val activeColor = ContextCompat.getColor(this, R.color.brand_primary)
        val inactiveColor = ContextCompat.getColor(this, R.color.text_secondary)

        fun styleTab(icon: ImageView, label: TextView, dot: View, isActive: Boolean) {
            val color = if (isActive) activeColor else inactiveColor
            icon.imageTintList = ColorStateList.valueOf(color)
            label.setTextColor(color)
            label.setTypeface(null, if (isActive) Typeface.BOLD else Typeface.NORMAL)
            dot.visibility = if (isActive) View.VISIBLE else View.INVISIBLE
            if (isActive && animatePop) {
                icon.popBounce(1.12f)
            }
        }

        styleTab(
            binding.ivTabTransactions,
            binding.tvTabTransactions,
            binding.dotTabTransactions,
            activeTag == TAG_TRANSACTIONS
        )
        styleTab(
            binding.ivTabAccounts,
            binding.tvTabAccounts,
            binding.dotTabAccounts,
            activeTag == TAG_ACCOUNTS
        )
        styleTab(
            binding.ivTabCharts,
            binding.tvTabCharts,
            binding.dotTabCharts,
            activeTag == TAG_CHARTS
        )
        styleTab(
            binding.ivTabSettings,
            binding.tvTabSettings,
            binding.dotTabSettings,
            activeTag == TAG_SETTINGS
        )
    }

    companion object {
        private const val KEY_ACTIVE_TAB = "active_tab"
        private const val TAG_TRANSACTIONS = "tab_transactions"
        private const val TAG_ACCOUNTS = "tab_accounts"
        private const val TAG_CHARTS = "tab_charts"
        private const val TAG_SETTINGS = "tab_settings"
    }
}
