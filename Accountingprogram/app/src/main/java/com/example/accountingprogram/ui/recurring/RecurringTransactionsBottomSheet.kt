package com.example.accountingprogram.ui.recurring

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.data.CategoryEntity
import com.example.accountingprogram.data.RecurringFrequency
import com.example.accountingprogram.data.RecurringRuleWithDetails
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.RecurringScheduleMath
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

private val RecurringExpenseColor = Color(0xFFC85A48)
private val RecurringIncomeColor = Color(0xFF4F6D56)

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

                    Surface(
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .size(width = 40.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                            Spacer(Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "固定收支與訂閱管理",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "房租、訂閱、薪資到期自動入帳",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { showAddForm = !showAddForm },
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

                            Spacer(Modifier.height(12.dp))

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
                                    onDelete = { id -> viewModel.deleteRecurringRule(id) }
                                )
                            }
                            Spacer(Modifier.height(12.dp))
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
    onDelete: (Long) -> Unit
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
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("預估月固定支出", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    Formatters.formatCurrency(monthlyExpenseEstimate),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = RecurringExpenseColor
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("預估月固定收入", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    Formatters.formatCurrency(monthlyIncomeEstimate),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = RecurringIncomeColor
                )
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    if (rules.isEmpty()) {
        Text(
            text = "尚未建立任何固定收支或訂閱。\n點擊右上角「+ 新增」設定房租、Netflix、月薪等自動入帳項目！",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 28.dp)
        )
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(rules, key = { it.rule.id }) { item ->
                val rule = item.rule
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.title,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${RecurringScheduleMath.describeSchedule(rule.frequency, rule.dayOfPeriod)} · ${item.category.name} · ${item.account.name}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "下次入帳：${Formatters.formatDateFull(rule.nextDueMillis)}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = Formatters.formatCurrency(rule.amountCents),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (rule.type == TransactionType.INCOME) RecurringIncomeColor else RecurringExpenseColor
                                )
                                Switch(
                                    checked = rule.isActive,
                                    onCheckedChange = { onToggleActive(rule.id, it) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { onRunNow(item) }) {
                                Text("立即入帳一筆", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(onClick = { onDelete(rule.id) }) {
                                Text("刪除", fontSize = 12.sp, color = RecurringExpenseColor)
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
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it; errorMsg = null },
            label = { Text("金額") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("週期頻率", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
                modifier = Modifier.fillMaxWidth()
            )
        }

        Text("扣款 / 入帳帳戶", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            accounts.forEach { acc ->
                SelectableChip(
                    label = acc.name,
                    selected = acc.id == selectedAccountId,
                    onClick = { selectedAccountId = acc.id }
                )
            }
        }

        Text("分類", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
            Text(text = errorMsg!!, fontSize = 12.sp, color = RecurringExpenseColor)
        }

        Button(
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
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("儲存固定收支", fontWeight = FontWeight.Bold)
        }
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
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
