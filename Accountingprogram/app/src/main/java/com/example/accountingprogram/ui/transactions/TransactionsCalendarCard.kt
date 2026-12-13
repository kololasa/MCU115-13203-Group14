package com.example.accountingprogram.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.accountingprogram.util.DayCalendarSummary
import java.util.Calendar
import java.util.Locale

private val ExpenseAccent = Color(0xFFC85A48)
private val IncomeAccent = Color(0xFF4F6D56)

@Composable
fun TransactionsCalendarCard(
    year: Int,
    month: Int,
    dailySummaries: Map<Int, DayCalendarSummary>,
    selectedDay: Int?,
    streakDays: Int,
    noSpendDays: Int,
    onSelectDay: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val calendarMeta = remember(year, month) {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sun .. 6 = Sat
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val today = Calendar.getInstance()
        val todayDay = if (today.get(Calendar.YEAR) == year && today.get(Calendar.MONTH) + 1 == month) {
            today.get(Calendar.DAY_OF_MONTH)
        } else {
            -1
        }
        Triple(firstDayOfWeek, daysInMonth, todayDay)
    }
    val (leadingBlanks, daysInMonth, todayDay) = calendarMeta
    val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7
    val weeks = totalCells / 7

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // Gamified Streak + No-Spend Header + Clear Day Chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniStatChip(
                        text = "連續記帳 ${streakDays} 天",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    MiniStatChip(
                        text = "無消費日 ${noSpendDays} 天",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selectedDay != null) {
                    Text(
                        text = "顯示全月",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectDay(null) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Day-of-week header
            val weekLabels = listOf("日", "一", "二", "三", "四", "五", "六")
            Row(modifier = Modifier.fillMaxWidth()) {
                weekLabels.forEachIndexed { idx, label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (idx == 0 || idx == 6) ExpenseAccent.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // Calendar Grid
            for (week in 0 until weeks) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = week * 7 + col
                        val day = cellIndex - leadingBlanks + 1
                        if (day !in 1..daysInMonth) {
                            Spacer(modifier = Modifier.weight(1f).height(46.dp))
                        } else {
                            val summary = dailySummaries[day]
                            val isSelected = selectedDay == day
                            val isToday = day == todayDay
                            CalendarDayCell(
                                day = day,
                                summary = summary,
                                isSelected = isSelected,
                                isToday = isToday,
                                onClick = { onSelectDay(if (isSelected) null else day) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatChip(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun CalendarDayCell(
    day: Int,
    summary: DayCalendarSummary?,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        summary != null && summary.transactionCount > 0 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        else -> Color.Transparent
    }
    val dayTextColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isToday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = modifier
            .padding(1.5.dp)
            .height(46.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .then(
                if (isToday && !isSelected) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp, horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Text(
            text = day.toString(),
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
            color = dayTextColor
        )
        if (summary != null) {
            if (summary.expenseCents > 0L) {
                Text(
                    text = "-${formatCompactCents(summary.expenseCents)}",
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else ExpenseAccent
                )
            }
            if (summary.incomeCents > 0L) {
                Text(
                    text = "+${formatCompactCents(summary.incomeCents)}",
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f) else IncomeAccent
                )
            }
            if (summary.expenseCents == 0L && summary.incomeCents == 0L && summary.transactionCount > 0) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

private fun formatCompactCents(cents: Long): String {
    val dollars = cents / 100.0
    return when {
        dollars >= 10_000 -> String.format(Locale.US, "%.1fw", dollars / 10_000.0)
        dollars >= 1_000 -> String.format(Locale.US, "%.1fk", dollars / 1_000.0)
        cents % 100L == 0L -> (cents / 100L).toString()
        else -> String.format(Locale.US, "%.0f", dollars)
    }
}
