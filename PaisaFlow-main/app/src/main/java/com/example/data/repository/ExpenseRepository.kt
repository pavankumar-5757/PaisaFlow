package com.example.data.repository

import com.example.data.db.AccountDao
import com.example.data.db.TransactionDao
import com.example.data.model.Account
import com.example.data.model.AccountWithBalance
import com.example.data.model.AnalyticsBarItem
import com.example.data.model.AnalyticsTimeframe
import com.example.data.model.CategoryConstants
import com.example.data.model.CategorySpending
import com.example.data.model.ComprehensiveAnalyticsReport
import com.example.data.model.DailySpendingItem
import com.example.data.model.MonthlyAnalyticsReport
import com.example.data.model.MonthlyTrendItem
import com.example.data.model.Transaction
import com.example.data.model.TransactionType
import com.example.data.model.TransactionWithAccount
import com.example.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.Calendar

class ExpenseRepository(
    private val accountDao: AccountDao,
    private val transactionDao: TransactionDao
) {
    val allAccounts: Flow<List<Account>> = accountDao.getAllAccounts()
    val allTransactions: Flow<List<Transaction>> = transactionDao.getAllTransactions()

    /**
     * Flow of all accounts combined with their dynamic calculated balances from transactions
     */
    val accountsWithBalance: Flow<List<AccountWithBalance>> = combine(
        allAccounts,
        allTransactions
    ) { accounts, transactions ->
        accounts.map { account ->
            val accountTxns = transactions.filter { it.accountId == account.id }
            val credits = accountTxns.filter { it.type == TransactionType.CREDIT }.sumOf { it.amount }
            val debits = accountTxns.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount }
            val currentBal = account.initialBalance + credits - debits
            AccountWithBalance(
                account = account,
                totalCredits = credits,
                totalDebits = debits,
                currentBalance = currentBal,
                transactionCount = accountTxns.size
            )
        }
    }

    /**
     * Flow of total net balance across all accounts
     */
    val totalBalance: Flow<Double> = accountsWithBalance.combine(allAccounts) { accountsWithBal, _ ->
        accountsWithBal.sumOf { it.currentBalance }
    }

    /**
     * Flow of transactions enriched with account metadata (name & color)
     */
    val transactionsWithAccount: Flow<List<TransactionWithAccount>> = combine(
        allTransactions,
        allAccounts
    ) { transactions, accounts ->
        val accountMap = accounts.associateBy { it.id }
        transactions.map { txn ->
            val acc = accountMap[txn.accountId]
            TransactionWithAccount(
                transaction = txn,
                accountName = acc?.name ?: "Unknown Account",
                accountColorHex = acc?.colorHex ?: "#047857"
            )
        }
    }

    val pendingReasonTransactions: Flow<List<TransactionWithAccount>> =
        combine(transactionDao.getTransactionsNeedingReason(), allAccounts) { transactions, accounts ->
            val accountMap = accounts.associateBy { it.id }
            transactions.map { txn ->
                val acc = accountMap[txn.accountId]
                TransactionWithAccount(
                    transaction = txn,
                    accountName = acc?.name ?: "Unknown Account",
                    accountColorHex = acc?.colorHex ?: "#047857"
                )
            }
        }

    fun getTransactionsForAccount(accountId: Long): Flow<List<TransactionWithAccount>> = combine(
        transactionDao.getTransactionsByAccount(accountId),
        accountDao.getAccountById(accountId)
    ) { transactions, account ->
        val name = account?.name ?: "Account"
        val color = account?.colorHex ?: "#047857"
        transactions.map { txn ->
            TransactionWithAccount(
                transaction = txn,
                accountName = name,
                accountColorHex = color
            )
        }
    }

    /**
     * Generates a monthly analytical report and trend analysis
     */
    fun getMonthlyAnalytics(year: Int, month: Int): Flow<MonthlyAnalyticsReport> = combine(
        allTransactions,
        allAccounts
    ) { transactions, _ ->
        val startEpoch = DateUtils.getMonthStartEpoch(year, month)
        val endEpoch = DateUtils.getMonthEndEpoch(year, month)

        val monthTxns = transactions.filter { it.timestamp in startEpoch..endEpoch }
        val incomeTxns = monthTxns.filter { it.type == TransactionType.CREDIT }
        val expenseTxns = monthTxns.filter { it.type == TransactionType.DEBIT }

        val totalIncome = incomeTxns.sumOf { it.amount }
        val totalExpense = expenseTxns.sumOf { it.amount }
        val netSavings = totalIncome - totalExpense
        val savingsRate = if (totalIncome > 0) ((netSavings / totalIncome) * 100).toFloat().coerceIn(0f, 100f) else 0f

        val daysInMonth = DateUtils.getDaysInMonth(year, month)
        val avgDaily = if (daysInMonth > 0) totalExpense / daysInMonth else 0.0

        // Category breakdown for expenses
        val expenseByCat = expenseTxns.groupBy { it.category }
        val categoryBreakdown = expenseByCat.map { (catName, txns) ->
            val catTotal = txns.sumOf { it.amount }
            val percentage = if (totalExpense > 0) (catTotal / totalExpense * 100).toFloat() else 0f
            CategorySpending(
                categoryName = catName,
                amount = catTotal,
                percentage = percentage,
                count = txns.size,
                type = TransactionType.DEBIT
            )
        }.sortedByDescending { it.amount }

        val topCategory = categoryBreakdown.firstOrNull()
        val highestExpense = expenseTxns.maxByOrNull { it.amount }

        // Daily spendings
        val dailyMap = mutableMapOf<Int, Pair<Double, Double>>()
        for (d in 1..daysInMonth) {
            dailyMap[d] = Pair(0.0, 0.0)
        }
        val cal = Calendar.getInstance()
        for (txn in monthTxns) {
            cal.timeInMillis = txn.timestamp
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val current = dailyMap[day] ?: Pair(0.0, 0.0)
            if (txn.type == TransactionType.DEBIT) {
                dailyMap[day] = Pair(current.first + txn.amount, current.second)
            } else {
                dailyMap[day] = Pair(current.first, current.second + txn.amount)
            }
        }
        val dailySpendings = dailyMap.toSortedMap().map { (day, pair) ->
            DailySpendingItem(
                dayOfMonth = day,
                expense = pair.first,
                income = pair.second
            )
        }

        // Multi-month trends (last 6 months relative to the selected month)
        val multiMonthTrends = mutableListOf<MonthlyTrendItem>()
        val trendCal = Calendar.getInstance()
        trendCal.set(Calendar.YEAR, year)
        trendCal.set(Calendar.MONTH, month - 1)
        trendCal.set(Calendar.DAY_OF_MONTH, 1)

        for (i in 5 downTo 0) {
            val c = trendCal.clone() as Calendar
            c.add(Calendar.MONTH, -i)
            val tYear = c.get(Calendar.YEAR)
            val tMonth = c.get(Calendar.MONTH) + 1
            val tStart = DateUtils.getMonthStartEpoch(tYear, tMonth)
            val tEnd = DateUtils.getMonthEndEpoch(tYear, tMonth)

            val tTxns = transactions.filter { it.timestamp in tStart..tEnd }
            val tIncome = tTxns.filter { it.type == TransactionType.CREDIT }.sumOf { it.amount }
            val tExpense = tTxns.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount }

            multiMonthTrends.add(
                MonthlyTrendItem(
                    yearMonthKey = "$tYear-${tMonth.toString().padStart(2, '0')}",
                    label = DateUtils.formatShortMonthYear(tYear, tMonth),
                    income = tIncome,
                    expense = tExpense,
                    net = tIncome - tExpense
                )
            )
        }

        MonthlyAnalyticsReport(
            year = year,
            month = month,
            monthDisplayName = DateUtils.formatMonthYear(year, month),
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netSavings = netSavings,
            savingsRatePercentage = savingsRate,
            averageDailyExpense = avgDaily,
            topSpendingCategory = topCategory,
            highestSingleExpense = highestExpense,
            categoryBreakdown = categoryBreakdown,
            dailySpendings = dailySpendings,
            multiMonthTrends = multiMonthTrends
        )
    }

    /**
     * Flexible multi-timeframe analytics: Daily, Monthly, Yearly, and Custom Date Range
     */
    fun getComprehensiveAnalytics(
        timeframe: AnalyticsTimeframe,
        selectedDateEpoch: Long,
        year: Int,
        month: Int,
        customStartEpoch: Long,
        customEndEpoch: Long
    ): Flow<ComprehensiveAnalyticsReport> = combine(
        allTransactions,
        allAccounts
    ) { transactions, accounts ->
        val accountMap = accounts.associateBy { it.id }

        val startEpoch: Long
        val endEpoch: Long
        val title: String
        val subtitle: String
        val unitLabel: String
        var divisor = 1.0

        when (timeframe) {
            AnalyticsTimeframe.DAILY -> {
                startEpoch = DateUtils.getDayStartEpoch(selectedDateEpoch)
                endEpoch = DateUtils.getDayEndEpoch(selectedDateEpoch)
                title = DateUtils.formatDateOnly(selectedDateEpoch)
                subtitle = "Daily Expenditure & Day Summary"
                unitLabel = "Today"
                divisor = 1.0
            }
            AnalyticsTimeframe.MONTHLY -> {
                startEpoch = DateUtils.getMonthStartEpoch(year, month)
                endEpoch = DateUtils.getMonthEndEpoch(year, month)
                title = DateUtils.formatMonthYear(year, month)
                subtitle = "Monthly Expenditure & Day-by-Day Trends"
                unitLabel = "Per Day"
                val daysInMonth = DateUtils.getDaysInMonth(year, month)
                divisor = if (daysInMonth > 0) daysInMonth.toDouble() else 1.0
            }
            AnalyticsTimeframe.YEARLY -> {
                startEpoch = DateUtils.getYearStartEpoch(year)
                endEpoch = DateUtils.getYearEndEpoch(year)
                title = "Year $year"
                subtitle = "Annual Expenditure & 12-Month Trends"
                unitLabel = "Per Month"
                divisor = 12.0
            }
            AnalyticsTimeframe.CUSTOM -> {
                val s = minOf(customStartEpoch, customEndEpoch)
                val e = maxOf(customStartEpoch, customEndEpoch)
                startEpoch = DateUtils.getDayStartEpoch(s)
                endEpoch = DateUtils.getDayEndEpoch(e)
                title = "${DateUtils.formatDateOnly(startEpoch)} - ${DateUtils.formatDateOnly(endEpoch)}"
                subtitle = "Custom Time Expenditure Report"
                unitLabel = "Per Day"
                val diffDays = maxOf(1, ((endEpoch - startEpoch) / (24 * 3600 * 1000L)).toInt() + 1)
                divisor = diffDays.toDouble()
            }
        }

        val filteredTxns = transactions.filter { it.timestamp in startEpoch..endEpoch }
        val incomeTxns = filteredTxns.filter { it.type == TransactionType.CREDIT }
        val expenseTxns = filteredTxns.filter { it.type == TransactionType.DEBIT }

        val totalIncome = incomeTxns.sumOf { it.amount }
        val totalExpense = expenseTxns.sumOf { it.amount }
        val netSavings = totalIncome - totalExpense
        val savingsRate = if (totalIncome > 0) ((netSavings / totalIncome) * 100).toFloat().coerceIn(0f, 100f) else 0f
        val avgExpense = if (divisor > 0) totalExpense / divisor else 0.0

        // Category breakdown
        val expenseByCat = expenseTxns.groupBy { it.category }
        val categoryBreakdown = expenseByCat.map { (catName, txns) ->
            val catTotal = txns.sumOf { it.amount }
            val percentage = if (totalExpense > 0) (catTotal / totalExpense * 100).toFloat() else 0f
            CategorySpending(
                categoryName = catName,
                amount = catTotal,
                percentage = percentage,
                count = txns.size,
                type = TransactionType.DEBIT
            )
        }.sortedByDescending { it.amount }

        val topCategory = categoryBreakdown.firstOrNull()
        val highestExpense = expenseTxns.maxByOrNull { it.amount }

        // Generate appropriate chart items depending on timeframe
        val chartItems = mutableListOf<AnalyticsBarItem>()
        val cal = Calendar.getInstance()

        when (timeframe) {
            AnalyticsTimeframe.DAILY -> {
                // Group by 4-hour slots: 0-4, 4-8, 8-12, 12-16, 16-20, 20-24
                val timeSlots = listOf(
                    "Night (12-4 AM)" to (0..3),
                    "Early (4-8 AM)" to (4..7),
                    "Morning (8-12 PM)" to (8..11),
                    "Afternoon (12-4 PM)" to (12..15),
                    "Evening (4-8 PM)" to (16..19),
                    "Night (8-12 PM)" to (20..23)
                )
                timeSlots.forEach { (slotLabel, hourRange) ->
                    val slotTxns = filteredTxns.filter {
                        cal.timeInMillis = it.timestamp
                        cal.get(Calendar.HOUR_OF_DAY) in hourRange
                    }
                    val exp = slotTxns.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount }
                    val inc = slotTxns.filter { it.type == TransactionType.CREDIT }.sumOf { it.amount }
                    chartItems.add(
                        AnalyticsBarItem(
                            label = slotLabel.substringBefore(" "),
                            subLabel = slotLabel.substringAfter(" "),
                            expense = exp,
                            income = inc
                        )
                    )
                }
            }
            AnalyticsTimeframe.MONTHLY -> {
                val daysInMonth = DateUtils.getDaysInMonth(year, month)
                for (d in 1..daysInMonth) {
                    val dayTxns = filteredTxns.filter {
                        cal.timeInMillis = it.timestamp
                        cal.get(Calendar.DAY_OF_MONTH) == d
                    }
                    val exp = dayTxns.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount }
                    val inc = dayTxns.filter { it.type == TransactionType.CREDIT }.sumOf { it.amount }
                    chartItems.add(
                        AnalyticsBarItem(
                            label = d.toString(),
                            subLabel = "",
                            expense = exp,
                            income = inc
                        )
                    )
                }
            }
            AnalyticsTimeframe.YEARLY -> {
                val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                for (mIndex in 0..11) {
                    val monthTxns = filteredTxns.filter {
                        cal.timeInMillis = it.timestamp
                        cal.get(Calendar.MONTH) == mIndex
                    }
                    val exp = monthTxns.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount }
                    val inc = monthTxns.filter { it.type == TransactionType.CREDIT }.sumOf { it.amount }
                    chartItems.add(
                        AnalyticsBarItem(
                            label = months[mIndex],
                            subLabel = year.toString(),
                            expense = exp,
                            income = inc
                        )
                    )
                }
            }
            AnalyticsTimeframe.CUSTOM -> {
                // If <= 31 days, show daily bars
                val totalDays = maxOf(1, ((endEpoch - startEpoch) / (24 * 3600 * 1000L)).toInt() + 1)
                if (totalDays <= 31) {
                    for (i in 0 until totalDays) {
                        val dayStart = startEpoch + (i * 24 * 3600 * 1000L)
                        val dayEnd = dayStart + (24 * 3600 * 1000L) - 1
                        val dayTxns = filteredTxns.filter { it.timestamp in dayStart..dayEnd }
                        val exp = dayTxns.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount }
                        val inc = dayTxns.filter { it.type == TransactionType.CREDIT }.sumOf { it.amount }
                        cal.timeInMillis = dayStart
                        chartItems.add(
                            AnalyticsBarItem(
                                label = "${cal.get(Calendar.DAY_OF_MONTH)}",
                                subLabel = "${cal.get(Calendar.MONTH) + 1}",
                                expense = exp,
                                income = inc
                            )
                        )
                    }
                } else {
                    // Group by month
                    val monthGrouped = filteredTxns.groupBy {
                        cal.timeInMillis = it.timestamp
                        "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH) + 1}"
                    }
                    monthGrouped.toSortedMap().forEach { (k, txns) ->
                        val exp = txns.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount }
                        val inc = txns.filter { it.type == TransactionType.CREDIT }.sumOf { it.amount }
                        val parts = k.split("-")
                        val mNum = parts.getOrNull(1)?.toIntOrNull() ?: 1
                        val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                        chartItems.add(
                            AnalyticsBarItem(
                                label = months.getOrElse(mNum - 1) { "M" },
                                subLabel = parts.getOrNull(0) ?: "",
                                expense = exp,
                                income = inc
                            )
                        )
                    }
                }
            }
        }

        // Transactions in period enriched with account metadata
        val enrichedTxns = filteredTxns.map { txn ->
            val acc = accountMap[txn.accountId]
            TransactionWithAccount(
                transaction = txn,
                accountName = acc?.name ?: "Unknown Account",
                accountColorHex = acc?.colorHex ?: "#047857"
            )
        }

        ComprehensiveAnalyticsReport(
            timeframe = timeframe,
            title = title,
            subtitle = subtitle,
            totalExpense = totalExpense,
            totalIncome = totalIncome,
            netSavings = netSavings,
            savingsRatePercentage = savingsRate,
            transactionCount = filteredTxns.size,
            averageExpensePerUnit = avgExpense,
            averageExpenseUnitLabel = unitLabel,
            topSpendingCategory = topCategory,
            highestSingleExpense = highestExpense,
            categoryBreakdown = categoryBreakdown,
            chartItems = chartItems,
            transactionsInPeriod = enrichedTxns
        )
    }

    suspend fun insertAccount(account: Account): Long = accountDao.insertAccount(account)
    suspend fun updateAccount(account: Account) = accountDao.updateAccount(account)
    suspend fun getAccountByIdOnce(id: Long): Account? = accountDao.getAccountByIdOnce(id)
    suspend fun allAccountsOnce(): List<Account> = accountDao.getAllAccountsOnce()
    suspend fun getTransactionsByAccountOnce(accountId: Long): List<Transaction> =
        transactionDao.getTransactionsByAccountOnce(accountId)
    suspend fun deleteAccount(account: Account) {
        transactionDao.deleteTransactionsForAccount(account.id)
        accountDao.deleteAccount(account)
    }
    suspend fun deleteAccounts(accountIds: List<Long>) {
        if (accountIds.isEmpty()) return
        accountIds.forEach { accId ->
            transactionDao.deleteTransactionsForAccount(accId)
        }
        accountDao.deleteAccountsByIds(accountIds)
    }

    suspend fun insertTransaction(transaction: Transaction): Long = transactionDao.insertTransaction(transaction)
    suspend fun updateTransaction(transaction: Transaction) = transactionDao.updateTransaction(transaction)
    suspend fun allTransactionsOnce(): List<Transaction> = transactionDao.getAllTransactionsOnce()

    suspend fun insertTransfer(
        fromAccountId: Long,
        toAccountId: Long,
        amount: Double,
        note: String,
        timestamp: Long,
        paymentApp: String,
        receiptImageUri: String? = null
    ) {
        val fromAcc = accountDao.getAccountByIdOnce(fromAccountId)
        val toAcc = accountDao.getAccountByIdOnce(toAccountId)
        val fromName = fromAcc?.name ?: "Account"
        val toName = toAcc?.name ?: "Account"

        val userNote = note.trim()
        val debitNote = if (userNote.isNotBlank()) "$userNote (Transfer to $toName)" else "Transfer to $toName"
        val creditNote = if (userNote.isNotBlank()) "$userNote (Transfer from $fromName)" else "Transfer from $fromName"

        val debitTxn = Transaction(
            accountId = fromAccountId,
            amount = amount,
            type = TransactionType.DEBIT,
            category = "Self Transfer",
            note = debitNote,
            timestamp = timestamp,
            paymentApp = paymentApp,
            transferToAccountId = toAccountId,
            receiptImageUri = receiptImageUri
        )
        val debitId = transactionDao.insertTransaction(debitTxn)

        val creditTxn = Transaction(
            accountId = toAccountId,
            amount = amount,
            type = TransactionType.CREDIT,
            category = "Self Transfer",
            note = creditNote,
            timestamp = timestamp,
            paymentApp = paymentApp,
            transferLinkedId = debitId,
            transferToAccountId = fromAccountId,
            receiptImageUri = receiptImageUri
        )
        val creditId = transactionDao.insertTransaction(creditTxn)

        // Link debit transaction back to credit transaction
        transactionDao.updateTransaction(debitTxn.copy(id = debitId, transferLinkedId = creditId))
    }

    suspend fun deleteTransaction(transaction: Transaction) {
        val linkedId = transaction.transferLinkedId
        transactionDao.deleteTransaction(transaction)
        if (linkedId != null && linkedId > 0) {
            val linked = transactionDao.getTransactionByIdOnce(linkedId)
            if (linked != null) {
                transactionDao.deleteTransaction(linked)
            }
        }
    }

    suspend fun deleteTransactions(transactionIds: List<Long>) {
        if (transactionIds.isEmpty()) return
        transactionDao.deleteTransactionsByIds(transactionIds)
    }

    suspend fun getTransactionById(id: Long): Transaction? {
        return transactionDao.getTransactionByIdOnce(id)
    }

    suspend fun updateTransactionReason(transactionId: Long, reason: String, category: String) {
        transactionDao.updateTransactionReason(
            id = transactionId,
            note = reason.trim(),
            category = category,
            needsReason = false
        )
    }

    suspend fun findRecentDuplicateUpiTransaction(
        amount: Double,
        paymentApp: String,
        timestamp: Long,
        windowMillis: Long = 90_000L
    ): Transaction? {
        return transactionDao.findRecentDuplicate(
            amount = amount,
            paymentApp = paymentApp,
            startTime = timestamp - windowMillis,
            endTime = timestamp + windowMillis
        )
    }


    suspend fun clearAllData() {
        transactionDao.deleteAllTransactions()
        accountDao.deleteAllAccounts()
    }
}
