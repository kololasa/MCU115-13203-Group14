package com.example.accountingprogram.ui.charts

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.ui.theme.MuntjacShapes
import com.example.accountingprogram.ui.theme.MuntjacTheme
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.MonthlyTrendPoint
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun MonthlyTrendSection(
    points: List<MonthlyTrendPoint>,
    selectedYear: Int,
    selectedMonth: Int,
    onSelectMonth: (year: Int, month: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val incomeColor = MuntjacTheme.colors.income
    val expenseColor = MuntjacTheme.colors.expense
    val maxVal = points.maxOfOrNull { max(it.incomeCents, it.expenseCents) }?.coerceAtLeast(1L) ?: 1L
    val current = points.lastOrNull()
    val previous = if (points.size >= 2) points[points.size - 2] else null
    val avgExpense = if (points.isNotEmpty()) {
        val rawAvg = points.sumOf { it.expenseCents } / points.size
        ((rawAvg + 50L) / 100L) * 100L
    } else 0L
    val momText = if (current != null && previous != null && previous.expenseCents > 0L) {
        val diffPct = (((current.expenseCents - previous.expenseCents).toDouble() / previous.expenseCents.toDouble()) * 100.0).roundToInt()
        if (diffPct >= 0) "+$diffPct%" else "$diffPct%"
    } else {
        "--"
    }
    val savingsRateText = if (current != null && current.incomeCents > 0L) {
        "${(current.savingsRate * 100f).roundToInt()}%"
    } else {
        "--"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MuntjacShapes.HeroCard,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "近 6 個月收支趨勢",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LegendDot(color = incomeColor, label = "收入")
                        LegendDot(color = expenseColor, label = "支出")
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    points.forEach { pt ->
                        val isSelected = pt.year == selectedYear && pt.month == selectedMonth
                        val incomeFraction = (pt.incomeCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                        val expenseFraction = (pt.expenseCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(MuntjacShapes.Chip)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    else Color.Transparent
                                )
                                .clickable { onSelectMonth(pt.year, pt.month) }
                                .padding(vertical = 6.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Row(
                                modifier = Modifier.height(114.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(10.dp)
                                        .height((incomeFraction * 108f).dp.coerceAtLeast(if (pt.incomeCents > 0L) 4.dp else 2.dp))
                                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                        .background(
                                            if (pt.incomeCents > 0L) incomeColor
                                            else MaterialTheme.colorScheme.outlineVariant
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .width(10.dp)
                                        .height((expenseFraction * 108f).dp.coerceAtLeast(if (pt.expenseCents > 0L) 4.dp else 2.dp))
                                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                        .background(
                                            if (pt.expenseCents > 0L) expenseColor
                                            else MaterialTheme.colorScheme.outlineVariant
                                        )
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = pt.shortLabel,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MuntjacTheme.colors.secondaryTextAccessible,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TrendKpiCard(
                label = "本月儲蓄率",
                value = savingsRateText,
                valueColor = incomeColor,
                modifier = Modifier.weight(1f)
            )
            TrendKpiCard(
                label = "6 月均支出",
                value = Formatters.formatCurrency(avgExpense),
                valueColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            TrendKpiCard(
                label = "支出月變動",
                value = momText,
                valueColor = if (momText.startsWith("+")) expenseColor else incomeColor,
                modifier = Modifier.weight(1f)
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MuntjacShapes.Card,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text("月份", fontSize = 11.sp, color = MuntjacTheme.colors.secondaryTextAccessible, modifier = Modifier.weight(0.9f))
                    Text("收入", fontSize = 11.sp, color = MuntjacTheme.colors.secondaryTextAccessible, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    Text("支出", fontSize = 11.sp, color = MuntjacTheme.colors.secondaryTextAccessible, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    Text("結餘", fontSize = 11.sp, color = MuntjacTheme.colors.secondaryTextAccessible, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                }
                Spacer(Modifier.height(6.dp))
                points.reversed().forEachIndexed { idx, pt ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMonth(pt.year, pt.month) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${pt.year}/${pt.month}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.weight(0.9f)
                        )
                        Text(
                            text = Formatters.formatCurrency(pt.incomeCents),
                            fontSize = 12.sp,
                            color = incomeColor,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = Formatters.formatCurrency(pt.expenseCents),
                            fontSize = 12.sp,
                            color = expenseColor,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (pt.netCents < 0L) "-${Formatters.formatCurrency(abs(pt.netCents))}"
                            else Formatters.formatCurrency(pt.netCents, showPlusSign = pt.netCents > 0L),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (pt.netCents < 0L) expenseColor else incomeColor,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text = label, fontSize = 11.sp, color = MuntjacTheme.colors.secondaryTextAccessible)
    }
}

@Composable
private fun TrendKpiCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MuntjacShapes.Control,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = MuntjacTheme.colors.secondaryTextAccessible,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 390, name = "Monthly Trend Light")
@Composable
private fun MonthlyTrendLightPreview() {
    AccountingTheme(darkTheme = false) {
        MonthlyTrendSection(
            points = listOf(
                MonthlyTrendPoint(2026, 7, 4_500_000L, 2_200_000L),
                MonthlyTrendPoint(2026, 8, 4_600_000L, 2_800_000L),
                MonthlyTrendPoint(2026, 9, 4_500_000L, 2_100_000L),
                MonthlyTrendPoint(2026, 10, 4_800_000L, 2_600_000L),
                MonthlyTrendPoint(2026, 11, 4_700_000L, 2_400_000L),
                MonthlyTrendPoint(2026, 12, 5_000_000L, 1_900_000L)
            ),
            selectedYear = 2026,
            selectedMonth = 12,
            onSelectMonth = { _, _ -> }
        )
    }
}
