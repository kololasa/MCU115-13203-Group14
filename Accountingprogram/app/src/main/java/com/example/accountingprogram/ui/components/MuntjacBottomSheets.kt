package com.example.accountingprogram.ui.components

import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toDrawable
import androidx.fragment.app.Fragment
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.accountingprogram.R
import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.data.AccountType
import com.example.accountingprogram.reminder.AppPreferences
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.ui.theme.AppBackgroundDark
import com.example.accountingprogram.ui.theme.AppBackgroundLight
import com.example.accountingprogram.ui.theme.BrandPrimaryDark
import com.example.accountingprogram.ui.theme.BrandPrimaryLight
import com.example.accountingprogram.ui.theme.MuntjacShapes
import com.example.accountingprogram.ui.theme.MuntjacTheme
import com.example.accountingprogram.util.CategoryIconCatalog
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.TaiwanInvoiceMatcher
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import java.util.Calendar

/**
 * Hosts any Jetpack Compose bottom sheet cleanly from a Fragment using Material BottomSheetDialog
 * with transparent chrome, 28dp top corners, and full-expanded single-hand ergonomics.
 */
fun Fragment.showMuntjacSheet(
    content: @Composable (dismiss: () -> Unit) -> Unit
): BottomSheetDialog {
    val ctx = requireContext()
    val dialog = BottomSheetDialog(ctx, R.style.ThemeOverlay_Accounting_BottomSheet)
    val composeView = ComposeView(ctx).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        setViewTreeLifecycleOwner(viewLifecycleOwner)
        setViewTreeSavedStateRegistryOwner(this@showMuntjacSheet)
        setContent {
            AccountingTheme {
                content { dialog.dismiss() }
            }
        }
    }
    dialog.setContentView(composeView)
    dialog.setOnShowListener {
        val bottomSheet = dialog.findViewById<android.view.View>(
            com.google.android.material.R.id.design_bottom_sheet
        )
        bottomSheet?.background = AndroidColor.TRANSPARENT.toDrawable()
        if (bottomSheet != null) {
            val behavior = BottomSheetBehavior.from(bottomSheet)
            behavior.skipCollapsed = true
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
        }
    }
    dialog.show()
    return dialog
}

@Composable
fun MuntjacSheetFrame(
    title: String,
    subtitle: String? = null,
    headerAction: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding(),
        shape = MuntjacShapes.BottomSheet,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 18.dp)
        ) {
            // Drag Handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
            Spacer(Modifier.height(14.dp))

            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = subtitle,
                            fontSize = 12.sp,
                            color = MuntjacTheme.colors.secondaryTextAccessible,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (headerAction != null) {
                    Spacer(Modifier.width(8.dp))
                    headerAction()
                }
            }

            Spacer(Modifier.height(16.dp))

            // Scrollable Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                content = content
            )

            if (bottomBar != null) {
                Spacer(Modifier.height(16.dp))
                bottomBar()
            }
        }
    }
}

@Composable
fun MuntjacPrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false,
    enabled: Boolean = true
) {
    val container = if (isDestructive) MuntjacTheme.colors.expense else MaterialTheme.colorScheme.primary
    val contentColor = if (isDestructive) Color.White else MaterialTheme.colorScheme.onPrimary
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MuntjacShapes.Control,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MuntjacSecondaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        shape = MuntjacShapes.Control,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun muntjacTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MuntjacTheme.colors.secondaryTextAccessible,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface
)

// ============================================================================
// 1. Confirmation Bottom Sheet (replaces all destructive / confirm AlertDialogs)
// ============================================================================

