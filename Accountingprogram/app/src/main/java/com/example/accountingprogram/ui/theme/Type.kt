package com.example.accountingprogram.ui.theme

import androidx.compose.material3.Typography

// Inherits standard Material 3 typography defaults because Base.Theme.Accountingprogram
// does not override TextAppearance styles in themes.xml.
val AccountingTypography = Typography(
    /* Example override if custom typography tokens are introduced later:
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
    */
)
