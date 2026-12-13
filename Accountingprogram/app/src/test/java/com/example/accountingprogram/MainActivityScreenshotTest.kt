package com.example.accountingprogram

import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.accountingprogram.databinding.ActivityMainBinding
import com.example.accountingprogram.ui.main.MainScreen
import com.example.accountingprogram.ui.main.MainScreenTestTags
import com.example.accountingprogram.ui.main.MainTab as ComposeMainTab
import com.example.accountingprogram.ui.main.MainUiState
import com.example.accountingprogram.ui.theme.AccountingTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-notnight-xxhdpi")
class MainActivityScreenshotTest {

    private enum class MainTab {
        TRANSACTIONS,
        ACCOUNTS,
        CHARTS,
        SETTINGS
    }

    class MainShellTestActivity : AppCompatActivity() {
        override fun onCreate(savedInstanceState: Bundle?) {
            setTheme(R.style.Theme_Accountingprogram)
            super.onCreate(savedInstanceState)
        }
    }

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Before
    fun setUp() {
        ShadowLog.stream = System.out
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        ComposeMigrationFlags.reset()
    }

    @After
    fun tearDown() {
        ComposeMigrationFlags.reset()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-notnight-xxhdpi")
    fun lightTheme_tabStates() {
        val controller = Robolectric.buildActivity(MainShellTestActivity::class.java).create()
        val activity = controller.get()
        val binding = ActivityMainBinding.inflate(activity.layoutInflater)
        activity.setContentView(binding.root)
        controller.start().resume().visible()
        ShadowLooper.idleMainLooper()

        val bgColor = ContextCompat.getColor(activity, R.color.app_background)
        assertEquals(Color.parseColor("#FAF7F2"), bgColor)
        assertCommonShellStructure(activity, binding)

        // State 1: Initial default state (Transactions tab active)
        applyDockSelection(activity, binding, MainTab.TRANSACTIONS)
        ShadowLooper.idleMainLooper()
        assertTabSelection(activity, binding, MainTab.TRANSACTIONS)
        val bmp01 = captureRoot(activity, bgColor, "lightTheme_tabStates_01_transactionsSelected")

        // State 2: Accounts tab selected
        applyDockSelection(activity, binding, MainTab.ACCOUNTS)
        ShadowLooper.idleMainLooper()
        assertTabSelection(activity, binding, MainTab.ACCOUNTS)
        val bmp02 = captureRoot(activity, bgColor, "lightTheme_tabStates_02_accountsSelected")
        assertFalse("Accounts tab capture must differ from Transactions tab capture", bmp01.sameAs(bmp02))

        // State 3: Charts tab selected
        applyDockSelection(activity, binding, MainTab.CHARTS)
        ShadowLooper.idleMainLooper()
        assertTabSelection(activity, binding, MainTab.CHARTS)
        val bmp03 = captureRoot(activity, bgColor, "lightTheme_tabStates_03_chartsSelected")
        assertFalse("Charts tab capture must differ from Accounts tab capture", bmp02.sameAs(bmp03))

        // State 4: Settings tab selected
        applyDockSelection(activity, binding, MainTab.SETTINGS)
        ShadowLooper.idleMainLooper()
        assertTabSelection(activity, binding, MainTab.SETTINGS)
        val bmp04 = captureRoot(activity, bgColor, "lightTheme_tabStates_04_settingsSelected")
        assertFalse("Settings tab capture must differ from Charts tab capture", bmp03.sameAs(bmp04))

        controller.pause().stop().destroy()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-night-xxhdpi")
    fun darkTheme_tabStates() {
        val controller = Robolectric.buildActivity(MainShellTestActivity::class.java).create()
        val activity = controller.get()
        val binding = ActivityMainBinding.inflate(activity.layoutInflater)
        activity.setContentView(binding.root)
        controller.start().resume().visible()
        ShadowLooper.idleMainLooper()

        val bgColor = ContextCompat.getColor(activity, R.color.app_background)
        assertEquals(Color.parseColor("#1B1613"), bgColor)
        assertCommonShellStructure(activity, binding)

        // State 1: Dark mode default state (Transactions tab active)
        applyDockSelection(activity, binding, MainTab.TRANSACTIONS)
        ShadowLooper.idleMainLooper()
        assertTabSelection(activity, binding, MainTab.TRANSACTIONS)
        val bmp01 = captureRoot(activity, bgColor, "darkTheme_tabStates_01_transactionsSelected")

        // State 2: Dark mode alternate tab (Charts tab active)
        applyDockSelection(activity, binding, MainTab.CHARTS)
        ShadowLooper.idleMainLooper()
        assertTabSelection(activity, binding, MainTab.CHARTS)
        val bmp02 = captureRoot(activity, bgColor, "darkTheme_tabStates_02_chartsSelected")
        assertFalse("Dark mode Charts capture must differ from Transactions capture", bmp01.sameAs(bmp02))

        controller.pause().stop().destroy()
    }

    private fun assertCommonShellStructure(activity: AppCompatActivity, binding: ActivityMainBinding) {
        val root = activity.window.decorView.rootView
        assertEquals(1080, root.width)
        assertEquals(2400, root.height)

        assertEquals(View.VISIBLE, binding.fragmentContainer.visibility)
        assertEquals(View.VISIBLE, binding.navDivider.visibility)
        assertEquals(View.VISIBLE, binding.bottomDock.visibility)
        assertEquals(View.VISIBLE, binding.fabQuickAdd.visibility)
        assertTrue(binding.fabQuickAdd.isEnabled)
        assertEquals(activity.getString(R.string.quick_add), binding.fabQuickAdd.contentDescription)

        assertEquals(activity.getString(R.string.nav_transactions), binding.tvTabTransactions.text.toString())
        assertEquals(activity.getString(R.string.nav_accounts), binding.tvTabAccounts.text.toString())
        assertEquals(activity.getString(R.string.nav_charts), binding.tvTabCharts.text.toString())
        assertEquals(activity.getString(R.string.nav_settings), binding.tvTabSettings.text.toString())

        assertTrue(binding.navTabTransactions.isClickable)
        assertTrue(binding.navTabAccounts.isClickable)
        assertTrue(binding.navTabCharts.isClickable)
        assertTrue(binding.navTabSettings.isClickable)
    }

    private fun applyDockSelection(
        activity: AppCompatActivity,
        binding: ActivityMainBinding,
        activeTab: MainTab
    ) {
        val activeColor = ContextCompat.getColor(activity, R.color.brand_primary)
        val inactiveColor = ContextCompat.getColor(activity, R.color.text_secondary)

        fun styleTab(icon: ImageView, label: TextView, dot: View, isActive: Boolean) {
            val color = if (isActive) activeColor else inactiveColor
            icon.imageTintList = ColorStateList.valueOf(color)
            label.setTextColor(color)
            label.setTypeface(null, if (isActive) Typeface.BOLD else Typeface.NORMAL)
            dot.visibility = if (isActive) View.VISIBLE else View.INVISIBLE
        }

        styleTab(
            binding.ivTabTransactions,
            binding.tvTabTransactions,
            binding.dotTabTransactions,
            activeTab == MainTab.TRANSACTIONS
        )
        styleTab(
            binding.ivTabAccounts,
            binding.tvTabAccounts,
            binding.dotTabAccounts,
            activeTab == MainTab.ACCOUNTS
        )
        styleTab(
            binding.ivTabCharts,
            binding.tvTabCharts,
            binding.dotTabCharts,
            activeTab == MainTab.CHARTS
        )
        styleTab(
            binding.ivTabSettings,
            binding.tvTabSettings,
            binding.dotTabSettings,
            activeTab == MainTab.SETTINGS
        )
        binding.root.requestLayout()
        binding.root.invalidate()
    }

    private fun assertTabSelection(
        activity: AppCompatActivity,
        binding: ActivityMainBinding,
        activeTab: MainTab
    ) {
        val activeColor = ContextCompat.getColor(activity, R.color.brand_primary)
        val inactiveColor = ContextCompat.getColor(activity, R.color.text_secondary)

        fun verifyTab(label: TextView, dot: View, expectedActive: Boolean) {
            assertEquals(if (expectedActive) activeColor else inactiveColor, label.currentTextColor)
            assertEquals(expectedActive, label.typeface?.isBold == true)
            assertEquals(if (expectedActive) View.VISIBLE else View.INVISIBLE, dot.visibility)
        }

        verifyTab(binding.tvTabTransactions, binding.dotTabTransactions, activeTab == MainTab.TRANSACTIONS)
        verifyTab(binding.tvTabAccounts, binding.dotTabAccounts, activeTab == MainTab.ACCOUNTS)
        verifyTab(binding.tvTabCharts, binding.dotTabCharts, activeTab == MainTab.CHARTS)
        verifyTab(binding.tvTabSettings, binding.dotTabSettings, activeTab == MainTab.SETTINGS)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-notnight-xxhdpi")
    fun lightTheme_tabStates_compose() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(true)
        assertTrue(ComposeMigrationFlags.isMainActivityComposeEnabled())

        val controller = Robolectric.buildActivity(MainShellTestActivity::class.java).create()
        val activity = controller.get()
        var uiState by mutableStateOf(MainUiState(activeTab = ComposeMainTab.TRANSACTIONS))
        val composeView = ComposeView(activity).apply {
            tag = "activity_main_compose"
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setContent {
                AccountingTheme {
                    MainScreen(
                        uiState = uiState,
                        onSelectTab = { tab -> uiState = uiState.copy(activeTab = tab) },
                        onQuickAddClick = {}
                    )
                }
            }
        }
        activity.setContentView(composeView)
        controller.start().resume().visible()
        settleCompose()

        val bgColor = ContextCompat.getColor(activity, R.color.app_background)
        assertEquals(Color.parseColor("#FAF7F2"), bgColor)
        assertCommonComposeShellStructure(activity, composeView)

        // State 1: Initial default state (Transactions tab active)
        uiState = MainUiState(activeTab = ComposeMainTab.TRANSACTIONS)
        settleCompose()
        assertComposeTabSelection(ComposeMainTab.TRANSACTIONS)
        val bmp01 = captureRoot(activity, bgColor, "lightTheme_tabStates_01_transactionsSelected", subDir = "compose")

        // State 2: Accounts tab selected
        uiState = MainUiState(activeTab = ComposeMainTab.ACCOUNTS)
        settleCompose()
        assertComposeTabSelection(ComposeMainTab.ACCOUNTS)
        val bmp02 = captureRoot(activity, bgColor, "lightTheme_tabStates_02_accountsSelected", subDir = "compose")
        assertFalse("Compose Accounts tab capture must differ from Transactions tab capture", bmp01.sameAs(bmp02))

        // State 3: Charts tab selected
        uiState = MainUiState(activeTab = ComposeMainTab.CHARTS)
        settleCompose()
        assertComposeTabSelection(ComposeMainTab.CHARTS)
        val bmp03 = captureRoot(activity, bgColor, "lightTheme_tabStates_03_chartsSelected", subDir = "compose")
        assertFalse("Compose Charts tab capture must differ from Accounts tab capture", bmp02.sameAs(bmp03))

        // State 4: Settings tab selected
        uiState = MainUiState(activeTab = ComposeMainTab.SETTINGS)
        settleCompose()
        assertComposeTabSelection(ComposeMainTab.SETTINGS)
        val bmp04 = captureRoot(activity, bgColor, "lightTheme_tabStates_04_settingsSelected", subDir = "compose")
        assertFalse("Compose Settings tab capture must differ from Charts tab capture", bmp03.sameAs(bmp04))

        controller.pause().stop().destroy()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-night-xxhdpi")
    fun darkTheme_tabStates_compose() {
        ComposeMigrationFlags.setMainActivityComposeEnabled(true)
        assertTrue(ComposeMigrationFlags.isMainActivityComposeEnabled())

        val controller = Robolectric.buildActivity(MainShellTestActivity::class.java).create()
        val activity = controller.get()
        var uiState by mutableStateOf(MainUiState(activeTab = ComposeMainTab.TRANSACTIONS))
        val composeView = ComposeView(activity).apply {
            tag = "activity_main_compose"
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setContent {
                AccountingTheme {
                    MainScreen(
                        uiState = uiState,
                        onSelectTab = { tab -> uiState = uiState.copy(activeTab = tab) },
                        onQuickAddClick = {}
                    )
                }
            }
        }
        activity.setContentView(composeView)
        controller.start().resume().visible()
        settleCompose()

        val bgColor = ContextCompat.getColor(activity, R.color.app_background)
        assertEquals(Color.parseColor("#1B1613"), bgColor)
        assertCommonComposeShellStructure(activity, composeView)

        // State 1: Dark mode default state (Transactions tab active)
        uiState = MainUiState(activeTab = ComposeMainTab.TRANSACTIONS)
        settleCompose()
        assertComposeTabSelection(ComposeMainTab.TRANSACTIONS)
        val bmp01 = captureRoot(activity, bgColor, "darkTheme_tabStates_01_transactionsSelected", subDir = "compose")

        // State 2: Dark mode alternate tab (Charts tab active)
        uiState = MainUiState(activeTab = ComposeMainTab.CHARTS)
        settleCompose()
        assertComposeTabSelection(ComposeMainTab.CHARTS)
        val bmp02 = captureRoot(activity, bgColor, "darkTheme_tabStates_02_chartsSelected", subDir = "compose")
        assertFalse("Compose Dark mode Charts capture must differ from Transactions capture", bmp01.sameAs(bmp02))

        controller.pause().stop().destroy()
    }

    private fun settleCompose() {
        ShadowLooper.idleMainLooper()
        composeTestRule.waitForIdle()
        ShadowLooper.idleMainLooper()
        composeTestRule.waitForIdle()
    }

    private fun assertCommonComposeShellStructure(
        activity: AppCompatActivity,
        composeView: ComposeView
    ) {
        val root = activity.window.decorView.rootView
        assertEquals(1080, root.width)
        assertEquals(2400, root.height)
        assertTrue("ComposeView must be attached to window", composeView.isAttachedToWindow)
        assertEquals(View.VISIBLE, composeView.visibility)

        composeTestRule.onNodeWithTag(MainScreenTestTags.ROOT).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainScreenTestTags.FRAGMENT_CONTAINER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainScreenTestTags.NAV_DIVIDER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainScreenTestTags.BOTTOM_DOCK).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MainScreenTestTags.FAB_QUICK_ADD).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(activity.getString(R.string.quick_add)).assertIsDisplayed()

        composeTestRule.onNodeWithText(activity.getString(R.string.nav_transactions)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.nav_accounts)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.nav_charts)).assertIsDisplayed()
        composeTestRule.onNodeWithText(activity.getString(R.string.nav_settings)).assertIsDisplayed()
    }

    private fun assertComposeTabSelection(activeTab: ComposeMainTab) {
        for (tab in ComposeMainTab.entries) {
            val node = composeTestRule.onNodeWithTag(MainScreenTestTags.tabTag(tab))
            if (tab == activeTab) {
                node.assertIsSelected()
            } else {
                node.assertIsNotSelected()
            }
        }
    }

    private fun captureRoot(
        activity: AppCompatActivity,
        backgroundColor: Int,
        fileName: String,
        subDir: String? = null
    ): Bitmap {
        val root = activity.window.decorView.rootView
        assertTrue("Root view width must be > 0", root.width > 0)
        assertTrue("Root view height must be > 0", root.height > 0)
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(backgroundColor)
        root.draw(canvas)
        saveScreenshot(bitmap, fileName, subDir)
        return bitmap
    }

    private fun saveScreenshot(bitmap: Bitmap, fileName: String, subDir: String? = null) {
        val baseDir = File("build/outputs/screenshots/${this::class.java.simpleName}")
        val localDir = if (subDir != null) File(baseDir, subDir) else baseDir
        if (!localDir.exists()) {
            localDir.mkdirs()
        }
        val file = File(localDir, "$fileName.png")
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            println("SCREENSHOT_DIR: ${localDir.absolutePath}")
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    companion object {
        @JvmStatic
        @BeforeClass
        fun clearScreenshotOutputDir() {
            val localDir = File("build/outputs/screenshots/${MainActivityScreenshotTest::class.java.simpleName}")
            if (localDir.exists()) {
                localDir.deleteRecursively()
            }
        }
    }
}
