package com.example.accountingprogram.ui.invoice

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.data.AccountType
import com.example.accountingprogram.data.CategoryEntity
import com.example.accountingprogram.data.TransactionEntity
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.data.TransactionWithDetails
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.components.MuntjacPrimaryCta
import com.example.accountingprogram.ui.components.MuntjacSheetFrame
import com.example.accountingprogram.ui.entry.AddEditTransactionBottomSheet
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.ui.theme.MuntjacShapes
import com.example.accountingprogram.ui.theme.MuntjacTheme
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.InvoicePeriod
import com.example.accountingprogram.util.InvoicePrizeTier
import com.example.accountingprogram.util.InvoiceWinningNumbers
import com.example.accountingprogram.util.TaiwanInvoiceMatcher
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class InvoiceCheckerBottomSheet : BottomSheetDialogFragment() {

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
                    val allTxs by viewModel.allTransactions.collectAsState()
                    var period by remember { mutableStateOf(InvoicePeriod.fromTimestamp()) }
                    var winning by remember(period.key) {
                        mutableStateOf(viewModel.loadInvoiceWinningNumbers(period.key))
                    }

                    LaunchedEffect(period.key) {
                        winning = viewModel.loadInvoiceWinningNumbers(period.key)
                    }

                    InvoiceCheckerContent(
                        period = period,
                        allTransactions = allTxs,
                        initialWinning = winning,
                        onPreviousPeriod = { period = period.previous() },
                        onNextPeriod = { period = period.next() },
                        onSaveWinning = { updated ->
                            winning = updated
                            viewModel.saveInvoiceWinningNumbers(period.key, updated)
                            Toast.makeText(
                                requireContext(),
                                "已儲存 ${period.displayLabel} 開獎號碼並完成比對",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onClickTransaction = { tx ->
                            dismiss()
                            AddEditTransactionBottomSheet.newEditInstance(tx)
                                .show(parentFragmentManager, AddEditTransactionBottomSheet.TAG)
                        }
                    )
                }
            }
        }
    }

    companion object {
        const val TAG = "InvoiceCheckerBottomSheet"
        fun newInstance(): InvoiceCheckerBottomSheet = InvoiceCheckerBottomSheet()
    }
}

