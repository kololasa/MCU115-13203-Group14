package com.example.accountingprogram.ui.charts

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import com.example.accountingprogram.R
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.entry.AddEditTransactionBottomSheet
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.util.Formatters
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "$categoryName · ${Formatters.formatYearMonth(ym.year, ym.month)}",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "共 ${matchingTxs.size} 筆 · 合計 ${Formatters.formatCurrency(totalCents)}",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (txType == TransactionType.EXPENSE) {
                                    FilledTonalButton(
                                        onClick = { showCategoryBudgetDialog(categoryId, categoryName, categoryBudget) },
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
                            }

                            if (txType == TransactionType.EXPENSE && categoryBudget > 0L) {
                                Spacer(Modifier.height(12.dp))
                                val ratio = (totalCents.toFloat() / categoryBudget.toFloat())
                                val pct = (ratio * 100f).roundToInt()
                                val over = totalCents > categoryBudget
                                val barColor = if (over) Color(0xFFC85A48) else Color(accentColorInt)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "分類預算 ${Formatters.formatCurrency(categoryBudget)}",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = if (over) "已超支 ${Formatters.formatCurrency(totalCents - categoryBudget)} ($pct%)"
                                                else "剩餘 ${Formatters.formatCurrency(categoryBudget - totalCents)} ($pct%)",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = barColor
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        LinearProgressIndicator(
                                            progress = { ratio.coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp)),
                                            color = barColor,
                                            trackColor = MaterialTheme.colorScheme.outlineVariant
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            if (matchingTxs.isEmpty()) {
                                Text(
                                    text = "這個分類本月沒有紀錄",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 24.dp).align(Alignment.CenterHorizontally)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 360.dp)
                                ) {
                                    items(matchingTxs, key = { it.transaction.id }) { item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    dismiss()
                                                    AddEditTransactionBottomSheet.newEditInstance(item.transaction)
                                                        .show(parentFragmentManager, AddEditTransactionBottomSheet.TAG)
                                                }
                                                .padding(vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.transaction.note.ifBlank { item.category.name },
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${Formatters.formatDateShort(item.transaction.timestampMillis)} · ${item.account.name}",
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = Formatters.formatCurrency(item.transaction.amountCents),
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (txType == TransactionType.INCOME) Color(0xFF4F6D56) else Color(0xFFC85A48)
                                            )
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }

    private fun showCategoryBudgetDialog(categoryId: Long, categoryName: String, currentBudget: Long) {
        val ctx = requireContext()
        val inputLayout = TextInputLayout(ctx).apply {
            hint = "輸入每月上限（留空或 0 取消）"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val editText = TextInputEditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            if (currentBudget > 0L) {
                setText(Formatters.formatEditableAmount(currentBudget))
                selectAll()
            }
        }
        inputLayout.addView(editText)
        val container = FrameLayout(ctx).apply {
            val padH = (20 * resources.displayMetrics.density).toInt()
            val padT = (12 * resources.displayMetrics.density).toInt()
            setPadding(padH, padT, padH, 0)
            addView(inputLayout)
        }
        MaterialAlertDialogBuilder(ctx)
            .setTitle("「$categoryName」月預算")
            .setView(container)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val raw = editText.text?.toString()?.trim().orEmpty()
                if (raw.isEmpty()) {
                    viewModel.updateCategoryBudget(categoryId, 0L)
                    Toast.makeText(ctx, "已取消「$categoryName」分類預算", Toast.LENGTH_SHORT).show()
                } else {
                    val cents = Formatters.parseCurrencyToCents(raw)
                    if (cents == null || cents < 0L) {
                        Toast.makeText(ctx, R.string.invalid_amount_error, Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.updateCategoryBudget(categoryId, cents)
                        Toast.makeText(ctx, "已儲存「$categoryName」分類預算", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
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
