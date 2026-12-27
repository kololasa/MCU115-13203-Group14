package com.example.accountingprogram.ui.recurring

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.data.CategoryEntity
import com.example.accountingprogram.data.RecurringFrequency
import com.example.accountingprogram.data.RecurringRuleWithDetails
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.components.MuntjacPrimaryCta
import com.example.accountingprogram.ui.components.MuntjacSheetFrame
import com.example.accountingprogram.ui.components.showMuntjacConfirmSheet
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.ui.theme.MuntjacShapes
import com.example.accountingprogram.ui.theme.MuntjacTheme
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.RecurringScheduleMath
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class RecurringTransactionsBottomSheet : BottomSheetDialogFragment() {

    private lateinit var viewModel: AccountingViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        viewModel = ViewModelProvider(requireActivity())[AccountingViewModel::class.java]
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AccountingTheme {
                    val rules by viewModel.recurringRules.collectAsState()
                    val accounts by viewModel.accounts.collectAsState()
                    val expenseCats by viewModel.expenseCategories.collectAsState()
                    val incomeCats by viewModel.incomeCategories.collectAsState()
                    var showAddForm by remember { mutableStateOf(false) }

                    MuntjacSheetFrame(
                        title = "固定收支與訂閱管理",
                        subtitle = "房租、訂閱、薪資到期自動入帳",
                        headerAction = {
                            FilledTonalButton(
                                onClick = { showAddForm = !showAddForm },
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            ) {
                                Text(
                                    text = if (showAddForm) "返回清單" else "+ 新增",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    ) {
                        if (showAddForm) {
                            AddRecurringRuleForm(
                                accounts = accounts,
                                expenseCategories = expenseCats,
                                incomeCategories = incomeCats,
                                onSave = { title, type, amountCents, accountId, categoryId, freq, day ->
                                    viewModel.saveRecurringRule(
                                        title = title,
                                        type = type,
                                        amountCents = amountCents,
                                        accountId = accountId,
                                        categoryId = categoryId,
                                        frequency = freq,
                                        dayOfPeriod = day
                                    ) {
                                        if (isAdded) {
                                            Toast.makeText(
                                                requireContext(),
                                                "已新增固定項目「$title」",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                    showAddForm = false
                                }
                            )
                        } else {
                            RecurringRulesList(
                                rules = rules,
                                onToggleActive = { id, active -> viewModel.setRecurringRuleActive(id, active) },
                                onRunNow = { item ->
                                    viewModel.executeRecurringRuleNow(item.rule.id) { ok ->
                                        if (isAdded && ok) {
                                            Toast.makeText(
                                                requireContext(),
                                                "已立即入帳「${item.rule.title}」",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                },
                                onDelete = { item ->
                                    showMuntjacConfirmSheet(
                                        title = "刪除固定收支？",
                                        message = "確定要移除「${item.rule.title}」的自動入帳規則嗎？（不會影響過去已入帳的紀錄）",
                                        confirmText = "確定刪除",
                                        isDestructive = true
                                    ) {
                                        viewModel.deleteRecurringRule(item.rule.id)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val TAG = "RecurringTransactionsBottomSheet"
        fun newInstance(): RecurringTransactionsBottomSheet = RecurringTransactionsBottomSheet()
    }
}

@Composable
private fun RecurringRulesList(
    rules: List<RecurringRuleWithDetails>,
    onToggleActive: (Long, Boolean) -> Unit,
    onRunNow: (RecurringRuleWithDetails) -> Unit,
    onDelete: (RecurringRuleWithDetails) -> Unit
) {
    val activeRules = rules.filter { it.rule.isActive }
    val monthlyExpenseEstimate = activeRules
        .filter { it.rule.type == TransactionType.EXPENSE }
        .sumOf {
            when (it.rule.frequency) {
                RecurringFrequency.DAILY -> it.rule.amountCents * 30L
                RecurringFrequency.WEEKLY -> it.rule.amountCents * 4L
                RecurringFrequency.MONTHLY -> it.rule.amountCents
            }
        }
    val monthlyIncomeEstimate = activeRules
        .filter { it.rule.type == TransactionType.INCOME }
        .sumOf {
            when (it.rule.frequency) {
                RecurringFrequency.DAILY -> it.rule.amountCents * 30L
                RecurringFrequency.WEEKLY -> it.rule.amountCents * 4L
                RecurringFrequency.MONTHLY -> it.rule.amountCents
            }
        }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MuntjacShapes.Control,
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("預估月固定支出", fontSize = 11.sp, color = MuntjacTheme.colors.secondaryTextAccessible)
                Text(
                    Formatters.formatCurrency(monthlyExpenseEstimate),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MuntjacTheme.colors.expense
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("預估月固定收入", fontSize = 11.sp, color = MuntjacTheme.colors.secondaryTextAccessible)
                Text(
                    Formatters.formatCurrency(monthlyIncomeEstimate),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MuntjacTheme.colors.income
                )
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    if (rules.isEmpty()) {
        Text(
            text = "尚未建立任何固定收支或訂閱。\n點擊右上角「+ 新增」設定房租、Netflix、月薪等自動入帳項目！",
            fontSize = 13.sp,
            lineHeight = 20.sp,
            color = MuntjacTheme.colors.secondaryTextAccessible,
            modifier = Modifier.padding(vertical = 24.dp)
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rules.forEach { item ->
                val rule = item.rule
                Surface(
                    shape = MuntjacShapes.Card,
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = rule.title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${RecurringScheduleMath.describeSchedule(rule.frequency, rule.dayOfPeriod)} · ${item.category.name} · ${item.account.name}",
                                    fontSize = 12.sp,
                                    color = MuntjacTheme.colors.secondaryTextAccessible,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "下次入帳：${Formatters.formatDateFull(rule.nextDueMillis)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = Formatters.formatCurrency(rule.amountCents),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (rule.type == TransactionType.INCOME) MuntjacTheme.colors.income
                                    else MuntjacTheme.colors.expense
                                )
                                Switch(
                                    checked = rule.isActive,
                                    onCheckedChange = { onToggleActive(rule.id, it) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { onRunNow(item) }) {
                                Text("立即入帳一筆", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(onClick = { onDelete(item) }) {
                                Text("刪除", fontSize = 12.sp, color = MuntjacTheme.colors.expense)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddRecurringRuleForm(
    accounts: List<AccountEntity>,
    expenseCategories: List<CategoryEntity>,
    incomeCategories: List<CategoryEntity>,
    onSave: (
        title: String,
        type: TransactionType,
        amountCents: Long,
        accountId: Long,
        categoryId: Long,
        frequency: RecurringFrequency,
        dayOfPeriod: Int
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var selectedFreq by remember { mutableStateOf(RecurringFrequency.MONTHLY) }
    var dayText by remember { mutableStateOf("1") }
    var selectedAccountId by remember(accounts) { mutableLongStateOf(accounts.firstOrNull()?.id ?: 1L) }
    val cats = if (selectedType == TransactionType.INCOME) incomeCategories else expenseCategories
    var selectedCategoryId by remember(selectedType, cats) { mutableLongStateOf(cats.firstOrNull()?.id ?: 1L) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MuntjacTheme.colors.secondaryTextAccessible,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectableChip(
                label = "固定支出",
                selected = selectedType == TransactionType.EXPENSE,
                onClick = { selectedType = TransactionType.EXPENSE },
                modifier = Modifier.weight(1f)
            )
            SelectableChip(
                label = "固定收入",
                selected = selectedType == TransactionType.INCOME,
                onClick = { selectedType = TransactionType.INCOME },
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it; errorMsg = null },
            label = { Text("項目名稱（例：房租、Netflix、月薪）") },
            singleLine = true,
            shape = MuntjacShapes.Control,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it; errorMsg = null },
            label = { Text("金額（NT$）") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            shape = MuntjacShapes.Control,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        Text("週期頻率", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MuntjacTheme.colors.secondaryTextAccessible)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RecurringFrequency.entries.forEach { freq ->
                SelectableChip(
                    label = freq.displayName,
                    selected = selectedFreq == freq,
                    onClick = { selectedFreq = freq },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (selectedFreq != RecurringFrequency.DAILY) {
            OutlinedTextField(
                value = dayText,
                onValueChange = { dayText = it.filter { ch -> ch.isDigit() } },
                label = {
                    Text(
                        if (selectedFreq == RecurringFrequency.MONTHLY) "每月幾號入帳（1–28）"
                        else "每週星期幾（1=日, 2=一 ... 7=六）"
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = MuntjacShapes.Control,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Text("扣款 / 入帳帳戶", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MuntjacTheme.colors.secondaryTextAccessible)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            accounts.forEach { acc ->
                SelectableChip(
                    label = acc.name,
                    selected = acc.id == selectedAccountId,
                    onClick = { selectedAccountId = acc.id }
                )
            }
        }

        Text("分類", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MuntjacTheme.colors.secondaryTextAccessible)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            cats.take(10).forEach { cat ->
                SelectableChip(
                    label = cat.name,
                    selected = cat.id == selectedCategoryId,
                    onClick = { selectedCategoryId = cat.id }
                )
            }
        }

        if (errorMsg != null) {
            Text(text = errorMsg!!, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MuntjacTheme.colors.expense)
        }

        Spacer(Modifier.height(4.dp))
        MuntjacPrimaryCta(
            text = "儲存固定收支",
            onClick = {
                val cleanTitle = title.trim()
                val cents = Formatters.parseCurrencyToCents(amountText)
                val day = dayText.toIntOrNull() ?: 1
                when {
                    cleanTitle.isEmpty() -> errorMsg = "請輸入項目名稱"
                    cents == null || cents <= 0L -> errorMsg = "請輸入大於 0 的金額"
                    else -> {
                        val clampedDay = when (selectedFreq) {
                            RecurringFrequency.MONTHLY -> day.coerceIn(1, 28)
                            RecurringFrequency.WEEKLY -> day.coerceIn(1, 7)
                            RecurringFrequency.DAILY -> 1
                        }
                        onSave(cleanTitle, selectedType, cents, selectedAccountId, selectedCategoryId, selectedFreq, clampedDay)
                    }
                }
            }
        )
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(MuntjacShapes.Chip)
            .clickable(onClick = onClick),
        shape = MuntjacShapes.Chip,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
