package com.example.accountingprogram.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class MuntjacSemanticColors(
    val expense: Color,
    val expenseSoft: Color,
    val income: Color,
    val incomeSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val secondaryTextAccessible: Color
)

object MuntjacShapes {
    val BottomSheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val HeroCard = RoundedCornerShape(24.dp)
    val Card = RoundedCornerShape(20.dp)
    val Control = RoundedCornerShape(16.dp)
    val Chip = RoundedCornerShape(14.dp)
}

private val LightMuntjacSemanticColors = MuntjacSemanticColors(
    expense = ExpenseColorLight,
    expenseSoft = ExpenseSoftBgLight,
    income = IncomeColorLight,
    incomeSoft = IncomeSoftBgLight,
    warning = WarningColorLight,
    warningSoft = WarningSoftBgLight,
    secondaryTextAccessible = TextSecondaryAccessibleLight
)

private val DarkMuntjacSemanticColors = MuntjacSemanticColors(
    expense = ExpenseColorDark,
    expenseSoft = ExpenseSoftBgDark,
    income = IncomeColorDark,
    incomeSoft = IncomeSoftBgDark,
    warning = WarningColorDark,
    warningSoft = WarningSoftBgDark,
    secondaryTextAccessible = TextSecondaryAccessibleDark
)

val LocalMuntjacColors = staticCompositionLocalOf { LightMuntjacSemanticColors }

private val LightAccountingColorScheme = lightColorScheme(
    primary = BrandPrimaryLight,
    onPrimary = BrandOnPrimaryLight,
    primaryContainer = BrandPrimaryContainerLight,
    onPrimaryContainer = BrandOnPrimaryContainerLight,
    secondaryContainer = NavActiveIndicatorLight,
    onSecondaryContainer = BrandOnPrimaryContainerLight,
    background = AppBackgroundLight,
    surface = CardSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = CardSurfaceSubtleLight,
    onSurfaceVariant = TextSecondaryLight,
    outlineVariant = DividerColorLight
)

private val DarkAccountingColorScheme = darkColorScheme(
    primary = BrandPrimaryDark,
    onPrimary = BrandOnPrimaryDark,
    primaryContainer = BrandPrimaryContainerDark,
    onPrimaryContainer = BrandOnPrimaryContainerDark,
    secondaryContainer = NavActiveIndicatorDark,
    onSecondaryContainer = BrandOnPrimaryContainerDark,
    background = AppBackgroundDark,
    surface = CardSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = CardSurfaceSubtleDark,
    onSurfaceVariant = TextSecondaryDark,
    outlineVariant = DividerColorDark
)

object MuntjacTheme {
    val colors: MuntjacSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMuntjacColors.current
}

@Composable
fun AccountingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkAccountingColorScheme else LightAccountingColorScheme
    val semanticColors = if (darkTheme) DarkMuntjacSemanticColors else LightMuntjacSemanticColors

    CompositionLocalProvider(LocalMuntjacColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AccountingTypography,
            content = content
        )
    }
}