fun Fragment.showMuntjacConfirmSheet(
    title: String,
    message: String,
    confirmText: String = "確定",
    cancelText: String = "取消",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit
) {
    showMuntjacSheet { dismiss ->
        MuntjacSheetFrame(
            title = title,
            subtitle = if (isDestructive) "請確認此操作" else null,
            bottomBar = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MuntjacSecondaryCta(
                        text = cancelText,
                        onClick = dismiss,
                        modifier = Modifier.weight(1f)
                    )
                    MuntjacPrimaryCta(
                        text = confirmText,
                        isDestructive = isDestructive,
                        onClick = {
                            dismiss()
                            onConfirm()
                        },
                        modifier = Modifier.weight(1.3f)
                    )
                }
            }
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MuntjacShapes.Card,
                color = if (isDestructive) MuntjacTheme.colors.expenseSoft
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(
                    1.dp,
                    if (isDestructive) MuntjacTheme.colors.expense.copy(alpha = 0.25f)
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Text(
                    text = message,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

// ============================================================================
// 2. Budget Editor Bottom Sheet (Monthly & Per-Category Budgets)
// ============================================================================

fun Fragment.showMuntjacBudgetSheet(
    title: String,
    subtitle: String = "輸入每月上限金額，或點擊快速金額籌碼",
    currentBudgetCents: Long,
    onSaveBudgetCents: (Long) -> Unit
) {
    showMuntjacSheet { dismiss ->
        MuntjacBudgetSheetContent(
            title = title,
            subtitle = subtitle,
            currentBudgetCents = currentBudgetCents,
            onDismiss = dismiss,
            onSaveBudgetCents = { cents ->
                onSaveBudgetCents(cents)
                dismiss()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuntjacBudgetSheetContent(
    title: String,
    subtitle: String,
    currentBudgetCents: Long,
    onDismiss: () -> Unit,
    onSaveBudgetCents: (Long) -> Unit
) {
    var rawText by remember(currentBudgetCents) {
        mutableStateOf(
            if (currentBudgetCents > 0L) Formatters.formatEditableAmount(currentBudgetCents) else ""
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val presets = listOf(3_000L, 5_000L, 10_000L, 15_000L, 20_000L, 30_000L)

    MuntjacSheetFrame(
        title = title,
        subtitle = subtitle,
        headerAction = if (currentBudgetCents > 0L) {
            {
                TextButton(onClick = { onSaveBudgetCents(0L) }) {
                    Text(
                        text = "取消預算",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MuntjacTheme.colors.expense
                    )
                }
            }
        } else null,
        bottomBar = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MuntjacSecondaryCta(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.9f)
                )
                MuntjacPrimaryCta(
                    text = "儲存預算",
                    onClick = {
                        val trimmed = rawText.trim()
                        if (trimmed.isEmpty()) {
                            onSaveBudgetCents(0L)
                        } else {
                            val cents = Formatters.parseCurrencyToCents(trimmed)
                            if (cents == null || cents < 0L) {
                                errorMsg = "請輸入有效的金額"
                            } else {
                                onSaveBudgetCents(cents)
                            }
                        }
                    },
                    modifier = Modifier.weight(1.4f)
                )
            }
        }
    ) {
        OutlinedTextField(
            value = rawText,
            onValueChange = {
                rawText = it
                errorMsg = null
            },
            label = { Text("每月預算上限（NT$）") },
            placeholder = { Text("例：15000（留空代表取消）") },
            singleLine = true,
            shape = MuntjacShapes.Control,
            colors = muntjacTextFieldColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = errorMsg != null,
            supportingText = errorMsg?.let { msg -> { Text(msg, color = MuntjacTheme.colors.expense) } },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))
        Text(
            text = "快速帶入常用金額",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MuntjacTheme.colors.secondaryTextAccessible
        )
        Spacer(Modifier.height(8.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { dollars ->
                val isSelected = rawText.trim() == dollars.toString()
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            rawText = dollars.toString()
                            errorMsg = null
                        }
                ) {
                    Text(
                        text = Formatters.formatCurrency(dollars * 100L),
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

// ============================================================================
// 3. Text Input Bottom Sheet (Save Quick Template)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
fun Fragment.showMuntjacTextInputSheet(
    title: String,
    subtitle: String,
    label: String,
    initialValue: String,
    suggestions: List<String> = emptyList(),
    confirmText: String = "儲存",
    onConfirm: (String) -> Unit
) {
    showMuntjacSheet { dismiss ->
        var text by remember { mutableStateOf(initialValue) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        MuntjacSheetFrame(
            title = title,
            subtitle = subtitle,
            bottomBar = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MuntjacSecondaryCta(text = "取消", onClick = dismiss, modifier = Modifier.weight(0.9f))
                    MuntjacPrimaryCta(
                        text = confirmText,
                        onClick = {
                            val trimmed = text.trim()
                            if (trimmed.isEmpty()) {
                                errorMsg = "請輸入名稱"
                            } else {
                                dismiss()
                                onConfirm(trimmed)
                            }
                        },
                        modifier = Modifier.weight(1.4f)
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    errorMsg = null
                },
                label = { Text(label) },
                singleLine = true,
                shape = MuntjacShapes.Control,
                colors = muntjacTextFieldColors(),
                isError = errorMsg != null,
                supportingText = errorMsg?.let { msg -> { Text(msg, color = MuntjacTheme.colors.expense) } },
                modifier = Modifier.fillMaxWidth()
            )

            if (suggestions.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestions.forEach { chip ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    text = chip
                                    errorMsg = null
                                }
                        ) {
                            Text(
                                text = chip,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 4. Year-Month Grid Picker Sheet (replaces legacy NumberPicker AlertDialog)
// ============================================================================

fun Fragment.showMuntjacYearMonthSheet(
    initialYear: Int,
    initialMonth: Int,
    onSelected: (year: Int, month: Int) -> Unit
) {
    showMuntjacSheet { dismiss ->
        var year by remember { mutableIntStateOf(initialYear) }
        val (todayYear, todayMonth) = remember { Formatters.currentYearMonth() }

        MuntjacSheetFrame(
            title = "選擇年份與月份",
            subtitle = "點擊月份即可切換帳本檢視區間",
            headerAction = {
                TextButton(
                    onClick = {
                        dismiss()
                        onSelected(todayYear, todayMonth)
                    }
                ) {
                    Text(
                        text = "回到本月",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        ) {
            // Year Switcher Pill
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MuntjacShapes.Control,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FilledTonalButton(
                        onClick = { year = (year - 1).coerceAtLeast(2000) },
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("‹ 上一年", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = "${year}年",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FilledTonalButton(
                        onClick = { year = (year + 1).coerceAtMost(2100) },
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("下一年 ›", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 4x3 Month Grid
            for (row in 0 until 3) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (col in 0 until 4) {
                        val m = row * 4 + col + 1
                        val isCurrentSelected = year == initialYear && m == initialMonth
                        val isToday = year == todayYear && m == todayMonth
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(MuntjacShapes.Control)
                                .clickable {
                                    dismiss()
                                    onSelected(year, m)
                                },
                            shape = MuntjacShapes.Control,
                            color = if (isCurrentSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.background,
                            border = BorderStroke(
                                width = if (isToday && !isCurrentSelected) 1.5.dp else 1.dp,
                                color = when {
                                    isCurrentSelected -> MaterialTheme.colorScheme.primary
                                    isToday -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${m}月",
                                    fontSize = 14.sp,
                                    fontWeight = if (isCurrentSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCurrentSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 5. Theme Picker Bottom Sheet (replaces setSingleChoiceItems AlertDialog)
// ============================================================================

fun Fragment.showMuntjacThemePickerSheet(
    currentMode: Int,
    onSelectMode: (Int) -> Unit
) {
    showMuntjacSheet { dismiss ->
        val options = listOf(
            Triple(AppPreferences.THEME_SYSTEM, "跟隨系統", "自動同步手機的淺色或深色外觀"),
            Triple(AppPreferences.THEME_LIGHT, "淺色奶油風", "燕麥米白畫布 × 山羌暖棕質感"),
            Triple(AppPreferences.THEME_DARK, "深色拿鐵風", "深夜山林暖咖，低眩光更護眼")
        )

        MuntjacSheetFrame(
            title = "選擇介面主題",
            subtitle = "隨時切換溫暖奶油淺色或深夜拿鐵暗色"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                options.forEach { (mode, title, desc) ->
                    val selected = mode == currentMode
                    val swatchBg = when (mode) {
                        AppPreferences.THEME_DARK -> AppBackgroundDark
                        AppPreferences.THEME_LIGHT -> AppBackgroundLight
                        else -> MaterialTheme.colorScheme.primaryContainer
                    }
                    val swatchAccent = when (mode) {
                        AppPreferences.THEME_DARK -> BrandPrimaryDark
                        else -> BrandPrimaryLight
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MuntjacShapes.Card)
                            .clickable {
                                dismiss()
                                onSelectMode(mode)
                            },
                        shape = MuntjacShapes.Card,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(swatchBg)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(swatchAccent)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = desc,
                                    fontSize = 12.sp,
                                    color = MuntjacTheme.colors.secondaryTextAccessible,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (selected) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = "使用中",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 6. Calendar Date Picker Bottom Sheet (replaces system DatePickerDialog)
// ============================================================================

fun Fragment.showMuntjacDatePickerSheet(
    initialTimestampMillis: Long,
    onDateSelected: (year: Int, monthZeroBased: Int, dayOfMonth: Int) -> Unit
) {
    showMuntjacSheet { dismiss ->
        val initCal = remember(initialTimestampMillis) {
            Calendar.getInstance().apply { timeInMillis = initialTimestampMillis }
        }
        var displayYear by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
        var displayMonth by remember { mutableIntStateOf(initCal.get(Calendar.MONTH) + 1) } // 1..12
        val selectedYear = initCal.get(Calendar.YEAR)
        val selectedMonth = initCal.get(Calendar.MONTH) + 1
        val selectedDay = initCal.get(Calendar.DAY_OF_MONTH)

        val (leadingBlanks, daysInMonth) = remember(displayYear, displayMonth) {
            val c = Calendar.getInstance().apply {
                clear()
                set(displayYear, displayMonth - 1, 1)
            }
            (c.get(Calendar.DAY_OF_WEEK) - 1) to c.getActualMaximum(Calendar.DAY_OF_MONTH)
        }
        val weeks = ((leadingBlanks + daysInMonth + 6) / 7)

        fun pickOffsetFromToday(daysOffset: Int) {
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, daysOffset) }
            dismiss()
            onDateSelected(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
        }

        MuntjacSheetFrame(
            title = "選擇記帳日期",
            subtitle = "可快速點選今天／昨天，或在月曆中挑選日期"
        ) {
            // Quick Shortcut Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("今天" to 0, "昨天" to -1, "前天" to -2).forEach { (label, offset) ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable { pickOffsetFromToday(offset) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Month Navigation Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = {
                        if (displayMonth == 1) {
                            displayYear -= 1
                            displayMonth = 12
                        } else {
                            displayMonth -= 1
                        }
                    }
                ) {
                    Text("‹ 上個月", fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = Formatters.formatYearMonth(displayYear, displayMonth),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = {
                        if (displayMonth == 12) {
                            displayYear += 1
                            displayMonth = 1
                        } else {
                            displayMonth += 1
                        }
                    }
                ) {
                    Text("下個月 ›", fontWeight = FontWeight.SemiBold)
                }
            }

            // Weekday Labels
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("日", "一", "二", "三", "四", "五", "六").forEachIndexed { idx, wd ->
                    Text(
                        text = wd,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (idx == 0 || idx == 6) MuntjacTheme.colors.expense
                        else MuntjacTheme.colors.secondaryTextAccessible
                    )
                }
            }
            Spacer(Modifier.height(6.dp))

            // Day Grid
            for (week in 0 until weeks) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val day = week * 7 + col - leadingBlanks + 1
                        if (day !in 1..daysInMonth) {
                            Spacer(modifier = Modifier.weight(1f).height(42.dp))
                        } else {
                            val isSelected = displayYear == selectedYear &&
                                displayMonth == selectedMonth &&
                                day == selectedDay
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                    )
                                    .clickable {
                                        dismiss()
                                        onDateSelected(displayYear, displayMonth - 1, day)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = day.toString(),
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 7. Reminder Time Picker Bottom Sheet (replaces system TimePickerDialog)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
fun Fragment.showMuntjacTimePickerSheet(
    initialHour: Int,
    initialMinute: Int,
    onTimeSelected: (hour: Int, minute: Int) -> Unit
) {
    showMuntjacSheet { dismiss ->
        var hour by remember { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
        var minute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }
        val presets = listOf(8 to 30, 12 to 30, 19 to 0, 21 to 0, 22 to 0, 23 to 0)

        MuntjacSheetFrame(
            title = "設定每日提醒時間",
            subtitle = "挑選固定記帳時段，培養輕鬆記帳習慣",
            bottomBar = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MuntjacSecondaryCta(text = "取消", onClick = dismiss, modifier = Modifier.weight(0.9f))
                    MuntjacPrimaryCta(
                        text = "套用 ${AppPreferences.formatTime(hour, minute)}",
                        onClick = {
                            dismiss()
                            onTimeSelected(hour, minute)
                        },
                        modifier = Modifier.weight(1.4f)
                    )
                }
            }
        ) {
            // Big Tactile Hour / Minute Steppers
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MuntjacShapes.Card,
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TimeStepperColumn(
                        label = "時",
                        valueText = String.format(java.util.Locale.US, "%02d", hour),
                        onIncrement = { hour = (hour + 1) % 24 },
                        onDecrement = { hour = (hour + 23) % 24 }
                    )
                    Text(
                        text = ":",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TimeStepperColumn(
                        label = "分",
                        valueText = String.format(java.util.Locale.US, "%02d", minute),
                        onIncrement = { minute = (minute + 5) % 60 },
                        onDecrement = { minute = (minute + 55) % 60 }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "常用提醒時段",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MuntjacTheme.colors.secondaryTextAccessible
            )
            Spacer(Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (h, m) ->
                    val active = hour == h && minute == m
                    Surface(
                        shape = CircleShape,
                        color = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                hour = h
                                minute = m
                            }
                    ) {
                        Text(
                            text = AppPreferences.formatTime(h, m),
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeStepperColumn(
    label: String,
    valueText: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, fontSize = 11.sp, color = MuntjacTheme.colors.secondaryTextAccessible)
        Spacer(Modifier.height(6.dp))
        FilledTonalButton(
            onClick = onIncrement,
            shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(44.dp)
        ) {
            Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = valueText,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        FilledTonalButton(
            onClick = onDecrement,
            shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(44.dp)
        ) {
            Text("−", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ============================================================================
// 8. Custom Account Editor Bottom Sheet (replaces AccountsFragment AlertDialog)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
fun Fragment.showMuntjacAccountEditorSheet(
    existing: AccountEntity?,
    onSave: (name: String, type: AccountType, balanceCents: Long) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    showMuntjacSheet { dismiss ->
        var name by remember { mutableStateOf(existing?.name.orEmpty()) }
        var balanceText by remember {
            mutableStateOf(
                if (existing != null) Formatters.formatEditableAmount(existing.balanceCents) else "0"
            )
        }
        var selectedType by remember { mutableStateOf(existing?.type ?: AccountType.BANK) }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        val isBuiltIn = existing != null && existing.id in 1L..3L

        MuntjacSheetFrame(
            title = if (existing == null) "新增自訂帳戶" else "編輯「${existing.name}」",
            subtitle = if (existing == null) "支援銀行、電子支付、信用卡負債與投資帳戶"
            else "調整目前餘額或更新帳戶設定",
            headerAction = if (existing != null && !isBuiltIn && onDelete != null) {
                {
                    TextButton(
                        onClick = {
                            dismiss()
                            onDelete()
                        }
                    ) {
                        Text(
                            text = "刪除帳戶",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MuntjacTheme.colors.expense
                        )
                    }
                }
            } else null,
            bottomBar = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MuntjacSecondaryCta(text = "取消", onClick = dismiss, modifier = Modifier.weight(0.9f))
                    MuntjacPrimaryCta(
                        text = if (existing == null) "建立帳戶" else "儲存變更",
                        onClick = {
                            val trimmed = name.trim()
                            val cents = Formatters.parseCurrencyToCents(balanceText)
                            when {
                                trimmed.isEmpty() -> errorMsg = "請輸入帳戶名稱"
                                cents == null -> errorMsg = "請輸入有效的金額（可輸入負數）"
                                else -> {
                                    dismiss()
                                    onSave(trimmed, if (isBuiltIn) existing.type else selectedType, cents)
                                }
                            }
                        },
                        modifier = Modifier.weight(1.4f)
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMsg = null
                },
                label = { Text("帳戶名稱（例：台新 Richart、玉山信用卡）") },
                singleLine = true,
                shape = MuntjacShapes.Control,
                colors = muntjacTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = balanceText,
                onValueChange = {
                    balanceText = it
                    errorMsg = null
                },
                label = { Text("目前餘額（信用卡待繳可輸入負數）") },
                singleLine = true,
                shape = MuntjacShapes.Control,
                colors = muntjacTextFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            if (!isBuiltIn) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "帳戶類型",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MuntjacTheme.colors.secondaryTextAccessible
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AccountType.entries.forEach { accType ->
                        val active = accType == selectedType
                        val accent = Color(accType.colorHex)
                        Surface(
                            shape = MuntjacShapes.Chip,
                            color = if (active) accent.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.background,
                            border = BorderStroke(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) accent else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(MuntjacShapes.Chip)
                                .clickable { selectedType = accType }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(CategoryIconCatalog.iconResForKey(accType.iconKey)),
                                    contentDescription = null,
                                    tint = if (active) accent else MuntjacTheme.colors.secondaryTextAccessible,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (accType.isLiability) "${accType.displayName}（負債）"
                                    else accType.displayName,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) MaterialTheme.colorScheme.onSurface
                                    else MuntjacTheme.colors.secondaryTextAccessible
                                )
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = errorMsg!!,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MuntjacTheme.colors.expense
                )
            }
        }
    }
}

// ============================================================================
// 9. Add Custom Category Bottom Sheet (replaces DialogAddCategoryBinding AlertDialog)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
fun Fragment.showMuntjacAddCategorySheet(
    onCreateCategory: (name: String, iconKey: String, colorInt: Int) -> Unit
) {
    showMuntjacSheet { dismiss ->
        var name by remember { mutableStateOf("") }
        var chosenColor by remember { mutableIntStateOf(CategoryIconCatalog.selectableColors.first()) }
        var chosenIcon by remember { mutableStateOf(CategoryIconCatalog.selectableIcons.first()) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        MuntjacSheetFrame(
            title = "新增自訂分類",
            subtitle = "挑選專屬莫蘭迪色彩與圖示",
            headerAction = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(chosenColor).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(chosenIcon.resId),
                        contentDescription = null,
                        tint = Color(chosenColor),
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            bottomBar = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MuntjacSecondaryCta(text = "取消", onClick = dismiss, modifier = Modifier.weight(0.9f))
                    MuntjacPrimaryCta(
                        text = "建立分類",
                        onClick = {
                            val trimmed = name.trim()
                            if (trimmed.isEmpty()) {
                                errorMsg = "請輸入分類名稱"
                            } else {
                                dismiss()
                                onCreateCategory(trimmed, chosenIcon.key, chosenColor)
                            }
                        },
                        modifier = Modifier.weight(1.4f)
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMsg = null
                },
                label = { Text("分類名稱（例：寵物、健身、手搖）") },
                singleLine = true,
                shape = MuntjacShapes.Control,
                colors = muntjacTextFieldColors(),
                isError = errorMsg != null,
                supportingText = errorMsg?.let { msg -> { Text(msg, color = MuntjacTheme.colors.expense) } },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            Text(
                text = "選擇顏色",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MuntjacTheme.colors.secondaryTextAccessible
            )
            Spacer(Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CategoryIconCatalog.selectableColors.forEach { colorInt ->
                    val selected = colorInt == chosenColor
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(colorInt))
                            .then(
                                if (selected) {
                                    Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { chosenColor = colorInt }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "選擇圖示",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MuntjacTheme.colors.secondaryTextAccessible
            )
            Spacer(Modifier.height(8.dp))

            val icons = CategoryIconCatalog.selectableIcons
            val rows = (icons.size + 3) / 4
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (c in 0 until 4) {
                        val idx = r * 4 + c
                        if (idx >= icons.size) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val opt = icons[idx]
                            val selected = opt.key == chosenIcon.key
                            val accent = Color(chosenColor)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(MuntjacShapes.Chip)
                                    .clickable { chosenIcon = opt },
                                shape = MuntjacShapes.Chip,
                                color = if (selected) accent.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.background,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        painter = painterResource(opt.resId),
                                        contentDescription = opt.label,
                                        tint = if (selected) accent else MuntjacTheme.colors.secondaryTextAccessible,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = opt.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) accent else MuntjacTheme.colors.secondaryTextAccessible,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 10. Taiwan Uniform Invoice Input Sheet (2-letter track + 8 digits or 8 digits)
// ============================================================================

fun Fragment.showMuntjacInvoiceInputSheet(
    currentInvoice: String?,
    onSaveInvoice: (String?) -> Unit
) {
    showMuntjacSheet { dismiss ->
        var rawText by remember(currentInvoice) { mutableStateOf(currentInvoice.orEmpty()) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        MuntjacSheetFrame(
            title = "記錄統一發票號碼",
            subtitle = "支援「兩碼英文＋八碼數字（如 AB-12345678）」或純 8 碼數字，對獎小幫手將自動比對",
            headerAction = if (!currentInvoice.isNullOrBlank()) {
                {
                    TextButton(
                        onClick = {
                            dismiss()
                            onSaveInvoice(null)
                        }
                    ) {
                        Text(
                            text = "清除發票",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MuntjacTheme.colors.expense
                        )
                    }
                }
            } else null,
            bottomBar = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MuntjacSecondaryCta(text = "取消", onClick = dismiss, modifier = Modifier.weight(0.9f))
                    MuntjacPrimaryCta(
                        text = "儲存發票號碼",
                        onClick = {
                            val trimmed = rawText.trim()
                            if (trimmed.isEmpty()) {
                                dismiss()
                                onSaveInvoice(null)
                            } else {
                                val normalized = TaiwanInvoiceMatcher.normalize(trimmed)
                                if (normalized == null) {
                                    errorMsg = "格式不正確，請輸入如 AB-12345678 或 8 位數字"
                                } else {
                                    dismiss()
                                    onSaveInvoice(normalized)
                                }
                            }
                        },
                        modifier = Modifier.weight(1.4f)
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = rawText,
                onValueChange = {
                    rawText = it.uppercase(java.util.Locale.US).take(11)
                    errorMsg = null
                },
                label = { Text("發票號碼（例：AB-12345678 或 12345678）") },
                singleLine = true,
                shape = MuntjacShapes.Control,
                colors = muntjacTextFieldColors(),
                isError = errorMsg != null,
                supportingText = errorMsg?.let { msg -> { Text(msg, color = MuntjacTheme.colors.expense) } },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 390, name = "Muntjac Budget Sheet Light")
@Composable
private fun MuntjacBudgetSheetLightPreview() {
    AccountingTheme(darkTheme = false) {
        MuntjacBudgetSheetContent(
            title = "設定每月支出預算",
            subtitle = "輸入每月上限金額，或點擊快速金額籌碼",
            currentBudgetCents = 1_500_000L,
            onDismiss = {},
            onSaveBudgetCents = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 390, name = "Muntjac Budget Sheet Dark")
@Composable
private fun MuntjacBudgetSheetDarkPreview() {
    AccountingTheme(darkTheme = true) {
        MuntjacBudgetSheetContent(
            title = "設定每月支出預算",
            subtitle = "輸入每月上限金額，或點擊快速金額籌碼",
            currentBudgetCents = 1_500_000L,
            onDismiss = {},
            onSaveBudgetCents = {}
        )
    }
}
