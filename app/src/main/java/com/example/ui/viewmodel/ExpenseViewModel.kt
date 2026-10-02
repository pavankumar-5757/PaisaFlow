package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.data.model.AccountWithBalance
import com.example.data.model.AnalyticsTimeframe
import com.example.data.model.CategoryConstants
import com.example.data.model.ComprehensiveAnalyticsReport
import com.example.data.model.MonthlyAnalyticsReport
import com.example.data.model.Transaction
import com.example.data.model.TransactionType
import com.example.data.model.TransactionWithAccount
import com.example.data.repository.ExpenseRepository
import com.example.util.BankSmsReader
import com.example.util.BiometricAuthManager
import com.example.util.BiometricCapability
import com.example.util.CloudSyncManager
import com.example.util.CloudSyncStatus
import com.example.util.DateUtils
import com.example.util.DeviceGoogleAccount
import com.example.util.GoogleUserProfile
import com.example.util.OnboardingPreferences
import com.example.util.ParsedBankTransaction
import com.example.util.PendingSmsStore
import com.example.util.SecurityPreferences
import com.example.util.ThemePreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class NavDestination {
    DASHBOARD,
    ACCOUNT_DETAIL,
    ANALYTICS,
    ALL_TRANSACTIONS,
    SETTINGS
}

sealed class DeleteItemTarget {
    data class TargetTransaction(val transaction: Transaction) : DeleteItemTarget()
    data class TargetAccount(val account: Account) : DeleteItemTarget()
    data class TargetMultipleTransactions(val transactions: List<Transaction>) : DeleteItemTarget()
    data class TargetMultipleAccounts(val accounts: List<Account>) : DeleteItemTarget()
}

private data class MultiTimeframeParams(
    val timeframe: AnalyticsTimeframe,
    val dayEpoch: Long,
    val year: Int,
    val month: Int,
    val customStart: Long,
    val customEnd: Long
)

class ExpenseViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application, viewModelScope)
    private val repository = ExpenseRepository(db.accountDao(), db.transactionDao())
    val onboardingPreferences = OnboardingPreferences(application)

    // Navigation State
    private val _currentScreen = MutableStateFlow(NavDestination.DASHBOARD)
    val currentScreen: StateFlow<NavDestination> = _currentScreen.asStateFlow()

    private val _selectedAccountId = MutableStateFlow<Long?>(null)
    val selectedAccountId: StateFlow<Long?> = _selectedAccountId.asStateFlow()

    // Theme management (persisted)
    private val themePreferences = ThemePreferences(application)
    private val _selectedThemeId = MutableStateFlow(themePreferences.themeId)
    val selectedThemeId: StateFlow<String> = _selectedThemeId.asStateFlow()

    // Dark theme preference: null -> system default, true -> dark, false -> light
    private val _isDarkTheme = MutableStateFlow<Boolean?>(themePreferences.isDarkTheme)
    val isDarkTheme: StateFlow<Boolean?> = _isDarkTheme.asStateFlow()

    // Analytics Timeframe & Range Selectors
    private val currentCal = Calendar.getInstance()
    private val _analyticsTimeframe = MutableStateFlow(AnalyticsTimeframe.MONTHLY)
    val analyticsTimeframe: StateFlow<AnalyticsTimeframe> = _analyticsTimeframe.asStateFlow()

    private val _selectedDayEpoch = MutableStateFlow(System.currentTimeMillis())
    val selectedDayEpoch: StateFlow<Long> = _selectedDayEpoch.asStateFlow()

    private val _selectedYear = MutableStateFlow(currentCal.get(Calendar.YEAR))
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _selectedMonth = MutableStateFlow(currentCal.get(Calendar.MONTH) + 1) // 1-12
    val selectedMonth: StateFlow<Int> = _selectedMonth.asStateFlow()

    private val _customStartDate = MutableStateFlow(DateUtils.getMonthStartEpoch(currentCal.get(Calendar.YEAR), currentCal.get(Calendar.MONTH) + 1))
    val customStartDate: StateFlow<Long> = _customStartDate.asStateFlow()

    private val _customEndDate = MutableStateFlow(System.currentTimeMillis())
    val customEndDate: StateFlow<Long> = _customEndDate.asStateFlow()

    // Global filtering and search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _typeFilter = MutableStateFlow<TransactionType?>(null) // null = Both / All, CREDIT = Credit, DEBIT = Debit
    val typeFilter: StateFlow<TransactionType?> = _typeFilter.asStateFlow()

    private val _categoryFilter = MutableStateFlow<String?>(null)
    val categoryFilter: StateFlow<String?> = _categoryFilter.asStateFlow()

    private val _contactFilter = MutableStateFlow<String>("") // Filter by recipient contact or name
    val contactFilter: StateFlow<String> = _contactFilter.asStateFlow()

    private val _minAmountFilter = MutableStateFlow<Double?>(null)
    val minAmountFilter: StateFlow<Double?> = _minAmountFilter.asStateFlow()

    private val _maxAmountFilter = MutableStateFlow<Double?>(null)
    val maxAmountFilter: StateFlow<Double?> = _maxAmountFilter.asStateFlow()

    private val _isP2pOnlyFilter = MutableStateFlow<Boolean>(false)
    val isP2pOnlyFilter: StateFlow<Boolean> = _isP2pOnlyFilter.asStateFlow()

    // Dialog & Sheet States
    private val _isTransactionSheetOpen = MutableStateFlow(false)
    val isTransactionSheetOpen: StateFlow<Boolean> = _isTransactionSheetOpen.asStateFlow()

    private val _editingTransaction = MutableStateFlow<Transaction?>(null)
    val editingTransaction: StateFlow<Transaction?> = _editingTransaction.asStateFlow()

    private val _isAccountDialogOpen = MutableStateFlow(false)
    val isAccountDialogOpen: StateFlow<Boolean> = _isAccountDialogOpen.asStateFlow()

    private val _editingAccount = MutableStateFlow<Account?>(null)
    val editingAccount: StateFlow<Account?> = _editingAccount.asStateFlow()

    private val _deleteTarget = MutableStateFlow<DeleteItemTarget?>(null)
    val deleteTarget: StateFlow<DeleteItemTarget?> = _deleteTarget.asStateFlow()

    // Security & App Lock State
    private val securityPrefs = SecurityPreferences(application)
    private val _isAppLockEnabled = MutableStateFlow(securityPrefs.isAppLockEnabled)
    val isAppLockEnabled: StateFlow<Boolean> = _isAppLockEnabled.asStateFlow()

    private val _lockTimeoutMinutes = MutableStateFlow(securityPrefs.lockTimeoutMinutes)
    val lockTimeoutMinutes: StateFlow<Int> = _lockTimeoutMinutes.asStateFlow()

    private val _isAppLocked = MutableStateFlow(securityPrefs.shouldLockNow())
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _isSecurityDialogOpen = MutableStateFlow(false)
    val isSecurityDialogOpen: StateFlow<Boolean> = _isSecurityDialogOpen.asStateFlow()

    private val _biometricCapability = MutableStateFlow(BiometricAuthManager.checkBiometricCapability(application))
    val biometricCapability: StateFlow<BiometricCapability> = _biometricCapability.asStateFlow()

    private val _authErrorMessage = MutableStateFlow<String?>(null)
    val authErrorMessage: StateFlow<String?> = _authErrorMessage.asStateFlow()

    // Google Cloud Sync State
    private val cloudSyncManager = CloudSyncManager(application)
    val googleUser: StateFlow<GoogleUserProfile?> = cloudSyncManager.currentUser
    val cloudSyncStatus: StateFlow<CloudSyncStatus> = cloudSyncManager.syncStatus
    val isAutoSyncEnabled: StateFlow<Boolean> = cloudSyncManager.isAutoSyncEnabled

    private val _isCloudSyncDialogOpen = MutableStateFlow(false)
    val isCloudSyncDialogOpen: StateFlow<Boolean> = _isCloudSyncDialogOpen.asStateFlow()

    // Google Account Chooser State
    private val _isAccountChooserOpen = MutableStateFlow(false)
    val isAccountChooserOpen: StateFlow<Boolean> = _isAccountChooserOpen.asStateFlow()

    // First-time install Google Login Prompt State
    private val _isFirstTimeLoginPromptOpen = MutableStateFlow(
        !onboardingPreferences.hasCompletedInitialLoginPrompt && cloudSyncManager.currentUser.value == null
    )
    val isFirstTimeLoginPromptOpen: StateFlow<Boolean> = _isFirstTimeLoginPromptOpen.asStateFlow()

    private val _availableGoogleAccounts = MutableStateFlow<List<DeviceGoogleAccount>>(emptyList())
    val availableGoogleAccounts: StateFlow<List<DeviceGoogleAccount>> = _availableGoogleAccounts.asStateFlow()

    init {
        // First-time install check: ensure initial state is clean, but check if persistent cloud backup exists to restore!
        if (!onboardingPreferences.hasCleanSlateInitialized) {
            viewModelScope.launch {
                onboardingPreferences.hasCleanSlateInitialized = true
                val existingAccCount = repository.allAccountsOnce().size
                val existingTxnCount = repository.allTransactionsOnce().size
                // Only restore from cloud backup if database is currently empty
                if (existingAccCount == 0 && existingTxnCount == 0) {
                    val backupPayload = cloudSyncManager.getCloudBackupPayload()
                    if (cloudSyncManager.isValidBackupPayload(backupPayload)) {
                        restoreCloudBackup()
                    }
                }
            }
        }

        if (!onboardingPreferences.hasCompletedInitialLoginPrompt && cloudSyncManager.currentUser.value == null) {
            _availableGoogleAccounts.value = cloudSyncManager.getDeviceGoogleAccounts()
        }
    }

    // QR Code Scanner Sheet State
    private val _isQrScannerOpen = MutableStateFlow(false)
    val isQrScannerOpen: StateFlow<Boolean> = _isQrScannerOpen.asStateFlow()

    // Bank SMS Sync State
    private val _isSmsImportDialogOpen = MutableStateFlow(false)
    val isSmsImportDialogOpen: StateFlow<Boolean> = _isSmsImportDialogOpen.asStateFlow()

    private val _detectedSmsTransactions = MutableStateFlow<List<ParsedBankTransaction>>(emptyList())
    val detectedSmsTransactions: StateFlow<List<ParsedBankTransaction>> = _detectedSmsTransactions.asStateFlow()

    private val _isScanningSms = MutableStateFlow(false)
    val isScanningSms: StateFlow<Boolean> = _isScanningSms.asStateFlow()

    private val _smsSyncSuccessMessage = MutableStateFlow<String?>(null)
    val smsSyncSuccessMessage: StateFlow<String?> = _smsSyncSuccessMessage.asStateFlow()

    // Core Data Streams
    val accountsWithBalance: StateFlow<List<AccountWithBalance>> = repository.accountsWithBalance
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val totalBalance: StateFlow<Double> = repository.totalBalance
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0.0
        )

    val allTransactions: StateFlow<List<TransactionWithAccount>> = repository.transactionsWithAccount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Distinct list of recipient contacts and names across all transactions for quick selection
    val p2pContacts: StateFlow<List<String>> = allTransactions.map { txns ->
        txns.mapNotNull { it.transaction.receiverContact.takeIf { c -> c.isNotBlank() } }
            .distinct()
            .sorted()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Current Selected Account with Balance
    val selectedAccountWithBalance: StateFlow<AccountWithBalance?> = combine(
        accountsWithBalance,
        _selectedAccountId
    ) { accounts, selectedId ->
        accounts.find { it.account.id == selectedId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    // Filter criteria helper models
    private data class AdvancedFilterDetail(
        val contact: String,
        val minAmount: Double?,
        val maxAmount: Double?,
        val p2pOnly: Boolean
    )

    private data class CompleteTransactionFilter(
        val query: String,
        val type: TransactionType?,
        val category: String?,
        val contact: String,
        val minAmount: Double?,
        val maxAmount: Double?,
        val p2pOnly: Boolean
    )

    // Filtered transactions for the current screen context
    val filteredTransactions: StateFlow<List<TransactionWithAccount>> = combine(
        allTransactions,
        _selectedAccountId,
        combine(
            combine(_searchQuery, _typeFilter, _categoryFilter) { q, t, c -> Triple(q, t, c) },
            combine(_contactFilter, _minAmountFilter, _maxAmountFilter, _isP2pOnlyFilter) { contact, minA, maxA, p2p ->
                AdvancedFilterDetail(contact, minA, maxA, p2p)
            }
        ) { (q, t, c), adv ->
            CompleteTransactionFilter(q, t, c, adv.contact, adv.minAmount, adv.maxAmount, adv.p2pOnly)
        }
    ) { transactions, selectedAccId, filter ->
        transactions.filter { txnWithAcc ->
            val txn = txnWithAcc.transaction
            val matchesAccount = selectedAccId == null || txn.accountId == selectedAccId
            val matchesType = filter.type == null || txn.type == filter.type
            val matchesCategory = filter.category == null || txn.category.equals(filter.category, ignoreCase = true)

            val matchesP2pOnly = !filter.p2pOnly ||
                    txn.category.contains("P2P", ignoreCase = true) ||
                    txn.receiverContact.isNotBlank() ||
                    txn.transferToAccountId != null

            val matchesContact = filter.contact.isBlank() ||
                    txn.receiverContact.contains(filter.contact.trim(), ignoreCase = true)

            val matchesMinAmount = filter.minAmount == null || txn.amount >= filter.minAmount
            val matchesMaxAmount = filter.maxAmount == null || txn.amount <= filter.maxAmount

            val q = filter.query.trim().lowercase().removePrefix("₹").trim()
            val matchesQuery = q.isBlank() || run {
                val noteMatch = txn.note.contains(q, ignoreCase = true)
                val catMatch = txn.category.contains(q, ignoreCase = true)
                val accMatch = txnWithAcc.accountName.contains(q, ignoreCase = true)
                val contactMatch = txn.receiverContact.contains(q, ignoreCase = true)
                val paymentAppMatch = txn.paymentApp.contains(q, ignoreCase = true)
                val typeMatch = if (q == "credit" || q == "income") txn.type == TransactionType.CREDIT
                                else if (q == "debit" || q == "expense") txn.type == TransactionType.DEBIT
                                else false
                val qNum = q.toDoubleOrNull()
                val amountMatch = if (qNum != null) {
                    kotlin.math.abs(txn.amount - qNum) < 0.01 || txn.amount.toString().contains(q)
                } else {
                    txn.amount.toString().contains(q)
                }

                noteMatch || catMatch || accMatch || contactMatch || paymentAppMatch || typeMatch || amountMatch
            }

            matchesAccount && matchesType && matchesCategory && matchesP2pOnly && matchesContact && matchesMinAmount && matchesMaxAmount && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Dynamic Monthly Analytics
    @OptIn(ExperimentalCoroutinesApi::class)
    val monthlyAnalytics: StateFlow<MonthlyAnalyticsReport?> = combine(
        _selectedYear,
        _selectedMonth
    ) { year, month -> Pair(year, month) }
        .flatMapLatest { (year, month) ->
            repository.getMonthlyAnalytics(year, month)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    // Dynamic Multi-Timeframe Comprehensive Analytics (Daily, Monthly, Yearly, Custom)
    @OptIn(ExperimentalCoroutinesApi::class)
    val comprehensiveAnalytics: StateFlow<ComprehensiveAnalyticsReport?> = combine(
        _analyticsTimeframe,
        combine(_selectedDayEpoch, _selectedYear, _selectedMonth) { dayEpoch, year, month ->
            Triple(dayEpoch, year, month)
        },
        combine(_customStartDate, _customEndDate) { customStart, customEnd ->
            Pair(customStart, customEnd)
        }
    ) { timeframe, (dayEpoch, year, month), (customStart, customEnd) ->
        MultiTimeframeParams(timeframe, dayEpoch, year, month, customStart, customEnd)
    }.flatMapLatest { params ->
        repository.getComprehensiveAnalytics(
            timeframe = params.timeframe,
            selectedDateEpoch = params.dayEpoch,
            year = params.year,
            month = params.month,
            customStartEpoch = params.customStart,
            customEndEpoch = params.customEnd
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    // Navigation actions
    fun navigateTo(destination: NavDestination) {
        if (destination != NavDestination.ACCOUNT_DETAIL) {
            _selectedAccountId.value = null
        }
        _currentScreen.value = destination
    }

    fun openAccountDetails(accountId: Long) {
        _selectedAccountId.value = accountId
        _currentScreen.value = NavDestination.ACCOUNT_DETAIL
    }

    fun navigateBack() {
        if (_currentScreen.value == NavDestination.ACCOUNT_DETAIL) {
            _selectedAccountId.value = null
            _currentScreen.value = NavDestination.DASHBOARD
        } else {
            _currentScreen.value = NavDestination.DASHBOARD
        }
    }

    // Theme Management
    fun setAppTheme(themeId: String) {
        themePreferences.themeId = themeId
        _selectedThemeId.value = themeId
    }

    fun toggleTheme() {
        val nextMode = when (_isDarkTheme.value) {
            null -> true
            true -> false
            false -> null
        }
        setThemeMode(nextMode)
    }

    fun setThemeMode(isDark: Boolean?) {
        themePreferences.isDarkTheme = isDark
        _isDarkTheme.value = isDark
    }

    // Timeframe & Date Range Controls
    fun setAnalyticsTimeframe(timeframe: AnalyticsTimeframe) {
        _analyticsTimeframe.value = timeframe
    }

    fun previousDay() {
        _selectedDayEpoch.value = _selectedDayEpoch.value - (24 * 3600 * 1000L)
    }

    fun nextDay() {
        _selectedDayEpoch.value = _selectedDayEpoch.value + (24 * 3600 * 1000L)
    }

    fun selectDay(epoch: Long) {
        _selectedDayEpoch.value = epoch
    }

    fun previousYear() {
        _selectedYear.value = _selectedYear.value - 1
    }

    fun nextYear() {
        _selectedYear.value = _selectedYear.value + 1
    }

    fun selectYear(year: Int) {
        _selectedYear.value = year
    }

    fun setCustomDateRange(startEpoch: Long, endEpoch: Long) {
        _customStartDate.value = minOf(startEpoch, endEpoch)
        _customEndDate.value = maxOf(startEpoch, endEpoch)
    }

    // Month Selector Actions
    fun previousMonth() {
        val m = _selectedMonth.value
        val y = _selectedYear.value
        if (m == 1) {
            _selectedMonth.value = 12
            _selectedYear.value = y - 1
        } else {
            _selectedMonth.value = m - 1
        }
    }

    fun nextMonth() {
        val m = _selectedMonth.value
        val y = _selectedYear.value
        if (m == 12) {
            _selectedMonth.value = 1
            _selectedYear.value = y + 1
        } else {
            _selectedMonth.value = m + 1
        }
    }

    fun resetToCurrentMonth() {
        val cal = Calendar.getInstance()
        _selectedYear.value = cal.get(Calendar.YEAR)
        _selectedMonth.value = cal.get(Calendar.MONTH) + 1
        _selectedDayEpoch.value = System.currentTimeMillis()
    }

    // Filter controls
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setTypeFilter(type: TransactionType?) {
        _typeFilter.value = type
    }

    fun setCategoryFilter(category: String?) {
        _categoryFilter.value = category
    }

    fun setContactFilter(contactOrName: String) {
        _contactFilter.value = contactOrName
    }

    fun setAmountRangeFilter(min: Double?, max: Double?) {
        _minAmountFilter.value = min
        _maxAmountFilter.value = max
    }

    fun setP2pOnlyFilter(p2pOnly: Boolean) {
        _isP2pOnlyFilter.value = p2pOnly
    }

    fun clearAllFilters() {
        _searchQuery.value = ""
        _typeFilter.value = null
        _categoryFilter.value = null
        _contactFilter.value = ""
        _minAmountFilter.value = null
        _maxAmountFilter.value = null
        _isP2pOnlyFilter.value = false
    }

    fun clearFilters() {
        clearAllFilters()
    }

    // Transaction CRUD
    fun openAddTransaction(defaultAccountId: Long? = null) {
        _editingTransaction.value = null
        if (defaultAccountId != null) {
            _selectedAccountId.value = defaultAccountId
        }
        _isTransactionSheetOpen.value = true
    }

    fun openEditTransaction(transaction: Transaction) {
        _editingTransaction.value = transaction
        _isTransactionSheetOpen.value = true
    }

    fun closeTransactionSheet() {
        _isTransactionSheetOpen.value = false
        _editingTransaction.value = null
    }

    fun saveTransaction(
        id: Long = 0,
        accountId: Long,
        amount: Double,
        type: TransactionType,
        category: String,
        note: String,
        timestamp: Long,
        paymentApp: String = "",
        receiptImageUri: String? = null,
        receiverContact: String = ""
    ) {
        viewModelScope.launch {
            val txn = Transaction(
                id = id,
                accountId = accountId,
                amount = amount,
                type = type,
                category = category,
                note = note.trim(),
                timestamp = timestamp,
                paymentApp = paymentApp,
                receiptImageUri = receiptImageUri,
                receiverContact = receiverContact.trim()
            )
            if (id == 0L) {
                repository.insertTransaction(txn)
            } else {
                repository.updateTransaction(txn)
            }
            closeTransactionSheet()
            // Auto-sync on transaction creation/update
            triggerCloudSync()
        }
    }

    fun saveTransferTransaction(
        fromAccountId: Long,
        toAccountId: Long,
        amount: Double,
        note: String,
        timestamp: Long,
        paymentApp: String = "",
        receiptImageUri: String? = null
    ) {
        viewModelScope.launch {
            repository.insertTransfer(
                fromAccountId = fromAccountId,
                toAccountId = toAccountId,
                amount = amount,
                note = note,
                timestamp = timestamp,
                paymentApp = paymentApp,
                receiptImageUri = receiptImageUri
            )
            closeTransactionSheet()
            triggerCloudSync()
        }
    }

    fun confirmDeleteTransaction(transaction: Transaction) {
        _deleteTarget.value = DeleteItemTarget.TargetTransaction(transaction)
    }

    fun confirmDeleteMultipleTransactions(transactions: List<Transaction>) {
        if (transactions.isNotEmpty()) {
            _deleteTarget.value = DeleteItemTarget.TargetMultipleTransactions(transactions)
        }
    }

    // Account CRUD
    fun openAddAccount() {
        _editingAccount.value = null
        _isAccountDialogOpen.value = true
    }

    fun openEditAccount(account: Account) {
        _editingAccount.value = account
        _isAccountDialogOpen.value = true
    }

    fun closeAccountDialog() {
        _isAccountDialogOpen.value = false
        _editingAccount.value = null
    }

    fun saveAccount(
        id: Long = 0,
        name: String,
        type: AccountType,
        initialBalance: Double,
        colorHex: String,
        iconName: String = "account_balance"
    ) {
        viewModelScope.launch {
            val account = Account(
                id = id,
                name = name.trim(),
                type = type,
                initialBalance = initialBalance,
                colorHex = colorHex,
                iconName = iconName
            )
            if (id == 0L) {
                val newId = repository.insertAccount(account)
                // If on account detail, open newly created
            } else {
                repository.updateAccount(account)
            }
            closeAccountDialog()
            triggerCloudSync()
        }
    }

    fun confirmDeleteAccount(account: Account) {
        _deleteTarget.value = DeleteItemTarget.TargetAccount(account)
    }

    fun confirmDeleteMultipleAccounts(accounts: List<Account>) {
        if (accounts.isNotEmpty()) {
            _deleteTarget.value = DeleteItemTarget.TargetMultipleAccounts(accounts)
        }
    }

    fun cancelDelete() {
        _deleteTarget.value = null
    }

    fun executeDelete() {
        val target = _deleteTarget.value ?: return
        viewModelScope.launch {
            when (target) {
                is DeleteItemTarget.TargetTransaction -> {
                    repository.deleteTransaction(target.transaction)
                }
                is DeleteItemTarget.TargetAccount -> {
                    repository.deleteAccount(target.account)
                    if (_selectedAccountId.value == target.account.id) {
                        navigateBack()
                    }
                }
                is DeleteItemTarget.TargetMultipleTransactions -> {
                    repository.deleteTransactions(target.transactions.map { it.id })
                }
                is DeleteItemTarget.TargetMultipleAccounts -> {
                    val deletedIds = target.accounts.map { it.id }
                    repository.deleteAccounts(deletedIds)
                    if (deletedIds.contains(_selectedAccountId.value)) {
                        navigateBack()
                    }
                }
            }
            _deleteTarget.value = null
            // Auto-sync on transaction/account deletion
            triggerCloudSync()
        }
    }

    // Security & App Lock Actions
    fun openSecurityDialog() {
        _biometricCapability.value = BiometricAuthManager.checkBiometricCapability(getApplication())
        _isSecurityDialogOpen.value = true
    }

    fun closeSecurityDialog() {
        _isSecurityDialogOpen.value = false
    }

    fun unlockApp() {
        _isAppLocked.value = false
        _authErrorMessage.value = null
        securityPrefs.recordActivity()
    }

    fun lockAppNow() {
        if (_isAppLockEnabled.value) {
            _isAppLocked.value = true
        }
    }

    fun setAuthErrorMessage(msg: String?) {
        _authErrorMessage.value = msg
    }

    fun updateLockTimeout(minutes: Int) {
        securityPrefs.lockTimeoutMinutes = minutes
        _lockTimeoutMinutes.value = minutes
    }

    fun setAppLockEnabledState(enabled: Boolean) {
        securityPrefs.isAppLockEnabled = enabled
        _isAppLockEnabled.value = enabled
        if (enabled) {
            securityPrefs.recordActivity()
        } else {
            _isAppLocked.value = false
        }
    }

    fun checkAndRefreshCapability() {
        _biometricCapability.value = BiometricAuthManager.checkBiometricCapability(getApplication())
    }

    fun onAppForegrounded() {
        if (_isAppLockEnabled.value && securityPrefs.shouldLockNow()) {
            _isAppLocked.value = true
        }
    }

    fun onAppBackgrounded() {
        securityPrefs.recordActivity()
    }

    // QR Code Scanner & UPI Payment Operations
    fun openQrScanner() {
        _isQrScannerOpen.value = true
    }

    fun closeQrScanner() {
        _isQrScannerOpen.value = false
    }

    fun recordUpiPayment(
        accountId: Long,
        amount: Double,
        category: String,
        note: String,
        paymentApp: String = "",
        receiptImageUri: String? = null,
        receiverContact: String = ""
    ) {
        viewModelScope.launch {
            repository.insertTransaction(
                Transaction(
                    accountId = accountId,
                    amount = amount,
                    type = TransactionType.DEBIT,
                    category = category,
                    note = note,
                    timestamp = System.currentTimeMillis(),
                    paymentApp = paymentApp,
                    receiptImageUri = receiptImageUri,
                    receiverContact = receiverContact
                )
            )
            if (cloudSyncManager.isAutoSyncEnabled.value && cloudSyncManager.currentUser.value != null) {
                triggerCloudSync()
            }
        }
    }

    // Bank SMS Sync Operations
    fun openSmsImportDialog(context: android.content.Context = getApplication()) {
        _isSmsImportDialogOpen.value = true
        if (BankSmsReader.hasSmsPermission(context)) {
            scanBankSms(context)
        }
    }

    fun closeSmsImportDialog() {
        _isSmsImportDialogOpen.value = false
    }

    fun clearSmsSyncMessage() {
        _smsSyncSuccessMessage.value = null
    }

    fun updateTargetAccountForSmsTransaction(transactionId: String, accountId: Long) {
        val currentList = _detectedSmsTransactions.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == transactionId }
        if (index >= 0) {
            currentList[index] = currentList[index].copy(targetAccountId = accountId)
            _detectedSmsTransactions.value = currentList
        }
    }

    fun updateSmsTransactionAccount(transactionId: String, accountId: Long) {
        updateTargetAccountForSmsTransaction(transactionId, accountId)
    }

    fun updateSmsTransactionNote(transactionId: String, newNote: String) {
        val currentList = _detectedSmsTransactions.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == transactionId }
        if (index >= 0) {
            currentList[index] = currentList[index].copy(note = newNote)
            _detectedSmsTransactions.value = currentList
        }
    }

    fun scanBankSms(context: android.content.Context = getApplication()) {
        viewModelScope.launch {
            _isScanningSms.value = true
            val parsedList = BankSmsReader.readBankSms(context)
            val currentAccounts = accountsWithBalance.value
            val existingTxns = allTransactions.value

            // Match each parsed transaction with existing account if possible
            val matchedList = parsedList.map { parsed ->
                var matchedAccId: Long? = null

                // 1. Match by account number snippet (e.g. "4321")
                if (!parsed.accountSnippet.isNullOrBlank()) {
                    val matchBySnippet = currentAccounts.find {
                        it.account.name.contains(parsed.accountSnippet, ignoreCase = true)
                    }
                    if (matchBySnippet != null) {
                        matchedAccId = matchBySnippet.account.id
                    }
                }

                // 2. Match by bank name or sender code
                if (matchedAccId == null) {
                    val matchByBank = currentAccounts.find {
                        val accName = it.account.name.lowercase()
                        val bank = parsed.bankName.lowercase()
                        accName.contains(bank) || bank.contains(accName) ||
                            (parsed.sender.isNotEmpty() && accName.contains(parsed.sender.lowercase()))
                    }
                    if (matchByBank != null) {
                        matchedAccId = matchByBank.account.id
                    }
                }

                // 3. Fallback to first bank account or first account
                if (matchedAccId == null && currentAccounts.isNotEmpty()) {
                    matchedAccId = currentAccounts.firstOrNull { it.account.type == AccountType.BANK }?.account?.id
                        ?: currentAccounts.first().account.id
                }

                parsed.copy(targetAccountId = matchedAccId)
            }

            // Exclude exact duplicates already in DB (matching timestamp within 2 mins and exact amount)
            val nonDuplicates = matchedList.filter { candidate ->
                val isDuplicate = existingTxns.any { existing ->
                    Math.abs(existing.transaction.timestamp - candidate.timestamp) < 120_000 &&
                        Math.abs(existing.transaction.amount - candidate.amount) < 0.01
                }
                !isDuplicate
            }

            _detectedSmsTransactions.value = nonDuplicates
            _isScanningSms.value = false
            _isSmsImportDialogOpen.value = true
        }
    }

    fun importSmsTransactions(
        transactionsToImport: List<ParsedBankTransaction>,
        updateAccountBalances: Boolean = true
    ) {
        viewModelScope.launch {
            val accountsList = accountsWithBalance.value.toMutableList()
            var importedCount = 0

            for (parsed in transactionsToImport) {
                var targetId = parsed.targetAccountId

                // If no target account, find or auto-create account
                if (targetId == null || targetId <= 0L) {
                    val existingAccount = accountsList.find {
                        it.account.name.contains(parsed.bankName, ignoreCase = true)
                    }
                    if (existingAccount != null) {
                        targetId = existingAccount.account.id
                    } else {
                        val snippetStr = parsed.accountSnippet?.let { " (XX$it)" } ?: ""
                        val newAccount = Account(
                            name = "${parsed.bankName}$snippetStr",
                            type = AccountType.BANK,
                            initialBalance = 0.0,
                            colorHex = "#004C8F"
                        )
                        targetId = repository.insertAccount(newAccount)
                    }
                }

                val txn = Transaction(
                    accountId = targetId,
                    amount = parsed.amount,
                    type = parsed.type,
                    category = parsed.category,
                    note = parsed.note,
                    timestamp = parsed.timestamp
                )
                repository.insertTransaction(txn)
                importedCount++

                // Update balance in relevant account if closing balance was provided in SMS
                if (updateAccountBalances && parsed.balanceAfter != null && targetId > 0L) {
                    val accountObj = repository.getAccountByIdOnce(targetId)
                    if (accountObj != null) {
                        val txns = repository.getTransactionsByAccountOnce(targetId)
                        val credits = txns.filter { it.type == TransactionType.CREDIT }.sumOf { it.amount }
                        val debits = txns.filter { it.type == TransactionType.DEBIT }.sumOf { it.amount }
                        val calculatedInitial = parsed.balanceAfter - credits + debits
                        repository.updateAccount(accountObj.copy(initialBalance = calculatedInitial))
                    }
                }
            }

            _detectedSmsTransactions.value = emptyList()
            _isSmsImportDialogOpen.value = false
            _smsSyncSuccessMessage.value = "Imported $importedCount bank transactions and updated account balances!"

            if (cloudSyncManager.isAutoSyncEnabled.value && cloudSyncManager.currentUser.value != null) {
                triggerCloudSync()
            }
        }
    }

    // Google Cloud Sync Operations
    fun openCloudSyncDialog() {
        _isCloudSyncDialogOpen.value = true
    }

    fun closeCloudSyncDialog() {
        _isCloudSyncDialogOpen.value = false
    }

    fun openGoogleAccountChooser() {
        _availableGoogleAccounts.value = cloudSyncManager.getDeviceGoogleAccounts()
        _isAccountChooserOpen.value = true
    }

    fun closeGoogleAccountChooser() {
        _isAccountChooserOpen.value = false
    }

    fun skipFirstTimeLogin() {
        onboardingPreferences.hasCompletedInitialLoginPrompt = true
        _isFirstTimeLoginPromptOpen.value = false
    }

    fun completeFirstTimeLogin(email: String, displayName: String? = null) {
        onboardingPreferences.hasCompletedInitialLoginPrompt = true
        _isFirstTimeLoginPromptOpen.value = false
        selectGoogleAccount(email, displayName)
    }

    fun selectGoogleAccount(email: String, displayName: String? = null) {
        viewModelScope.launch {
            cloudSyncManager.signInWithSelectedAccount(email, displayName)
            closeGoogleAccountChooser()
            // If there is existing cloud backup data for this user account, automatically restore it
            val backupPayload = cloudSyncManager.getCloudBackupPayload(email)
            if (cloudSyncManager.isValidBackupPayload(backupPayload)) {
                restoreCloudBackup()
            } else if (cloudSyncManager.isAutoSyncEnabled.value) {
                val hasData = repository.allAccountsOnce().isNotEmpty() || repository.allTransactionsOnce().isNotEmpty()
                if (hasData) {
                    triggerCloudSync()
                }
            }
        }
    }

    fun getSystemAccountPickerIntent(): android.content.Intent {
        return cloudSyncManager.createSystemAccountPickerIntent()
    }

    fun signInWithGoogle(activity: android.app.Activity) {
        openGoogleAccountChooser()
    }

    fun signOutGoogle() {
        viewModelScope.launch {
            cloudSyncManager.signOut()
        }
    }

    fun toggleAutoSync(enabled: Boolean) {
        cloudSyncManager.setAutoSyncEnabled(enabled)
    }

    fun triggerCloudSync() {
        viewModelScope.launch {
            val accounts = repository.allAccountsOnce()
            val txns = repository.allTransactionsOnce()
            // Guard: Never perform cloud sync when local database is empty to prevent wiping out valid backups
            if (accounts.isEmpty() && txns.isEmpty()) {
                android.util.Log.d("ExpenseViewModel", "Skipping cloud sync: database is empty")
                return@launch
            }
            val user = cloudSyncManager.currentUser.value
            val payload = buildSyncJsonFromData(accounts, txns)
            cloudSyncManager.performCloudSync(
                accountsCount = accounts.size,
                transactionsCount = txns.size,
                payloadJson = payload,
                userEmail = user?.email
            )
        }
    }

    fun restoreCloudBackup() {
        viewModelScope.launch {
            val email = cloudSyncManager.currentUser.value?.email
            val payload = cloudSyncManager.getCloudBackupPayload(email)
            if (payload.isNullOrBlank() || !cloudSyncManager.isValidBackupPayload(payload)) {
                _smsSyncSuccessMessage.value = "No previous cloud backup with transactions was found."
                return@launch
            }
            try {
                val root = org.json.JSONObject(payload)
                val accountsArray = root.optJSONArray("accounts") ?: org.json.JSONArray()
                val currentAccounts = repository.allAccountsOnce()
                val accountNameToIdMap = mutableMapOf<String, Long>()
                // Populate existing accounts in map
                currentAccounts.forEach { acc ->
                    accountNameToIdMap[acc.name.lowercase().trim()] = acc.id
                }

                // Map backup account id to local account id
                val backupIdToLocalId = mutableMapOf<Long, Long>()
                var restoredAccountsCount = 0

                for (i in 0 until accountsArray.length()) {
                    val obj = accountsArray.getJSONObject(i)
                    val backupAccountId = obj.optLong("id", -1L)
                    val name = obj.optString("name", "Restored Account").trim()
                    val normalizedName = name.lowercase()
                    val typeStr = obj.optString("type", AccountType.BANK.name)
                    val type = try { AccountType.valueOf(typeStr) } catch (e: Exception) { AccountType.BANK }
                    val bal = obj.optDouble("initialBalance", 0.0)
                    val color = obj.optString("colorHex", "#004C8F")
                    val iconName = obj.optString("iconName", "account_balance")

                    val localAccountId = if (accountNameToIdMap.containsKey(normalizedName)) {
                        accountNameToIdMap[normalizedName]!!
                    } else {
                        val newId = repository.insertAccount(
                            Account(
                                name = name,
                                type = type,
                                initialBalance = bal,
                                colorHex = color,
                                iconName = iconName
                            )
                        )
                        accountNameToIdMap[normalizedName] = newId
                        restoredAccountsCount++
                        newId
                    }

                    if (backupAccountId != -1L) {
                        backupIdToLocalId[backupAccountId] = localAccountId
                    }
                }

                // Restore Transactions
                val txnsArray = root.optJSONArray("transactions") ?: org.json.JSONArray()

                // Fallback account creation if accounts list was empty in the backup file but transactions exist
                if (accountNameToIdMap.isEmpty() && txnsArray.length() > 0) {
                    val fallbackId = repository.insertAccount(
                        Account(
                            name = "Primary Bank",
                            type = AccountType.BANK,
                            initialBalance = 0.0,
                            colorHex = "#004C8F",
                            iconName = "account_balance"
                        )
                    )
                    accountNameToIdMap["primary bank"] = fallbackId
                    restoredAccountsCount++
                }

                val existingTxns = repository.allTransactionsOnce()
                // Construct a uniqueness signature set for existing transactions (amount + type + timestamp)
                val existingSignatures = existingTxns.map { txn ->
                    "${txn.amount}_${txn.type.name}_${txn.timestamp}"
                }.toMutableSet()

                var restoredTxnsCount = 0

                for (i in 0 until txnsArray.length()) {
                    val obj = txnsArray.getJSONObject(i)
                    val backupAccountId = obj.optLong("accountId", -1L)
                    val localAccountId = backupIdToLocalId[backupAccountId]
                        ?: accountNameToIdMap.values.firstOrNull()

                    if (localAccountId != null) {
                        val amount = obj.optDouble("amount", 0.0)
                        val typeStr = obj.optString("type", TransactionType.DEBIT.name)
                        val type = try { TransactionType.valueOf(typeStr) } catch (e: Exception) { TransactionType.DEBIT }
                        val category = obj.optString("category", "Other Expense")
                        val note = obj.optString("note", "")
                        val timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        val paymentApp = obj.optString("paymentApp", "")
                        val receiptImageUri = if (obj.has("receiptImageUri") && !obj.isNull("receiptImageUri")) {
                            val str = obj.optString("receiptImageUri")
                            str.takeIf { it.isNotBlank() && it != "null" }
                        } else null
                        val receiverContact = obj.optString("receiverContact", "")

                        val signature = "${amount}_${type.name}_${timestamp}"
                        if (!existingSignatures.contains(signature)) {
                            repository.insertTransaction(
                                Transaction(
                                    accountId = localAccountId,
                                    amount = amount,
                                    type = type,
                                    category = category,
                                    note = note,
                                    timestamp = timestamp,
                                    paymentApp = paymentApp,
                                    receiptImageUri = receiptImageUri,
                                    receiverContact = receiverContact
                                )
                            )
                            existingSignatures.add(signature)
                            restoredTxnsCount++
                        }
                    }
                }

                if (restoredTxnsCount > 0 || restoredAccountsCount > 0) {
                    _smsSyncSuccessMessage.value = "Restored $restoredTxnsCount transactions & $restoredAccountsCount accounts successfully!"
                } else if (existingTxns.isNotEmpty()) {
                    _smsSyncSuccessMessage.value = "All backup transactions are already present in your app."
                } else {
                    _smsSyncSuccessMessage.value = "No transactions found to restore."
                }
            } catch (e: Exception) {
                android.util.Log.e("ExpenseViewModel", "Error restoring backup", e)
                _smsSyncSuccessMessage.value = "Failed to restore cloud backup: ${e.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    private fun buildSyncJsonFromData(
        accounts: List<Account>,
        transactions: List<Transaction>
    ): String {
        val root = org.json.JSONObject()
        val accountsArray = org.json.JSONArray()
        accounts.forEach { acc ->
            val obj = org.json.JSONObject()
            obj.put("id", acc.id)
            obj.put("name", acc.name)
            obj.put("type", acc.type.name)
            obj.put("initialBalance", acc.initialBalance)
            obj.put("colorHex", acc.colorHex)
            obj.put("iconName", acc.iconName)
            accountsArray.put(obj)
        }
        root.put("accounts", accountsArray)

        val txnsArray = org.json.JSONArray()
        transactions.forEach { txn ->
            val obj = org.json.JSONObject()
            obj.put("id", txn.id)
            obj.put("accountId", txn.accountId)
            obj.put("amount", txn.amount)
            obj.put("type", txn.type.name)
            obj.put("category", txn.category)
            obj.put("note", txn.note)
            obj.put("timestamp", txn.timestamp)
            obj.put("paymentApp", txn.paymentApp)
            obj.put("receiptImageUri", txn.receiptImageUri)
            obj.put("receiverContact", txn.receiverContact)
            txnsArray.put(obj)
        }
        root.put("transactions", txnsArray)
        root.put("timestamp", System.currentTimeMillis())
        root.put("accountsCount", accounts.size)
        root.put("transactionsCount", transactions.size)
        return root.toString()
    }

    private fun buildSyncJson(
        accounts: List<AccountWithBalance>,
        transactions: List<TransactionWithAccount>
    ): String {
        val root = org.json.JSONObject()
        val accountsArray = org.json.JSONArray()
        accounts.forEach { accWithBal ->
            val obj = org.json.JSONObject()
            obj.put("id", accWithBal.account.id)
            obj.put("name", accWithBal.account.name)
            obj.put("type", accWithBal.account.type.name)
            obj.put("initialBalance", accWithBal.account.initialBalance)
            obj.put("currentBalance", accWithBal.currentBalance)
            obj.put("colorHex", accWithBal.account.colorHex)
            obj.put("iconName", accWithBal.account.iconName)
            accountsArray.put(obj)
        }
        root.put("accounts", accountsArray)

        val txnsArray = org.json.JSONArray()
        transactions.forEach { txnWithAcc ->
            val txn = txnWithAcc.transaction
            val obj = org.json.JSONObject()
            obj.put("id", txn.id)
            obj.put("accountId", txn.accountId)
            obj.put("amount", txn.amount)
            obj.put("type", txn.type.name)
            obj.put("category", txn.category)
            obj.put("note", txn.note)
            obj.put("timestamp", txn.timestamp)
            obj.put("paymentApp", txn.paymentApp)
            obj.put("receiptImageUri", txn.receiptImageUri)
            obj.put("receiverContact", txn.receiverContact)
            txnsArray.put(obj)
        }
        root.put("transactions", txnsArray)
        root.put("timestamp", System.currentTimeMillis())
        return root.toString()
    }
}
