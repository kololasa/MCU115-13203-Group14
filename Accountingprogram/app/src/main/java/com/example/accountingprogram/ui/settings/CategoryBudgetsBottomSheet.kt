package com.example.accountingprogram.ui.settings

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import com.example.accountingprogram.data.CategoryEntity
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.components.MuntjacSheetFrame
import com.example.accountingprogram.ui.components.showMuntjacBudgetSheet
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.ui.theme.MuntjacShapes
import com.example.accountingprogram.ui.theme.MuntjacTheme
import com.example.accountingprogram.util.Formatters
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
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

                    MuntjacSheetFrame(
                        title = "分類預算管理",
                        subtitle = "點擊任一支出分類設定每月上限，超支將即時標紅提醒"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            categories.forEach { cat ->
                                val spent = spentByCategory[cat.id] ?: 0L
                                val budget = cat.monthlyBudgetCents
                                val ratio = if (budget > 0L) spent.toFloat() / budget.toFloat() else 0f
                                val over = budget > 0L && spent > budget
                                val accent = if (over) MuntjacTheme.colors.expense else Color(cat.colorInt)

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MuntjacShapes.Card)
                                        .clickable { showBudgetEditSheet(cat) },
                                    shape = MuntjacShapes.Card,
                                    color = MaterialTheme.colorScheme.background,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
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
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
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
                                                color = if (over) MuntjacTheme.colors.expense
                                                else MuntjacTheme.colors.secondaryTextAccessible,
                                                maxLines = 1
                                            )
                                        }
                                        if (budget > 0L) {
                                            Spacer(Modifier.height(7.dp))
                                            LinearProgressIndicator(
                                                progress = { ratio.coerceIn(0f, 1f) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(3.dp)),
                                                color = accent,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            val pct = (ratio * 100f).roundToInt()
                                            Text(
                                                text = if (over) "已超支 ${Formatters.formatCurrency(spent - budget)} ($pct%)"
                                                else "剩餘 ${Formatters.formatCurrency(budget - spent)} ($pct%)",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = accent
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
    }

    private fun showBudgetEditSheet(category: CategoryEntity) {
        val ctx = requireContext()
        showMuntjacBudgetSheet(
            title = "「${category.name}」分類預算",
            subtitle = "點擊下方快速金額或自訂每月上限",
            currentBudgetCents = category.monthlyBudgetCents
        ) { cents ->
            viewModel.updateCategoryBudget(category.id, cents)
            val msg = if (cents == 0L) "已取消「${category.name}」預算" else "已更新「${category.name}」預算"
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val TAG = "CategoryBudgetsBottomSheet"
        fun newInstance(): CategoryBudgetsBottomSheet = CategoryBudgetsBottomSheet()
    }
}