@Composable
fun InvoiceCheckerContent(
    period: InvoicePeriod,
    allTransactions: List<TransactionWithDetails>,
    initialWinning: InvoiceWinningNumbers,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onSaveWinning: (InvoiceWinningNumbers) -> Unit,
    onClickTransaction: (TransactionEntity) -> Unit
) {
    var showNumberEditor by remember(period.key) { mutableStateOf(!initialWinning.hasAnyValidNumber()) }
    var specialText by remember(period.key, initialWinning) { mutableStateOf(initialWinning.specialPrize) }
    var grandText by remember(period.key, initialWinning) { mutableStateOf(initialWinning.grandPrize) }
    var first1Text by remember(period.key, initialWinning) { mutableStateOf(initialWinning.firstPrizes.getOrElse(0) { "" }) }
    var first2Text by remember(period.key, initialWinning) { mutableStateOf(initialWinning.firstPrizes.getOrElse(1) { "" }) }
    var first3Text by remember(period.key, initialWinning) { mutableStateOf(initialWinning.firstPrizes.getOrElse(2) { "" }) }
    var extraSixText by remember(period.key, initialWinning) { mutableStateOf(initialWinning.extraSixPrizes.joinToString(", ")) }

    val periodInvoices = remember(allTransactions, period) {
        allTransactions.filter {
            !it.transaction.invoiceNumber.isNullOrBlank() &&
                period.containsTimestamp(it.transaction.timestampMillis)
        }
    }

    val checkedRows = remember(periodInvoices, initialWinning) {
        periodInvoices
            .map { item ->
                val tier = TaiwanInvoiceMatcher.matchInvoice(item.transaction.invoiceNumber, initialWinning)
                item to tier
            }
            .sortedByDescending { (_, tier) -> tier?.prizeNtd ?: -1 }
    }
    val winCount = checkedRows.count { it.second != null }
    val totalPrizeNtd = checkedRows.sumOf { it.second?.prizeNtd ?: 0 }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MuntjacTheme.colors.secondaryTextAccessible,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface
    )

    MuntjacSheetFrame(
        title = "統一發票對獎小幫手",
        subtitle = "依財政部雙月期別自動比對記帳內的發票號碼",
        headerAction = {
            FilledTonalButton(
                onClick = { showNumberEditor = !showNumberEditor },
                shape = CircleShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text(
                    text = if (showNumberEditor) "收合號碼" else "輸入獎號",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) {
        // Bi-monthly Period Switcher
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
                    onClick = onPreviousPeriod,
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("‹ 上一期", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = period.displayLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FilledTonalButton(
                    onClick = onNextPeriod,
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("下一期 ›", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // KPI Summary Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InvoiceKpiTile(
                label = "本期發票",
                value = "${periodInvoices.size} 張",
                highlight = false,
                modifier = Modifier.weight(1f)
            )
            InvoiceKpiTile(
                label = "中獎張數",
                value = "$winCount 張",
                highlight = winCount > 0,
                modifier = Modifier.weight(1f)
            )
            InvoiceKpiTile(
                label = "預估獎金",
                value = Formatters.formatCurrency(totalPrizeNtd * 100L),
                highlight = totalPrizeNtd > 0,
                modifier = Modifier.weight(1.2f)
            )
        }

        if (showNumberEditor) {
            Spacer(Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MuntjacShapes.Card,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "輸入 ${period.displayLabel} 開獎號碼（純數字）",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = specialText,
                            onValueChange = { specialText = it.filter(Char::isDigit).take(8) },
                            label = { Text("特別獎 1000萬") },
                            placeholder = { Text("8碼") },
                            singleLine = true,
                            shape = MuntjacShapes.Control,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = grandText,
                            onValueChange = { grandText = it.filter(Char::isDigit).take(8) },
                            label = { Text("特獎 200萬") },
                            placeholder = { Text("8碼") },
                            singleLine = true,
                            shape = MuntjacShapes.Control,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = first1Text,
                        onValueChange = { first1Text = it.filter(Char::isDigit).take(8) },
                        label = { Text("頭獎第 1 組（8碼，同時比對二～六獎）") },
                        singleLine = true,
                        shape = MuntjacShapes.Control,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = first2Text,
                            onValueChange = { first2Text = it.filter(Char::isDigit).take(8) },
                            label = { Text("頭獎第 2 組") },
                            placeholder = { Text("8碼") },
                            singleLine = true,
                            shape = MuntjacShapes.Control,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = first3Text,
                            onValueChange = { first3Text = it.filter(Char::isDigit).take(8) },
                            label = { Text("頭獎第 3 組") },
                            placeholder = { Text("8碼") },
                            singleLine = true,
                            shape = MuntjacShapes.Control,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = extraSixText,
                        onValueChange = { extraSixText = it },
                        label = { Text("增開六獎（選填，多組請用逗號分隔 3 碼）") },
                        placeholder = { Text("例：128, 905") },
                        singleLine = true,
                        shape = MuntjacShapes.Control,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(2.dp))
                    MuntjacPrimaryCta(
                        text = "儲存獎號並一鍵對獎",
                        onClick = {
                            val updated = InvoiceWinningNumbers(
                                specialPrize = specialText.trim(),
                                grandPrize = grandText.trim(),
                                firstPrizes = listOf(first1Text, first2Text, first3Text)
                                    .map { it.trim() }
                                    .filter { it.length == 8 },
                                extraSixPrizes = extraSixText
                                    .split(",", " ", "、")
                                    .map { it.filter(Char::isDigit) }
                                    .filter { it.length == 3 }
                            )
                            onSaveWinning(updated)
                            showNumberEditor = false
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (checkedRows.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MuntjacShapes.Card,
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = "${period.displayLabel} 尚未記錄任何發票號碼。\n在「記一筆」支出頁面點擊「發票」膠囊即可同步記錄！",
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = MuntjacTheme.colors.secondaryTextAccessible,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                checkedRows.forEach { (item, tier) ->
                    InvoiceResultCard(
                        item = item,
                        tier = tier,
                        hasWinningConfigured = initialWinning.hasAnyValidNumber(),
                        onClick = { onClickTransaction(item.transaction) }
                    )
                }
            }
        }
    }
}

@Composable
private fun InvoiceKpiTile(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MuntjacShapes.Control,
        color = if (highlight) MuntjacTheme.colors.incomeSoft else MaterialTheme.colorScheme.background,
        border = BorderStroke(
            1.dp,
            if (highlight) MuntjacTheme.colors.income.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = MuntjacTheme.colors.secondaryTextAccessible,
                maxLines = 1
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (highlight) MuntjacTheme.colors.income else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InvoiceResultCard(
    item: TransactionWithDetails,
    tier: InvoicePrizeTier?,
    hasWinningConfigured: Boolean,
    onClick: () -> Unit
) {
    val isWinner = tier != null
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MuntjacShapes.Card)
            .clickable(onClick = onClick),
        shape = MuntjacShapes.Card,
        color = if (isWinner) MuntjacTheme.colors.incomeSoft else MaterialTheme.colorScheme.background,
        border = BorderStroke(
            width = if (isWinner) 1.5.dp else 1.dp,
            color = if (isWinner) MuntjacTheme.colors.income else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = item.transaction.invoiceNumber.orEmpty(),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "${item.category.name}${if (item.transaction.note.isNotBlank()) " · ${item.transaction.note}" else ""} · ${Formatters.formatDateShort(item.transaction.timestampMillis)}",
                    fontSize = 12.sp,
                    color = MuntjacTheme.colors.secondaryTextAccessible,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (tier != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MuntjacTheme.colors.income)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "中${tier.label} $${tier.prizeNtd}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1
                    )
                }
            } else {
                Text(
                    text = if (hasWinningConfigured) "未中獎" else "待對獎",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MuntjacTheme.colors.secondaryTextAccessible
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, name = "Invoice Checker Light")
@Composable
private fun InvoiceCheckerLightPreview() {
    val cash = AccountEntity(2L, AccountType.CASH, "實體現金", 30_000L, AccountType.CASH.colorHex)
    val food = CategoryEntity(1L, "飲食", TransactionType.EXPENSE, "food", 0xFFD97264.toInt())
    val now = System.currentTimeMillis()
    val sampleTxs = listOf(
        TransactionWithDetails(
            TransactionEntity(1L, TransactionType.EXPENSE, 12_000L, 2L, 1L, "咖啡與可頌", now, invoiceNumber = "AB-11223344"),
            cash,
            food
        ),
        TransactionWithDetails(
            TransactionEntity(2L, TransactionType.EXPENSE, 8_500L, 2L, 1L, "午餐便當", now, invoiceNumber = "CD-99887766"),
            cash,
            food
        )
    )
    AccountingTheme(darkTheme = false) {
        InvoiceCheckerContent(
            period = InvoicePeriod.fromTimestamp(now),
            allTransactions = sampleTxs,
            initialWinning = InvoiceWinningNumbers(
                specialPrize = "00000000",
                firstPrizes = listOf("55663344")
            ),
            onPreviousPeriod = {},
            onNextPeriod = {},
            onSaveWinning = {},
            onClickTransaction = {}
        )
    }
}
