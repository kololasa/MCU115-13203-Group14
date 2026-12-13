package com.example.accountingprogram

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import androidx.lifecycle.ViewModelProvider
import com.example.accountingprogram.databinding.ActivityMainBinding
import com.example.accountingprogram.reminder.AppPreferences
import com.example.accountingprogram.reminder.ReminderScheduler
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.accounts.AccountsFragment
import com.example.accountingprogram.ui.charts.ChartsFragment
import com.example.accountingprogram.ui.entry.AddEditTransactionBottomSheet
import com.example.accountingprogram.ui.main.MainScreen
import com.example.accountingprogram.ui.main.MainTab
import com.example.accountingprogram.ui.main.MainUiState
import com.example.accountingprogram.ui.settings.InitialSetupBottomSheet
import com.example.accountingprogram.ui.settings.SettingsFragment
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.ui.transactions.TransactionsFragment
import com.example.accountingprogram.util.UiMotion.attachBouncePress
import com.example.accountingprogram.util.UiMotion.hapticTick
import com.example.accountingprogram.util.UiMotion.popBounce

class MainActivity : AppCompatActivity() {

    private var binding: ActivityMainBinding? = null
    private lateinit var viewModel: AccountingViewModel
    private var currentTabTag: String = TAG_TRANSACTIONS
    private var isUsingComposeUi: Boolean = false
    private var mainUiState by mutableStateOf(MainUiState())

    override fun onCreate(savedInstanceState: Bundle?) {
        AppPreferences(this).applySavedTheme()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize shared ViewModel eagerly so default accounts & categories seed immediately
        viewModel = ViewModelProvider(this)[AccountingViewModel::class.java]
        ReminderScheduler.ensureNotificationChannel(this)

        currentTabTag = savedInstanceState?.getString(KEY_ACTIVE_TAB) ?: TAG_TRANSACTIONS
        isUsingComposeUi = ComposeMigrationFlags.isMainActivityComposeEnabled()

        if (isUsingComposeUi) {
            setupComposeContent(savedInstanceState)
        } else {
            setupLegacyViewContent(savedInstanceState)
        }
    }

