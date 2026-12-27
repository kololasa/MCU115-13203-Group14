package com.example.accountingprogram.ui.charts

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.components.MuntjacSheetFrame
import com.example.accountingprogram.ui.components.showMuntjacBudgetSheet
import com.example.accountingprogram.ui.entry.AddEditTransactionBottomSheet
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.ui.theme.MuntjacShapes
import com.example.accountingprogram.ui.theme.MuntjacTheme
import com.example.accountingprogram.util.Formatters
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlin.math.roundToInt

class CategoryDrillDownBottomSheet : BottomSheetDialogFragment() {

    private lateinit var viewModel: AccountingViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        viewModel = ViewModelProvider(requireActivity())[AccountingViewModel::class.java]
        val categoryId = requireArguments().getLong(ARG_CATEGORY_ID)
        val categoryName = requireArguments().getString(ARG_CATEGORY_NAME).orEmpty()
        val txType = TransactionType.valueOf(requireArguments().getString(ARG_TX_TYPE) ?: TransactionType.EXPENSE.name)
        val accentColorInt = requireArguments().getInt(ARG_COLOR_INT)

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                AccountingTheme {
                    val monthlyTxs by viewModel.monthlyTransactions.collectAsState()
                    val expenseCats by viewModel.expenseCategories.collectAsState()
                    val ym by viewModel.selectedYearMonth.collectAsState()

                    val matchingTxs = monthlyTxs.filter {
                        it.transaction.type == txType && it.category.id == categoryId
                    }
                    val totalCents = matchingTxs.sumOf { it.transaction.amountCents }
                    val categoryBudget = expenseCats.firstOrNull { it.id == categoryId }?.monthlyBudgetCents ?: 0L

                    MuntjacSheetFrame(
                        title = "$categoryName · ${Formatters.formatYearMonth(ym.year, ym.month)}",
                        subtitle = "共 ${matchingTxs.size} 筆 · 合計 ${Formatters.formatCurrency(totalCents)}",
                        headerAction = if (txType == TransactionType.EXPENSE) {
                            {
                                FilledTonalButton(
                                    onClick = { showCategoryBudgetSheet(categoryId, categoryName, categoryBudget) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                ) {
                                    Text(
                                        text = if (categoryBudget > 0L) "調整預算" else "設預算",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else null
                    ) {
                        if (txType == TransactionType.EXPENSE && categoryBudget > 0L) {
                            val ratio = totalCents.toFloat() / categoryBudget.toFloat()
                            val pct = (ratio * 100f).roundToInt()
                            val over = totalCents > categoryBudget
                            val barColor = if (over) MuntjacTheme.colors.expense else Color(accentColorInt)
                            Surface(
                                shape = MuntjacShapes.Control,
                                color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "分類預算 ${Formatters.formatCurrency(categoryBudget)}",
                                            fontSize = 12.sp,
                                            color = MuntjacTheme.colors.secondaryTextAccessible
                                        )
                                        Text(
                                            text = if (over) "已超支 ${Formatters.formatCurrency(totalCents - categoryBudget)} ($pct%)"
                                            else "剩餘 ${Formatters.formatCurrency(categoryBudget - totalCents)} ($pct%)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = barColor
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { ratio.coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = barColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                        }

                        if (matchingTxs.isEmpty()) {
                            Text(
                                text = "這個分類本月沒有紀錄",
                                fontSize = 13.sp,
                                color = MuntjacTheme.colors.secondaryTextAccessible,
                                modifier = Modifier
                                    .padding(vertical = 24.dp)
                                    .align(Alignment.CenterHorizontally)
                            )
                        } else {
                            matchingTxs.forEachIndexed { idx, item ->
                                if (idx > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            dismiss()
                                            AddEditTransactionBottomSheet.newEditInstance(item.transaction)
                                                .show(parentFragmentManager, AddEditTransactionBottomSheet.TAG)
                                        }
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text(
                                            text = item.transaction.note.ifBlank { item.category.name },
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${Formatters.formatDateShort(item.transaction.timestampMillis)} · ${item.account.name}",
                                            fontSize = 12.sp,
                                            color = MuntjacTheme.colors.secondaryTextAccessible,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = Formatters.formatCurrency(item.transaction.amountCents),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (txType == TransactionType.INCOME) MuntjacTheme.colors.income
                                        else MuntjacTheme.colors.expense
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun showCategoryBudgetSheet(categoryId: Long, categoryName: String, currentBudget: Long) {
        val ctx = requireContext()
        showMuntjacBudgetSheet(
            title = "「$categoryName」分類月預算",
            subtitle = "超出此金額將在統計圖表與分類列表標紅提醒",
            currentBudgetCents = currentBudget
        ) { cents ->
            viewModel.updateCategoryBudget(categoryId, cents)
            val msg = if (cents == 0L) "已取消「$categoryName」分類預算" else "已儲存「$categoryName」分類預算"
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val TAG = "CategoryDrillDownBottomSheet"
        private const val ARG_CATEGORY_ID = "arg_category_id"
        private const val ARG_CATEGORY_NAME = "arg_category_name"
        private const val ARG_TX_TYPE = "arg_tx_type"
        private const val ARG_COLOR_INT = "arg_color_int"

        fun newInstance(
            categoryId: Long,
            categoryName: String,
            txType: TransactionType,
            colorInt: Int
        ): CategoryDrillDownBottomSheet = CategoryDrillDownBottomSheet().apply {
            arguments = Bundle().apply {
                putLong(ARG_CATEGORY_ID, categoryId)
                putString(ARG_CATEGORY_NAME, categoryName)
                putString(ARG_TX_TYPE, txType.name)
                putInt(ARG_COLOR_INT, colorInt)
            }
        }
    }
}
