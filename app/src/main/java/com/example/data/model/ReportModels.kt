package com.example.data.model

data class AccountWithBalance(
    val account: Account,
    val totalCredits: Double = 0.0,
    val totalDebits: Double = 0.0,
    val currentBalance: Double = 0.0,
    val transactionCount: Int = 0
)

data class TransactionWithAccount(
    val transaction: Transaction,
    val accountName: String,
    val accountColorHex: String
)

data class CategorySpending(
    val categoryName: String,
    val amount: Double,
    val percentage: Float,
    val count: Int,
    val type: TransactionType
)

data class MonthlyTrendItem(
    val yearMonthKey: String, // e.g. "2026-08"
    val label: String, // e.g. "Aug 26"
    val income: Double,
    val expense: Double,
    val net: Double
)

data class DailySpendingItem(
    val dayOfMonth: Int,
    val expense: Double,
    val income: Double
)

data class MonthlyAnalyticsReport(
    val year: Int,
    val month: Int, // 1 to 12
    val monthDisplayName: String,
    val totalIncome: Double,
    val totalExpense: Double,
    val netSavings: Double,
    val savingsRatePercentage: Float,
    val averageDailyExpense: Double,
    val topSpendingCategory: CategorySpending?,
    val highestSingleExpense: Transaction?,
    val categoryBreakdown: List<CategorySpending>,
    val dailySpendings: List<DailySpendingItem>,
    val multiMonthTrends: List<MonthlyTrendItem>
)

enum class AnalyticsTimeframe(val label: String) {
    DAILY("Daily"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    CUSTOM("Custom")
}

data class AnalyticsBarItem(
    val label: String,
    val subLabel: String = "",
    val expense: Double,
    val income: Double,
    val isHighlighted: Boolean = false
)

data class ComprehensiveAnalyticsReport(
    val timeframe: AnalyticsTimeframe,
    val title: String,
    val subtitle: String,
    val totalExpense: Double,
    val totalIncome: Double,
    val netSavings: Double,
    val savingsRatePercentage: Float,
    val transactionCount: Int,
    val averageExpensePerUnit: Double = 0.0,
    val averageExpenseUnitLabel: String = "",
    val topSpendingCategory: CategorySpending?,
    val highestSingleExpense: Transaction?,
    val categoryBreakdown: List<CategorySpending>,
    val chartItems: List<AnalyticsBarItem>,
    val transactionsInPeriod: List<TransactionWithAccount> = emptyList(),
    val monthlyReport: MonthlyAnalyticsReport? = null
)