    private fun setupComposeContent(savedInstanceState: Bundle?) {
        mainUiState = MainUiState(activeTab = MainTab.fromTag(currentTabTag))

        val fragmentContainer = FragmentContainerView(this).apply {
            id = R.id.fragment_container
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        setContent {
            AccountingTheme {
                MainScreen(
                    uiState = mainUiState,
                    onSelectTab = { tab ->
                        switchTab(tab.tag, animate = true) { createFragmentForTag(tab.tag) }
                    },
                    onQuickAddClick = ::showQuickAddBottomSheet,
                    fragmentContent = {
                        AndroidView(
                            factory = { fragmentContainer },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                )
            }
        }

        if (savedInstanceState == null) {
            val runInitialSetup = {
                if (!isFinishing && !isDestroyed && !supportFragmentManager.isStateSaved) {
                    if (supportFragmentManager.findFragmentByTag(currentTabTag) == null) {
                        switchTab(currentTabTag) { createFragmentForTag(currentTabTag) }
                    }
                    showInitialSetupIfNeeded()
                }
            }
            if (fragmentContainer.isAttachedToWindow) {
                fragmentContainer.post(runInitialSetup)
            } else {
                fragmentContainer.addOnAttachStateChangeListener(
                    object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(v: View) {
                            v.removeOnAttachStateChangeListener(this)
                            v.post(runInitialSetup)
                        }

                        override fun onViewDetachedFromWindow(v: View) = Unit
                    }
                )
            }
        }
    }

    private fun setupLegacyViewContent(savedInstanceState: Bundle?) {
        val legacyBinding = ActivityMainBinding.inflate(layoutInflater)
        binding = legacyBinding
        setContentView(legacyBinding.root)

        val baseDockBottomPad = legacyBinding.bottomDock.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(legacyBinding.main) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            legacyBinding.fragmentContainer.updatePadding(
                left = systemBars.left,
                top = systemBars.top,
                right = systemBars.right
            )
            legacyBinding.bottomDock.updatePadding(
                left = systemBars.left,
                right = systemBars.right,
                bottom = baseDockBottomPad + systemBars.bottom
            )
            insets
        }

        if (savedInstanceState == null) {
            switchTab(TAG_TRANSACTIONS) { TransactionsFragment() }
            if (!viewModel.isOnboardingCompleted()) {
                legacyBinding.root.post {
                    showInitialSetupIfNeeded()
                }
            }
        }
        updateDockSelection(currentTabTag)

        legacyBinding.navTabTransactions.attachBouncePress(0.92f)
        legacyBinding.navTabAccounts.attachBouncePress(0.92f)
        legacyBinding.navTabCharts.attachBouncePress(0.92f)
        legacyBinding.navTabSettings.attachBouncePress(0.92f)
        legacyBinding.fabQuickAdd.attachBouncePress(0.90f)

        legacyBinding.navTabTransactions.setOnClickListener { v ->
            v.hapticTick()
            switchTab(TAG_TRANSACTIONS, animate = true) { TransactionsFragment() }
        }
        legacyBinding.navTabAccounts.setOnClickListener { v ->
            v.hapticTick()
            switchTab(TAG_ACCOUNTS, animate = true) { AccountsFragment() }
        }
        legacyBinding.navTabCharts.setOnClickListener { v ->
            v.hapticTick()
            switchTab(TAG_CHARTS, animate = true) { ChartsFragment() }
        }
        legacyBinding.navTabSettings.setOnClickListener { v ->
            v.hapticTick()
            switchTab(TAG_SETTINGS, animate = true) { SettingsFragment() }
        }

        legacyBinding.fabQuickAdd.setOnClickListener { v ->
            v.hapticTick()
            v.animate().cancel()
            v.animate().rotationBy(90f).setDuration(180L).start()
            showQuickAddBottomSheet()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_ACTIVE_TAB, currentTabTag)
    }

    private fun showInitialSetupIfNeeded() {
        if (!viewModel.isOnboardingCompleted() &&
            !isFinishing &&
            !isDestroyed &&
            !supportFragmentManager.isStateSaved &&
            supportFragmentManager.findFragmentByTag(InitialSetupBottomSheet.TAG) == null
        ) {
            InitialSetupBottomSheet.newInstance(showCloseButton = false)
                .show(supportFragmentManager, InitialSetupBottomSheet.TAG)
        }
    }

    private fun showQuickAddBottomSheet() {
        if (supportFragmentManager.findFragmentByTag(AddEditTransactionBottomSheet.TAG) == null) {
            AddEditTransactionBottomSheet.newAddInstance()
                .show(supportFragmentManager, AddEditTransactionBottomSheet.TAG)
        }
    }

    private fun createFragmentForTag(tag: String): Fragment = when (tag) {
        TAG_ACCOUNTS -> AccountsFragment()
        TAG_CHARTS -> ChartsFragment()
        TAG_SETTINGS -> SettingsFragment()
        else -> TransactionsFragment()
    }

    private fun switchTab(tag: String, animate: Boolean = false, factory: () -> Fragment) {
        val wasSame = currentTabTag == tag && supportFragmentManager.findFragmentByTag(tag) != null
        currentTabTag = tag
        val shouldPop = animate && !wasSame
        if (isUsingComposeUi) {
            mainUiState = mainUiState.copy(
                activeTab = MainTab.fromTag(tag),
                tabPopEventId = if (shouldPop) mainUiState.tabPopEventId + 1 else mainUiState.tabPopEventId
            )
        } else {
            updateDockSelection(tag, animatePop = shouldPop)
        }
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
        val legacyBinding = binding ?: return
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
            legacyBinding.ivTabTransactions,
            legacyBinding.tvTabTransactions,
            legacyBinding.dotTabTransactions,
            activeTag == TAG_TRANSACTIONS
        )
        styleTab(
            legacyBinding.ivTabAccounts,
            legacyBinding.tvTabAccounts,
            legacyBinding.dotTabAccounts,
            activeTag == TAG_ACCOUNTS
        )
        styleTab(
            legacyBinding.ivTabCharts,
            legacyBinding.tvTabCharts,
            legacyBinding.dotTabCharts,
            activeTag == TAG_CHARTS
        )
        styleTab(
            legacyBinding.ivTabSettings,
            legacyBinding.tvTabSettings,
            legacyBinding.dotTabSettings,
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
