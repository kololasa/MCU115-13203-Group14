package com.example.accountingprogram

import android.content.Context
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.core.content.ContextCompat
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.accountingprogram.reminder.AppPreferences
import com.example.accountingprogram.ui.accounts.AccountsFragment
import com.example.accountingprogram.ui.charts.ChartsFragment
import com.example.accountingprogram.ui.entry.AddEditTransactionBottomSheet
import com.example.accountingprogram.ui.main.MainScreenTestTags
import com.example.accountingprogram.ui.main.MainTab
import com.example.accountingprogram.ui.settings.InitialSetupBottomSheet
import com.example.accountingprogram.ui.settings.SettingsFragment
import com.example.accountingprogram.ui.transactions.TransactionsFragment
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class MainActivityFunctionalTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private lateinit var appContext: Context

    @Before
    fun setUp() {
        appContext = ApplicationProvider.getApplicationContext()
        resetAndroidViewModelFactorySingleton()
        ComposeMigrationFlags.reset()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppPreferences(appContext).apply {
            themeMode = AppPreferences.THEME_SYSTEM
            isOnboardingCompleted = true
        }
    }

    @After
    fun tearDown() {
        ComposeMigrationFlags.reset()
        resetAndroidViewModelFactorySingleton()
    }

    // -------------------------------------------------------------------------
    // 1. Mutual exclusivity & initial shell state (Legacy vs Compose)
    // -------------------------------------------------------------------------

    @Test
    fun hostContainer_enforcesMutualExclusivityAndInitialState() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(false)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settleUi(isCompose = false)

            scenario.onActivity { activity ->
                // Legacy ViewBinding hierarchy is active and visible
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.bottom_dock)?.visibility)
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.nav_divider)?.visibility)
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.fab_quick_add)?.visibility)
                assertTrue(activity.findViewById<View>(R.id.fragment_container) is FragmentContainerView)

                // Zero MainActivity-shell ComposeView interference when flag is disabled
                // (child Fragments inside fragment_container may legitimately host their own ComposeViews)
                assertTrue(
                    "Legacy MainActivity shell must not attach any ComposeView",
                    findAllComposeViews(
                        root = activity.window.decorView,
                        excludeSubtreeId = R.id.fragment_container
                    ).isEmpty()
                )

                // Domain labels are rendered in legacy TextViews
                assertEquals(
                    activity.getString(R.string.nav_transactions),
                    activity.findViewById<TextView>(R.id.tv_tab_transactions).text.toString()
                )
                assertEquals(
                    activity.getString(R.string.nav_accounts),
                    activity.findViewById<TextView>(R.id.tv_tab_accounts).text.toString()
                )
                assertEquals(
                    activity.getString(R.string.nav_charts),
                    activity.findViewById<TextView>(R.id.tv_tab_charts).text.toString()
                )
                assertEquals(
                    activity.getString(R.string.nav_settings),
                    activity.findViewById<TextView>(R.id.tv_tab_settings).text.toString()
                )

                assertLegacyTabSelected(activity, MainTab.TRANSACTIONS)
                assertActiveFragment<TransactionsFragment>(activity, MainTab.TRANSACTIONS.tag)
            }
        }
    }

    @Test
    fun hostContainer_enforcesMutualExclusivityAndInitialState_compose() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(true)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settleUi(isCompose = true)

            scenario.onActivity { activity ->
                // Active attached, visible ComposeView confirms Compose path executed
                val composeViews = findAllComposeViews(activity.window.decorView)
                assertTrue(
                    "Compose mode must attach a visible ComposeView",
                    composeViews.any { it.isAttachedToWindow && it.visibility == View.VISIBLE }
                )

                // Zero legacy XML dock/divider/FAB inflation when flag is enabled
                assertNull("Legacy bottom_dock must not be inflated in Compose mode", activity.findViewById<View>(R.id.bottom_dock))
                assertNull("Legacy nav_divider must not be inflated in Compose mode", activity.findViewById<View>(R.id.nav_divider))
                assertNull("Legacy fab_quick_add must not be inflated in Compose mode", activity.findViewById<View>(R.id.fab_quick_add))

                // FragmentContainerView is hosted inside Compose AndroidView
                val container = activity.findViewById<View>(R.id.fragment_container)
                assertTrue(container is FragmentContainerView)
                assertTrue(container!!.isAttachedToWindow)

                assertActiveFragment<TransactionsFragment>(activity, MainTab.TRANSACTIONS.tag)
            }

            // Domain labels & shell nodes rendered in Compose semantics tree
            composeTestRule.onNodeWithTag(MainScreenTestTags.ROOT).assertIsDisplayed()
            composeTestRule.onNodeWithTag(MainScreenTestTags.BOTTOM_DOCK).assertIsDisplayed()
            composeTestRule.onNodeWithTag(MainScreenTestTags.NAV_DIVIDER).assertIsDisplayed()
            composeTestRule.onNodeWithTag(MainScreenTestTags.FAB_QUICK_ADD).assertIsDisplayed()
            composeTestRule.onNodeWithText(appContext.getString(R.string.nav_transactions)).assertIsDisplayed()
            composeTestRule.onNodeWithText(appContext.getString(R.string.nav_accounts)).assertIsDisplayed()
            composeTestRule.onNodeWithText(appContext.getString(R.string.nav_charts)).assertIsDisplayed()
            composeTestRule.onNodeWithText(appContext.getString(R.string.nav_settings)).assertIsDisplayed()
            composeTestRule.onNodeWithContentDescription(appContext.getString(R.string.quick_add)).assertIsDisplayed()

            assertComposeTabSelected(MainTab.TRANSACTIONS)
        }
    }

    // -------------------------------------------------------------------------
    // 2. Tab switching across all 4 tabs & active fragment visibility
    // -------------------------------------------------------------------------

    @Test
    fun tabSwitching_switchesAllFourFragmentsAndUpdatesSelection() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(false)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settleUi(isCompose = false)

            var initialTransactionsFragment: Fragment? = null
            scenario.onActivity { activity ->
                initialTransactionsFragment = assertActiveFragment<TransactionsFragment>(
                    activity,
                    MainTab.TRANSACTIONS.tag
                )
                assertLegacyTabSelected(activity, MainTab.TRANSACTIONS)
            }

            // Switch to Accounts
            scenario.onActivity { it.findViewById<View>(R.id.nav_tab_accounts).performClick() }
            settleUi(isCompose = false)
            scenario.onActivity { activity ->
                assertLegacyTabSelected(activity, MainTab.ACCOUNTS)
                assertActiveFragment<AccountsFragment>(activity, MainTab.ACCOUNTS.tag)
                assertFragmentHidden(activity, MainTab.TRANSACTIONS.tag)
            }

            // Switch to Charts
            scenario.onActivity { it.findViewById<View>(R.id.nav_tab_charts).performClick() }
            settleUi(isCompose = false)
            scenario.onActivity { activity ->
                assertLegacyTabSelected(activity, MainTab.CHARTS)
                assertActiveFragment<ChartsFragment>(activity, MainTab.CHARTS.tag)
                assertFragmentHidden(activity, MainTab.TRANSACTIONS.tag)
                assertFragmentHidden(activity, MainTab.ACCOUNTS.tag)
            }

            // Switch to Settings
            scenario.onActivity { it.findViewById<View>(R.id.nav_tab_settings).performClick() }
            settleUi(isCompose = false)
            scenario.onActivity { activity ->
                assertLegacyTabSelected(activity, MainTab.SETTINGS)
                assertActiveFragment<SettingsFragment>(activity, MainTab.SETTINGS.tag)
                assertFragmentHidden(activity, MainTab.TRANSACTIONS.tag)
                assertFragmentHidden(activity, MainTab.ACCOUNTS.tag)
                assertFragmentHidden(activity, MainTab.CHARTS.tag)
            }

            // Switch back to Transactions (reuses existing fragment instance)
            scenario.onActivity { it.findViewById<View>(R.id.nav_tab_transactions).performClick() }
            settleUi(isCompose = false)
            scenario.onActivity { activity ->
                assertLegacyTabSelected(activity, MainTab.TRANSACTIONS)
                val restoredTx = assertActiveFragment<TransactionsFragment>(activity, MainTab.TRANSACTIONS.tag)
                assertSame(initialTransactionsFragment, restoredTx)
                assertFragmentHidden(activity, MainTab.ACCOUNTS.tag)
                assertFragmentHidden(activity, MainTab.CHARTS.tag)
                assertFragmentHidden(activity, MainTab.SETTINGS.tag)
            }

            // Idempotent re-tap on already active Transactions tab
            scenario.onActivity { it.findViewById<View>(R.id.nav_tab_transactions).performClick() }
            settleUi(isCompose = false)
            scenario.onActivity { activity ->
                assertLegacyTabSelected(activity, MainTab.TRANSACTIONS)
                assertSame(
                    initialTransactionsFragment,
                    assertActiveFragment<TransactionsFragment>(activity, MainTab.TRANSACTIONS.tag)
                )
            }
        }
    }

    @Test
    fun tabSwitching_switchesAllFourFragmentsAndUpdatesSelection_compose() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(true)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settleUi(isCompose = true)

            var initialTransactionsFragment: Fragment? = null
            scenario.onActivity { activity ->
                initialTransactionsFragment = assertActiveFragment<TransactionsFragment>(
                    activity,
                    MainTab.TRANSACTIONS.tag
                )
            }
            assertComposeTabSelected(MainTab.TRANSACTIONS)

            // Switch to Accounts via Compose tab node
            composeTestRule.onNodeWithTag(MainScreenTestTags.tabTag(MainTab.ACCOUNTS)).performClick()
            settleUi(isCompose = true)
            assertComposeTabSelected(MainTab.ACCOUNTS)
            scenario.onActivity { activity ->
                assertActiveFragment<AccountsFragment>(activity, MainTab.ACCOUNTS.tag)
                assertFragmentHidden(activity, MainTab.TRANSACTIONS.tag)
            }

            // Switch to Charts via Compose tab node
            composeTestRule.onNodeWithTag(MainScreenTestTags.tabTag(MainTab.CHARTS)).performClick()
            settleUi(isCompose = true)
            assertComposeTabSelected(MainTab.CHARTS)
            scenario.onActivity { activity ->
                assertActiveFragment<ChartsFragment>(activity, MainTab.CHARTS.tag)
                assertFragmentHidden(activity, MainTab.TRANSACTIONS.tag)
                assertFragmentHidden(activity, MainTab.ACCOUNTS.tag)
            }

            // Switch to Settings via Compose tab node
            composeTestRule.onNodeWithTag(MainScreenTestTags.tabTag(MainTab.SETTINGS)).performClick()
            settleUi(isCompose = true)
            assertComposeTabSelected(MainTab.SETTINGS)
            scenario.onActivity { activity ->
                assertActiveFragment<SettingsFragment>(activity, MainTab.SETTINGS.tag)
                assertFragmentHidden(activity, MainTab.TRANSACTIONS.tag)
                assertFragmentHidden(activity, MainTab.ACCOUNTS.tag)
                assertFragmentHidden(activity, MainTab.CHARTS.tag)
            }

            // Switch back to Transactions (reuses existing fragment instance)
            composeTestRule.onNodeWithTag(MainScreenTestTags.tabTag(MainTab.TRANSACTIONS)).performClick()
            settleUi(isCompose = true)
            assertComposeTabSelected(MainTab.TRANSACTIONS)
            scenario.onActivity { activity ->
                val restoredTx = assertActiveFragment<TransactionsFragment>(activity, MainTab.TRANSACTIONS.tag)
                assertSame(initialTransactionsFragment, restoredTx)
                assertFragmentHidden(activity, MainTab.ACCOUNTS.tag)
                assertFragmentHidden(activity, MainTab.CHARTS.tag)
                assertFragmentHidden(activity, MainTab.SETTINGS.tag)
            }

            // Idempotent re-tap on already active Transactions tab
            composeTestRule.onNodeWithTag(MainScreenTestTags.tabTag(MainTab.TRANSACTIONS)).performClick()
            settleUi(isCompose = true)
            assertComposeTabSelected(MainTab.TRANSACTIONS)
            scenario.onActivity { activity ->
                assertSame(
                    initialTransactionsFragment,
                    assertActiveFragment<TransactionsFragment>(activity, MainTab.TRANSACTIONS.tag)
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // 3. onSaveInstanceState / Activity recreation restores active tab
    // -------------------------------------------------------------------------

    @Test
    fun activityRecreation_preservesActiveTabAcrossSavedInstanceState() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(false)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settleUi(isCompose = false)

            scenario.onActivity { it.findViewById<View>(R.id.nav_tab_charts).performClick() }
            settleUi(isCompose = false)
            scenario.onActivity { activity ->
                assertLegacyTabSelected(activity, MainTab.CHARTS)
                assertActiveFragment<ChartsFragment>(activity, MainTab.CHARTS.tag)
            }

            scenario.recreate()
            settleUi(isCompose = false)

            scenario.onActivity { activity ->
                assertLegacyTabSelected(activity, MainTab.CHARTS)
                assertActiveFragment<ChartsFragment>(activity, MainTab.CHARTS.tag)
                assertFragmentHidden(activity, MainTab.TRANSACTIONS.tag)

                // Subsequent tab navigation still works after recreation
                activity.findViewById<View>(R.id.nav_tab_accounts).performClick()
            }
            settleUi(isCompose = false)
            scenario.onActivity { activity ->
                assertLegacyTabSelected(activity, MainTab.ACCOUNTS)
                assertActiveFragment<AccountsFragment>(activity, MainTab.ACCOUNTS.tag)
                assertFragmentHidden(activity, MainTab.CHARTS.tag)
            }
        }
    }

    @Test
    fun activityRecreation_preservesActiveTabAcrossSavedInstanceState_compose() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(true)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settleUi(isCompose = true)

            composeTestRule.onNodeWithTag(MainScreenTestTags.tabTag(MainTab.CHARTS)).performClick()
            settleUi(isCompose = true)
            assertComposeTabSelected(MainTab.CHARTS)
            scenario.onActivity { activity ->
                assertActiveFragment<ChartsFragment>(activity, MainTab.CHARTS.tag)
            }

            scenario.recreate()
            settleUi(isCompose = true)

            assertComposeTabSelected(MainTab.CHARTS)
            scenario.onActivity { activity ->
                assertTrue(findAllComposeViews(activity.window.decorView).isNotEmpty())
                assertNull(activity.findViewById<View>(R.id.bottom_dock))
                assertActiveFragment<ChartsFragment>(activity, MainTab.CHARTS.tag)
                assertFragmentHidden(activity, MainTab.TRANSACTIONS.tag)
            }

            // Subsequent tab navigation still works after recreation
            composeTestRule.onNodeWithTag(MainScreenTestTags.tabTag(MainTab.ACCOUNTS)).performClick()
            settleUi(isCompose = true)
            assertComposeTabSelected(MainTab.ACCOUNTS)
            scenario.onActivity { activity ->
                assertActiveFragment<AccountsFragment>(activity, MainTab.ACCOUNTS.tag)
                assertFragmentHidden(activity, MainTab.CHARTS.tag)
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. Quick-Add FAB opens AddEditTransactionBottomSheet without duplicates
    // -------------------------------------------------------------------------

    @Test
    fun quickAddFab_opensAddEditTransactionBottomSheetWithoutDuplicates() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(false)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settleUi(isCompose = false)

            scenario.onActivity { activity ->
                assertNull(activity.supportFragmentManager.findFragmentByTag(AddEditTransactionBottomSheet.TAG))
                activity.findViewById<View>(R.id.fab_quick_add).performClick()
            }
            settleUi(isCompose = false)

            var firstSheet: Fragment? = null
            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                val sheet = activity.supportFragmentManager.findFragmentByTag(AddEditTransactionBottomSheet.TAG)
                assertTrue("Expected AddEditTransactionBottomSheet to be shown", sheet is AddEditTransactionBottomSheet)
                assertTrue(sheet!!.isAdded)
                firstSheet = sheet

                // Tapping FAB again while sheet is open must not create a duplicate sheet
                activity.findViewById<View>(R.id.fab_quick_add).performClick()
            }
            settleUi(isCompose = false)

            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                val sheets = activity.supportFragmentManager.fragments.filterIsInstance<AddEditTransactionBottomSheet>()
                assertEquals(1, sheets.size)
                assertSame(firstSheet, sheets.single())
            }
        }
    }

    @Test
    fun quickAddFab_opensAddEditTransactionBottomSheetWithoutDuplicates_compose() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(true)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settleUi(isCompose = true)

            scenario.onActivity { activity ->
                assertNull(activity.supportFragmentManager.findFragmentByTag(AddEditTransactionBottomSheet.TAG))
            }

            composeTestRule.onNodeWithTag(MainScreenTestTags.FAB_QUICK_ADD).performClick()
            settleUi(isCompose = true)

            var firstSheet: Fragment? = null
            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                val sheet = activity.supportFragmentManager.findFragmentByTag(AddEditTransactionBottomSheet.TAG)
                assertTrue("Expected AddEditTransactionBottomSheet to be shown", sheet is AddEditTransactionBottomSheet)
                assertTrue(sheet!!.isAdded)
                firstSheet = sheet
            }

            // Tapping Compose FAB again while sheet is open must not duplicate the sheet
            composeTestRule.onNodeWithTag(MainScreenTestTags.FAB_QUICK_ADD).performClick()
            settleUi(isCompose = true)

            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                val sheets = activity.supportFragmentManager.fragments.filterIsInstance<AddEditTransactionBottomSheet>()
                assertEquals(1, sheets.size)
                assertSame(firstSheet, sheets.single())
            }
        }
    }

    // -------------------------------------------------------------------------
    // 5. Cold-start onboarding InitialSetupBottomSheet trigger & suppression
    // -------------------------------------------------------------------------

    @Test
    fun coldStartOnboarding_showsInitialSetupWhenIncomplete() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(false)
        AppPreferences(appContext).isOnboardingCompleted = false

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settleUi(isCompose = false)

            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                val setupSheet = activity.supportFragmentManager.findFragmentByTag(InitialSetupBottomSheet.TAG)
                assertTrue(
                    "Expected InitialSetupBottomSheet when onboarding is incomplete",
                    setupSheet is InitialSetupBottomSheet
                )
                assertTrue(setupSheet!!.isAdded)
            }
        }
    }

    @Test
    fun coldStartOnboarding_showsInitialSetupWhenIncomplete_compose() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(true)
        AppPreferences(appContext).isOnboardingCompleted = false

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settleUi(isCompose = true)

            scenario.onActivity { activity ->
                assertTrue(findAllComposeViews(activity.window.decorView).isNotEmpty())
                activity.supportFragmentManager.executePendingTransactions()
                val setupSheet = activity.supportFragmentManager.findFragmentByTag(InitialSetupBottomSheet.TAG)
                assertTrue(
                    "Expected InitialSetupBottomSheet when onboarding is incomplete in Compose mode",
                    setupSheet is InitialSetupBottomSheet
                )
                assertTrue(setupSheet!!.isAdded)
            }
        }
    }

    @Test
    fun coldStartOnboarding_suppressesInitialSetupWhenCompleted() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(false)
        AppPreferences(appContext).isOnboardingCompleted = true

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settleUi(isCompose = false)

            scenario.onActivity { activity ->
                activity.supportFragmentManager.executePendingTransactions()
                assertNull(
                    "InitialSetupBottomSheet must not show when onboarding is completed",
                    activity.supportFragmentManager.findFragmentByTag(InitialSetupBottomSheet.TAG)
                )
            }
        }
    }

    @Test
    fun coldStartOnboarding_suppressesInitialSetupWhenCompleted_compose() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(true)
        AppPreferences(appContext).isOnboardingCompleted = true

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            settleUi(isCompose = true)

            scenario.onActivity { activity ->
                assertTrue(findAllComposeViews(activity.window.decorView).isNotEmpty())
                activity.supportFragmentManager.executePendingTransactions()
                assertNull(
                    "InitialSetupBottomSheet must not show when onboarding is completed in Compose mode",
                    activity.supportFragmentManager.findFragmentByTag(InitialSetupBottomSheet.TAG)
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun resetAndroidViewModelFactorySingleton() {
        val factoryClass = ViewModelProvider.AndroidViewModelFactory::class.java
        listOf("_instance", "sInstance").forEach { fieldName ->
            runCatching {
                val field = factoryClass.getDeclaredField(fieldName)
                field.isAccessible = true
                field.set(null, null)
            }
        }
    }

    private fun settleUi(isCompose: Boolean) {
        ShadowLooper.idleMainLooper()
        if (isCompose) {
            composeTestRule.waitForIdle()
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()
        }
    }

    private fun findAllComposeViews(
        root: View,
        excludeSubtreeId: Int = View.NO_ID
    ): List<ComposeView> {
        val result = mutableListOf<ComposeView>()
        fun traverse(view: View) {
            if (excludeSubtreeId != View.NO_ID && view.id == excludeSubtreeId) {
                return
            }
            if (view is ComposeView) {
                result += view
            }
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    traverse(view.getChildAt(i))
                }
            }
        }
        traverse(root)
        return result
    }

    private fun assertLegacyTabSelected(activity: MainActivity, activeTab: MainTab) {
        val activeColor = ContextCompat.getColor(activity, R.color.brand_primary)
        val inactiveColor = ContextCompat.getColor(activity, R.color.text_secondary)
        val icons = mapOf(
            MainTab.TRANSACTIONS to activity.findViewById<ImageView>(R.id.iv_tab_transactions),
            MainTab.ACCOUNTS to activity.findViewById<ImageView>(R.id.iv_tab_accounts),
            MainTab.CHARTS to activity.findViewById<ImageView>(R.id.iv_tab_charts),
            MainTab.SETTINGS to activity.findViewById<ImageView>(R.id.iv_tab_settings)
        )
        val dots = mapOf(
            MainTab.TRANSACTIONS to activity.findViewById<View>(R.id.dot_tab_transactions),
            MainTab.ACCOUNTS to activity.findViewById<View>(R.id.dot_tab_accounts),
            MainTab.CHARTS to activity.findViewById<View>(R.id.dot_tab_charts),
            MainTab.SETTINGS to activity.findViewById<View>(R.id.dot_tab_settings)
        )
        val labels = mapOf(
            MainTab.TRANSACTIONS to activity.findViewById<TextView>(R.id.tv_tab_transactions),
            MainTab.ACCOUNTS to activity.findViewById<TextView>(R.id.tv_tab_accounts),
            MainTab.CHARTS to activity.findViewById<TextView>(R.id.tv_tab_charts),
            MainTab.SETTINGS to activity.findViewById<TextView>(R.id.tv_tab_settings)
        )

        MainTab.entries.forEach { tab ->
            val expectedVisibility = if (tab == activeTab) View.VISIBLE else View.INVISIBLE
            assertEquals("Legacy dot visibility mismatch for $tab", expectedVisibility, dots.getValue(tab).visibility)
            val expectedColor = if (tab == activeTab) activeColor else inactiveColor
            assertEquals("Legacy icon tint mismatch for $tab", expectedColor, icons.getValue(tab).imageTintList?.defaultColor)
            assertEquals("Legacy label color mismatch for $tab", expectedColor, labels.getValue(tab).currentTextColor)
            val expectedStyle = if (tab == activeTab) Typeface.BOLD else Typeface.NORMAL
            val actualStyle = labels.getValue(tab).typeface?.style ?: Typeface.NORMAL
            assertEquals("Legacy label typeface mismatch for $tab", expectedStyle, actualStyle)
        }
    }

    private fun assertComposeTabSelected(activeTab: MainTab) {
        MainTab.entries.forEach { tab ->
            val node = composeTestRule.onNodeWithTag(MainScreenTestTags.tabTag(tab))
            if (tab == activeTab) {
                node.assertIsSelected()
            } else {
                node.assertIsNotSelected()
            }
        }
    }

    private inline fun <reified T : Fragment> assertActiveFragment(activity: MainActivity, tag: String): T {
        activity.supportFragmentManager.executePendingTransactions()
        val fragment = activity.supportFragmentManager.findFragmentByTag(tag)
        assertNotNull("Expected fragment with tag '$tag' to be present", fragment)
        assertTrue(
            "Expected fragment '$tag' to be ${T::class.java.simpleName}, got ${fragment!!::class.java.simpleName}",
            fragment is T
        )
        assertTrue("Expected fragment '$tag' to be added", fragment.isAdded)
        assertFalse("Expected fragment '$tag' to be visible (not hidden)", fragment.isHidden)
        return fragment as T
    }

    private fun assertFragmentHidden(activity: MainActivity, tag: String) {
        val fragment = activity.supportFragmentManager.findFragmentByTag(tag)
        assertNotNull("Expected previously visited fragment '$tag' to remain attached", fragment)
        assertTrue("Expected fragment '$tag' to be hidden", fragment!!.isHidden)
    }
}
