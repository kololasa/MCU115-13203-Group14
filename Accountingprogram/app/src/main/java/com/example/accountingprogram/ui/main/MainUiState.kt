package com.example.accountingprogram.ui.main

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.accountingprogram.R

enum class MainTab(
    val tag: String,
    @DrawableRes val iconRes: Int,
    @StringRes val labelRes: Int
) {
    TRANSACTIONS(
        tag = "tab_transactions",
        iconRes = R.drawable.ic_nav_transactions,
        labelRes = R.string.nav_transactions
    ),
    ACCOUNTS(
        tag = "tab_accounts",
        iconRes = R.drawable.ic_nav_accounts,
        labelRes = R.string.nav_accounts
    ),
    CHARTS(
        tag = "tab_charts",
        iconRes = R.drawable.ic_nav_charts,
        labelRes = R.string.nav_charts
    ),
    SETTINGS(
        tag = "tab_settings",
        iconRes = R.drawable.ic_nav_settings,
        labelRes = R.string.nav_settings
    );

    companion object {
        fun fromTag(tag: String?): MainTab =
            entries.firstOrNull { it.tag == tag } ?: TRANSACTIONS
    }
}

@Immutable
data class MainUiState(
    val activeTab: MainTab = MainTab.TRANSACTIONS,
    val tabPopEventId: Int = 0
)
