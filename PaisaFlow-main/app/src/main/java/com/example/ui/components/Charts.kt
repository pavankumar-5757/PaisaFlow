package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AnalyticsBarItem
import com.example.data.model.CategoryConstants
import com.example.data.model.CategorySpending
import com.example.data.model.DailySpendingItem
import com.example.data.model.MonthlyTrendItem
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.util.CurrencyUtils

/**
 * Donut Chart displaying spending percentage across categories
 */
@Composable
fun CategoryDonutChart(
    categories: List<CategorySpending>,
    totalExpense: Double,
    modifier: Modifier = Modifier
) {
    if (categories.isEmpty() || totalExpense <= 0) {
        EmptyChartState(
            message = "No expense data for this period to display category chart."
        )
        return
    }

    val animationProgress = remember { Animatable(0f) }
    LaunchedEffect(categories) {
        animationProgress.snapTo(0f)
        animationProgress.animateTo(1f, animationSpec = tween(280, easing = FastOutSlowInEasing))
    }

    val sliceColors = remember(categories) {
        categories.map { cat ->
            CategoryConstants.getCategoryByName(cat.categoryName).color
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(200.dp)
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(176.dp)) {
                val strokeWidth = 26.dp.toPx()
                val radius = (size.minDimension - strokeWidth) / 2
                val topLeft = Offset(
                    (size.width - radius * 2) / 2,
                    (size.height - radius * 2) / 2
                )
                val arcSize = Size(radius * 2, radius * 2)

                var startAngle = -90f
                val totalProgress = animationProgress.value

                categories.forEachIndexed { index, item ->
                    val sweepAngle = (item.percentage / 100f) * 360f * totalProgress
                    if (sweepAngle > 0) {
                        drawArc(
                            color = sliceColors.getOrElse(index) { Color.Gray },
                            startAngle = startAngle,
                            sweepAngle = sweepAngle - 2f, // slight gap
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        startAngle += sweepAngle
                    }
                }
            }

            // Center Text inside Donut
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Total Spent",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = CurrencyUtils.formatInr(totalExpense, showDecimals = false),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Breakdown List with progress bars
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            categories.take(6).forEachIndexed { index, item ->
                val color = sliceColors.getOrElse(index) { Color.Gray }
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(color, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.categoryName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "(${String.format("%.1f", item.percentage)}%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = CurrencyUtils.formatInr(item.amount),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    LinearProgressIndicator(
                        progress = { (item.percentage / 100f) * animationProgress.value },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = color,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        drawStopIndicator = {}
                    )
                }
            }
        }
    }
}

/**
 * 6-Month Income vs Expense Bar Chart
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthlyTrendsBarChart(
    trends: List<MonthlyTrendItem>,
    modifier: Modifier = Modifier
) {
    if (trends.isEmpty() || trends.all { it.income == 0.0 && it.expense == 0.0 }) {
        EmptyChartState(message = "No monthly trend data available yet.")
        return
    }

    val maxAmount = remember(trends) {
        (trends.maxOfOrNull { maxOf(it.income, it.expense) } ?: 1000.0).coerceAtLeast(100.0)
    }

    val anim = remember { Animatable(0f) }
    LaunchedEffect(trends) {
        anim.snapTo(0f)
        anim.animateTo(1f, animationSpec = tween(280, easing = FastOutSlowInEasing))
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(10.dp).background(IncomeGreen, RoundedCornerShape(2.dp)))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Income (Inflow)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(20.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(10.dp).background(ExpenseRed, RoundedCornerShape(2.dp)))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Expense (Outflow)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Canvas Bar Chart
        val outlineColor = MaterialTheme.colorScheme.outlineVariant
        val textColor = MaterialTheme.colorScheme.onSurfaceVariant

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val chartWidth = size.width
                val chartHeight = size.height - 30.dp.toPx() // leave room for labels
                val baselineY = chartHeight

                // Draw baseline
                drawLine(
                    color = outlineColor,
                    start = Offset(0f, baselineY),
                    end = Offset(chartWidth, baselineY),
                    strokeWidth = 1.5.dp.toPx()
                )

                val groupCount = trends.size
                val groupWidth = chartWidth / groupCount
                val barWidth = (groupWidth * 0.32f).coerceAtMost(24.dp.toPx())

                trends.forEachIndexed { i, item ->
                    val groupCenterX = i * groupWidth + (groupWidth / 2)

                    // Income bar (left)
                    val incomeHeight = ((item.income / maxAmount) * chartHeight * anim.value).toFloat()
                    val incomeLeft = groupCenterX - barWidth - 2.dp.toPx()
                    val incomeTop = baselineY - incomeHeight

                    if (incomeHeight > 0) {
                        drawRoundRect(
                            color = IncomeGreen,
                            topLeft = Offset(incomeLeft, incomeTop),
                            size = Size(barWidth, incomeHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }

                    // Expense bar (right)
                    val expenseHeight = ((item.expense / maxAmount) * chartHeight * anim.value).toFloat()
                    val expenseLeft = groupCenterX + 2.dp.toPx()
                    val expenseTop = baselineY - expenseHeight

                    if (expenseHeight > 0) {
                        drawRoundRect(
                            color = ExpenseRed,
                            topLeft = Offset(expenseLeft, expenseTop),
                            size = Size(barWidth, expenseHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }

            // Month Labels Row below baseline
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .height(24.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                trends.forEach { trend ->
                    Text(
                        text = trend.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Daily Spending Bars in the active month
 */
