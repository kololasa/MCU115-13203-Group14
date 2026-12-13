package com.example.accountingprogram.ui.settings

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
import com.example.accountingprogram.data.CategoryEntity
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.util.Formatters
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlin.math.roundToInt

class CategoryBudgetsBottomSheet : BottomSheetDialogFragment() {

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
                    val categories by viewModel.expenseCategories.collectAsState()
                    val monthlyTxs by viewModel.monthlyTransactions.collectAsState()
                    val spentByCategory = monthlyTxs
                        .filter { it.transaction.type == TransactionType.EXPENSE }
                        .groupBy { it.category.id }
                        .mapValues { (_, list) -> list.sumOf { it.transaction.amountCents } }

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
                            Text(
                                text = "分類預算管理",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "點擊任一支出分類設定每月上限，超支將即時標紅提醒",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(categories, key = { it.id }) { cat ->
                                    val spent = spentByCategory[cat.id] ?: 0L
                                    val budget = cat.monthlyBudgetCents
                                    val ratio = if (budget > 0L) spent.toFloat() / budget.toFloat() else 0f
                                    val over = budget > 0L && spent > budget
                                    val accent = if (over) Color(0xFFC85A48) else Color(cat.colorInt)

                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { showBudgetEditDialog(cat) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(cat.colorInt))
                                                    )
                                                    Text(
                                                        text = cat.name,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                Text(
                                                    text = if (budget > 0L) {
                                                        "${Formatters.formatCurrency(spent)} / ${Formatters.formatCurrency(budget)}"
                                                    } else {
                                                        "本月 ${Formatters.formatCurrency(spent)} · 未設上限"
                                                    },
                                                    fontSize = 12.sp,
                                                    fontWeight = if (over) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (over) Color(0xFFC85A48) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (budget > 0L) {
                                                Spacer(Modifier.height(6.dp))
                                                LinearProgressIndicator(
                                                    progress = { ratio.coerceIn(0f, 1f) },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(6.dp)
                                                        .clip(RoundedCornerShape(3.dp)),
                                                    color = accent,
                                                    trackColor = MaterialTheme.colorScheme.outlineVariant
                                                )
                                                Spacer(Modifier.height(3.dp))
                                                val pct = (ratio * 100f).roundToInt()
                                                Text(
                                                    text = if (over) "已超支 ${Formatters.formatCurrency(spent - budget)} ($pct%)"
                                                    else "剩餘 ${Formatters.formatCurrency(budget - spent)} ($pct%)",
                                                    fontSize = 11.sp,
                                                    color = accent
                                                )
                                            }
                                        }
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

    private fun showBudgetEditDialog(category: CategoryEntity) {
        val ctx = requireContext()
        val inputLayout = TextInputLayout(ctx).apply {
            hint = "輸入每月上限（留空或 0 取消）"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val editText = TextInputEditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            if (category.monthlyBudgetCents > 0L) {
                setText(Formatters.formatEditableAmount(category.monthlyBudgetCents))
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
            .setTitle("「${category.name}」分類預算")
            .setView(container)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val raw = editText.text?.toString()?.trim().orEmpty()
                if (raw.isEmpty()) {
                    viewModel.updateCategoryBudget(category.id, 0L)
                    Toast.makeText(ctx, "已取消「${category.name}」預算", Toast.LENGTH_SHORT).show()
                } else {
                    val cents = Formatters.parseCurrencyToCents(raw)
                    if (cents == null || cents < 0L) {
                        Toast.makeText(ctx, R.string.invalid_amount_error, Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.updateCategoryBudget(category.id, cents)
                        Toast.makeText(ctx, "已更新「${category.name}」預算", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    companion object {
        const val TAG = "CategoryBudgetsBottomSheet"
        fun newInstance(): CategoryBudgetsBottomSheet = CategoryBudgetsBottomSheet()
    }
}
