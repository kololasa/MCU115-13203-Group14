package com.example.accountingprogram.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val AccountingLightColorScheme = lightColorScheme(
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

private val AccountingDarkColorScheme = darkColorScheme(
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

@Composable
fun AccountingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        AccountingDarkColorScheme
    } else {
        AccountingLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AccountingTypography,
        content = content
    )
}