@Composable
fun DailySpendingBarChart(
    dailyList: List<DailySpendingItem>,
    modifier: Modifier = Modifier
) {
    if (dailyList.isEmpty() || dailyList.all { it.expense == 0.0 }) {
        EmptyChartState(message = "No daily expenses recorded for this month.")
        return
    }

    val maxDaily = remember(dailyList) {
        (dailyList.maxOfOrNull { it.expense } ?: 100.0).coerceAtLeast(50.0)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Daily Outflow Activity (Day 1 - ${dailyList.size})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(90.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            dailyList.forEach { daily ->
                val fraction = if (maxDaily > 0) (daily.expense / maxDaily).toFloat().coerceIn(0f, 1f) else 0f
                val hasExpense = daily.expense > 0

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height((70 * fraction).dp.coerceAtLeast(if (hasExpense) 4.dp else 1.dp))
                            .background(
                                color = if (hasExpense) ExpenseRed.copy(alpha = 0.85f) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun TimeframeBarChart(
    items: List<AnalyticsBarItem>,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty() || items.all { it.expense == 0.0 && it.income == 0.0 }) {
        EmptyChartState(message = "No expenditure or income recorded for this timeframe.")
        return
    }

    val maxAmount = remember(items) {
        (items.maxOfOrNull { maxOf(it.income, it.expense) } ?: 100.0).coerceAtLeast(50.0)
    }

    val anim = remember { Animatable(0f) }
    LaunchedEffect(items) {
        anim.snapTo(0f)
        anim.animateTo(1f, animationSpec = tween(280, easing = FastOutSlowInEasing))
    }

    val outlineColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        // Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(IncomeGreen, RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Inflow",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(20.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(ExpenseRed, RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Outflow",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val chartWidth = size.width
                val chartHeight = size.height - 30.dp.toPx()
                val baselineY = chartHeight

                drawLine(
                    color = outlineColor,
                    start = Offset(0f, baselineY),
                    end = Offset(chartWidth, baselineY),
                    strokeWidth = 1.5.dp.toPx()
                )

                val count = items.size
                val groupWidth = chartWidth / count
                val barWidth = (groupWidth * 0.32f).coerceIn(4.dp.toPx(), 22.dp.toPx())

                items.forEachIndexed { i, item ->
                    val groupCenterX = i * groupWidth + (groupWidth / 2)

                    // Income bar
                    val incomeHeight = ((item.income / maxAmount) * chartHeight * anim.value).toFloat()
                    val incomeLeft = groupCenterX - barWidth - 1.5.dp.toPx()
                    val incomeTop = baselineY - incomeHeight

                    if (incomeHeight > 0) {
                        drawRoundRect(
                            color = IncomeGreen,
                            topLeft = Offset(incomeLeft, incomeTop),
                            size = Size(barWidth, incomeHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }

                    // Expense bar
                    val expenseHeight = ((item.expense / maxAmount) * chartHeight * anim.value).toFloat()
                    val expenseLeft = groupCenterX + 1.5.dp.toPx()
                    val expenseTop = baselineY - expenseHeight

                    if (expenseHeight > 0) {
                        drawRoundRect(
                            color = ExpenseRed,
                            topLeft = Offset(expenseLeft, expenseTop),
                            size = Size(barWidth, expenseHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }
            }

            // Labels row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .height(24.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                items.forEach { item ->
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (items.size > 8) 9.sp else 10.sp,
                            fontWeight = if (item.isHighlighted) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (item.isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyChartState(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
