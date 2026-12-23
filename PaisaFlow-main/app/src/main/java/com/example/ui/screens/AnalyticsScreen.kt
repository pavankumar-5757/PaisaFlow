package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.SouthWest
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.AccountBrandBadge
import com.example.data.model.AccountType
import com.example.data.model.AnalyticsTimeframe
import com.example.data.model.CategoryConstants
import com.example.data.model.ComprehensiveAnalyticsReport
import com.example.data.model.Transaction
import com.example.data.model.TransactionType
import com.example.data.model.TransactionWithAccount
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.MonthlyTrendsBarChart
import com.example.ui.components.TimeframeBarChart
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.util.CurrencyUtils
import com.example.util.DateUtils
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    report: ComprehensiveAnalyticsReport?,
    selectedTimeframe: AnalyticsTimeframe,
    onSelectTimeframe: (AnalyticsTimeframe) -> Unit,
    selectedDayEpoch: Long,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onSelectDay: (Long) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onCurrentMonth: () -> Unit,
    selectedYear: Int,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit,
    onSelectYear: (Int) -> Unit,
    customStartEpoch: Long,
    customEndEpoch: Long,
    onSetCustomDateRange: (Long, Long) -> Unit,
    onTransactionClick: (Transaction) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isTimeframeDropdownExpanded by remember { mutableStateOf(false) }
    var isCustomPresetDropdownExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("analytics_screen"),
        contentPadding = PaddingValues(bottom = 100.dp, start = 16.dp, end = 16.dp, top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Screen Header
        item {
            Column {
                Text(
                    text = "Financial Analytics",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Daily, monthly, yearly & custom period expenditure statements",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Timeframe Filter Dropdown (Daily, Monthly, Yearly, Custom)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("analytics_timeframe_selector")
            ) {
                FilterDropdownBox(
                    label = "Analytics Timeframe / Period",
                    selectedValue = selectedTimeframe.label,
                    isActive = true,
                    isExpanded = isTimeframeDropdownExpanded,
                    onClick = { isTimeframeDropdownExpanded = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("analytics_timeframe_dropdown")
                )
                DropdownMenu(
                    expanded = isTimeframeDropdownExpanded,
                    onDismissRequest = { isTimeframeDropdownExpanded = false }
                ) {
                    AnalyticsTimeframe.values().forEach { timeframe ->
                        val isSelected = selectedTimeframe == timeframe
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = timeframe.label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = if (isSelected) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            onClick = {
                                onSelectTimeframe(timeframe)
                                isTimeframeDropdownExpanded = false
                            },
                            modifier = Modifier.testTag("timeframe_tab_${timeframe.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Period Navigator Bar according to selected timeframe
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    when (selectedTimeframe) {
                        AnalyticsTimeframe.DAILY -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onPreviousDay,
                                    modifier = Modifier.testTag("analytics_prev_day_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous Day")
                                }

                                Surface(
                                    onClick = {
                                        val cal = Calendar.getInstance().apply { timeInMillis = selectedDayEpoch }
                                        DatePickerDialog(
                                            context,
                                            { _, y, m, d ->
                                                val picked = Calendar.getInstance().apply {
                                                    set(y, m, d, 12, 0, 0)
                                                }
                                                onSelectDay(picked.timeInMillis)
                                            },
                                            cal.get(Calendar.YEAR),
                                            cal.get(Calendar.MONTH),
                                            cal.get(Calendar.DAY_OF_MONTH)
                                        ).show()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Event,
                                            contentDescription = "Pick Date",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = DateUtils.formatDateOnly(selectedDayEpoch),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = onNextDay,
                                    modifier = Modifier.testTag("analytics_next_day_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Day")
                                }
                            }
                        }

                        AnalyticsTimeframe.MONTHLY -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onPreviousMonth,
                                    modifier = Modifier.testTag("analytics_prev_month_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous Month")
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = report?.title ?: "This Month",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                IconButton(
                                    onClick = onNextMonth,
                                    modifier = Modifier.testTag("analytics_next_month_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Month")
                                }
                            }
                        }

                        AnalyticsTimeframe.YEARLY -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onPreviousYear,
                                    modifier = Modifier.testTag("analytics_prev_year_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous Year")
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Year $selectedYear",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                IconButton(
                                    onClick = onNextYear,
                                    modifier = Modifier.testTag("analytics_next_year_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Year")
                                }
                            }
                        }

                        AnalyticsTimeframe.CUSTOM -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Start Date Button
                                    Surface(
                                        onClick = {
                                            val cal = Calendar.getInstance().apply { timeInMillis = customStartEpoch }
                                            DatePickerDialog(
                                                context,
                                                { _, y, m, d ->
                                                    val picked = Calendar.getInstance().apply {
                                                        set(y, m, d, 0, 0, 0)
                                                    }
                                                    onSetCustomDateRange(picked.timeInMillis, customEndEpoch)
                                                },
                                                cal.get(Calendar.YEAR),
                                                cal.get(Calendar.MONTH),
                                                cal.get(Calendar.DAY_OF_MONTH)
                                            ).show()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "From Date",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = DateUtils.formatDateOnly(customStartEpoch),
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    // End Date Button
                                    Surface(
                                        onClick = {
                                            val cal = Calendar.getInstance().apply { timeInMillis = customEndEpoch }
                                            DatePickerDialog(
                                                context,
                                                { _, y, m, d ->
                                                    val picked = Calendar.getInstance().apply {
                                                        set(y, m, d, 23, 59, 59)
                                                    }
                                                    onSetCustomDateRange(customStartEpoch, picked.timeInMillis)
                                                },
                                                cal.get(Calendar.YEAR),
                                                cal.get(Calendar.MONTH),
                                                cal.get(Calendar.DAY_OF_MONTH)
                                            ).show()
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "To Date",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = DateUtils.formatDateOnly(customEndEpoch),
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                // Quick Range Preset Dropdown
                                val now = System.currentTimeMillis()
                                val dayMs = 24 * 3600 * 1000L
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    FilterDropdownBox(
                                        label = "Quick Date Preset",
                                        selectedValue = "${DateUtils.formatDateOnly(customStartEpoch)} – ${DateUtils.formatDateOnly(customEndEpoch)}",
                                        isActive = false,
                                        isExpanded = isCustomPresetDropdownExpanded,
                                        onClick = { isCustomPresetDropdownExpanded = true },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    DropdownMenu(
                                        expanded = isCustomPresetDropdownExpanded,
                                        onDismissRequest = { isCustomPresetDropdownExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Last 7 Days") },
                                            onClick = {
                                                onSetCustomDateRange(now - 7 * dayMs, now)
                                                isCustomPresetDropdownExpanded = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Last 30 Days") },
                                            onClick = {
                                                onSetCustomDateRange(now - 30 * dayMs, now)
                                                isCustomPresetDropdownExpanded = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Last 90 Days") },
                                            onClick = {
                                                onSetCustomDateRange(now - 90 * dayMs, now)
                                                isCustomPresetDropdownExpanded = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("This Month") },
                                            onClick = {
                                                val cal = Calendar.getInstance().apply {
                                                    set(Calendar.DAY_OF_MONTH, 1)
                                                    set(Calendar.HOUR_OF_DAY, 0)
                                                    set(Calendar.MINUTE, 0)
                                                    set(Calendar.SECOND, 0)
                                                }
                                                onSetCustomDateRange(cal.timeInMillis, now)
                                                isCustomPresetDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (report != null) {
            // Key Financial Metrics (2x2 Grid)
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Total Inflow Card
                        MetricSummaryCard(
                            title = "Total Inflow",
                            amount = CurrencyUtils.formatInr(report.totalIncome),
                            color = IncomeGreen,
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            modifier = Modifier.weight(1f)
                        )

                        // Total Outflow Card
                        MetricSummaryCard(
                            title = "Total Outflow",
                            amount = CurrencyUtils.formatInr(report.totalExpense),
                            color = ExpenseRed,
                            icon = Icons.AutoMirrored.Filled.TrendingDown,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Net Savings
                        MetricSummaryCard(
                            title = "Net Balance",
                            amount = CurrencyUtils.formatInr(report.netSavings),
                            color = if (report.netSavings >= 0) IncomeGreen else ExpenseRed,
                            icon = Icons.Default.Savings,
                            modifier = Modifier.weight(1f)
                        )

                        // Average Spending or Savings Rate
                        MetricSummaryCard(
                            title = if (report.averageExpensePerUnit > 0) "Avg (${report.averageExpenseUnitLabel})" else "Savings Rate",
                            amount = if (report.averageExpensePerUnit > 0)
                                CurrencyUtils.formatInr(report.averageExpensePerUnit, showDecimals = false)
                            else
                                "${String.format("%.1f", report.savingsRatePercentage)}%",
                            color = AccentBlue,
                            icon = Icons.Default.Insights,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Visual Activity Bar Chart for Current Timeframe
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Text(
                            text = when (selectedTimeframe) {
                                AnalyticsTimeframe.DAILY -> "HOURLY EXPENDITURE BREAKDOWN"
                                AnalyticsTimeframe.MONTHLY -> "DAILY EXPENDITURE TIMELINE"
                                AnalyticsTimeframe.YEARLY -> "MONTH-BY-MONTH ANNUAL BREAKDOWN"
                                AnalyticsTimeframe.CUSTOM -> "PERIOD EXPENDITURE TIMELINE"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        TimeframeBarChart(items = report.chartItems)
                    }
                }
            }

            // Multi-Month Trends (Available in Monthly view)
            if (selectedTimeframe == AnalyticsTimeframe.MONTHLY && report.monthlyReport != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        ) {
                            Text(
                                text = "6-MONTH INCOME & EXPENSE TREND",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            MonthlyTrendsBarChart(trends = report.monthlyReport.multiMonthTrends)
                        }
                    }
                }
            }

            // Category Spending Breakdown Donut Chart
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PieChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "CATEGORY BREAKDOWN",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        CategoryDonutChart(
                            categories = report.categoryBreakdown,
                            totalExpense = report.totalExpense
                        )
                    }
                }
            }

            // Highlights and Insights Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Text(
                            text = "PERIOD HIGHLIGHTS & INSIGHTS",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        HighlightRow(
                            label = "Total Transactions",
                            value = "${report.transactionCount} transactions"
                        )

                        if (report.averageExpensePerUnit > 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HighlightRow(
                                label = "Average Outflow (${report.averageExpenseUnitLabel})",
                                value = CurrencyUtils.formatInr(report.averageExpensePerUnit)
                            )
                        }

                        if (report.topSpendingCategory != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HighlightRow(
                                label = "Top Category",
                                value = "${report.topSpendingCategory.categoryName} (${CurrencyUtils.formatInr(report.topSpendingCategory.amount)})"
                            )
                        }

                        if (report.highestSingleExpense != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HighlightRow(
                                label = "Largest Expense",
                                value = "${CurrencyUtils.formatInr(report.highestSingleExpense.amount)} (${report.highestSingleExpense.category})"
                            )
                        }
                    }
                }
            }

            // Period Transaction Statement (No need to download statements!)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Period Statement (${report.transactionsInPeriod.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            if (report.transactionsInPeriod.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No transactions recorded for this selected timeframe.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(
                    items = report.transactionsInPeriod,
                    key = { item -> item.transaction.id }
                ) { txnWithAcc ->
                    AnalyticsTransactionItemCard(
                        txnWithAcc = txnWithAcc,
                        onClick = { onTransactionClick(txnWithAcc.transaction) }
                    )
                }
            }
        }
    }
}

@Composable
fun AnalyticsTransactionItemCard(
    txnWithAcc: TransactionWithAccount,
    onClick: () -> Unit
) {
    val txn = txnWithAcc.transaction
    val isExpense = txn.type == TransactionType.DEBIT
    val catInfo = CategoryConstants.getCategoryByName(txn.category)

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        brush = androidx.compose.ui.graphics.Brush.linearGradient(
                            colors = listOf(catInfo.color.copy(alpha = 0.82f), catInfo.color)
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.24f),
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp).size(9.dp)
                ) {}
                Icon(
                    imageVector = catInfo.icon,
                    contentDescription = catInfo.name,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AccountBrandBadge(
                        accountName = txnWithAcc.accountName,
                        accountType = AccountType.BANK,
                        colorHex = txnWithAcc.accountColorHex,
                        size = 18.dp,
                        showUserIndicator = false
                    )
                    Text(
                        text = txnWithAcc.accountName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = DateUtils.formatDateTime(txn.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (isExpense) "-" else "+"}${CurrencyUtils.formatInr(txn.amount)}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (isExpense) ExpenseRed else IncomeGreen
                    )
                )
                if (txn.paymentApp.isNotBlank()) {
                    Text(
                        text = txn.paymentApp,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun MetricSummaryCard(
    title: String,
    amount: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    minLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(color.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = amount,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                ),
                color = color,
                maxLines = 1,
                minLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HighlightRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            minLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            minLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
