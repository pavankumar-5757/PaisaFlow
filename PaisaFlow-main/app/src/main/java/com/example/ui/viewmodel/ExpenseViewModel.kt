package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.Intent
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
import com.example.util.BackupExportResult
import com.example.util.BackupFileInfo
import com.example.util.BackupRestoreResult
import com.example.util.BiometricAuthManager
import com.example.util.BiometricCapability
import com.example.util.CloudBackupActionResult
import com.example.util.CloudRestoreActionResult
import com.example.util.CloudSyncManager
import com.example.util.CloudSyncStatus
import com.example.util.DashboardPreferences
import com.example.util.DateUtils
import com.example.util.DeviceGoogleAccount
import com.example.util.DriveIntentAuthResult
import com.example.util.GoogleUserProfile
import com.example.util.LocalBackupManager
import com.example.util.OnboardingPreferences
import com.example.util.ParsedBankTransaction
import com.example.util.SecurityPreferences
import com.example.util.ThemePreferences
import com.example.util.TransactionDraft
import com.example.util.TransactionDraftPreferences
import com.example.util.UpiNotificationHelper
import com.example.util.UpiTrackingPreferences
import android.net.Uri
import java.io.File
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
    private val navigationBackStack = mutableListOf<NavDestination>()

    private val _selectedAccountId = MutableStateFlow<Long?>(null)
    val selectedAccountId: StateFlow<Long?> = _selectedAccountId.asStateFlow()

    // Theme management (persisted)
    private val themePreferences = ThemePreferences(application)
    private val _selectedThemeId = MutableStateFlow(themePreferences.themeId)
    val selectedThemeId: StateFlow<String> = _selectedThemeId.asStateFlow()

    // Dark theme preference: null -> system default, true -> dark, false -> light
    private val _isDarkTheme = MutableStateFlow<Boolean?>(themePreferences.isDarkTheme)
    val isDarkTheme: StateFlow<Boolean?> = _isDarkTheme.asStateFlow()

    // Dashboard Selected Bank Accounts for Total Balance calculation (empty = all accounts)
    private val dashboardPreferences = DashboardPreferences(application)
    private val _selectedBalanceAccountIds = MutableStateFlow(dashboardPreferences.selectedBalanceAccountIds)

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

    private val _isNeedsReasonOnlyFilter = MutableStateFlow<Boolean>(false)
    val needsReasonOnlyFilter: StateFlow<Boolean> = _isNeedsReasonOnlyFilter.asStateFlow()

    // Dialog & Sheet States (with persistent on-hold transaction draft support)
    private val transactionDraftPrefs = TransactionDraftPreferences(application)
    private val _transactionDraft = MutableStateFlow<TransactionDraft?>(transactionDraftPrefs.loadDraft())
    val transactionDraft: StateFlow<TransactionDraft?> = _transactionDraft.asStateFlow()

    private val _isTransactionSheetOpen = MutableStateFlow(_transactionDraft.value?.isSheetOpen == true)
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

    private val _availableGoogleAccounts = MutableStateFlow<List<DeviceGoogleAccount>>(
        cloudSyncManager.getDeviceGoogleAccounts()
    )
    val availableGoogleAccounts: StateFlow<List<DeviceGoogleAccount>> = _availableGoogleAccounts.asStateFlow()

    private val _isGoogleSigningIn = MutableStateFlow(false)
    val isGoogleSigningIn: StateFlow<Boolean> = _isGoogleSigningIn.asStateFlow()

    private val _googleSignInError = MutableStateFlow<String?>(null)
    val googleSignInError: StateFlow<String?> = _googleSignInError.asStateFlow()

    private enum class PendingDriveAction { BACKUP, RESTORE, AUTHORIZE_ONLY }
    private var pendingDriveAction: PendingDriveAction? = null
    private var nextConsentRequestId = 1L
    private var suppressNextAppLock = false

    data class PendingDriveConsentRequest(
        val id: Long,
        val pendingIntent: PendingIntent? = null,
        val fallbackIntent: Intent? = null
    )

    private val _pendingDriveConsentRequest = MutableStateFlow<PendingDriveConsentRequest?>(null)
    val pendingDriveConsentRequest: StateFlow<PendingDriveConsentRequest?> = _pendingDriveConsentRequest.asStateFlow()

    private val _isCloudRestoreInProgress = MutableStateFlow(false)
    val isCloudRestoreInProgress: StateFlow<Boolean> = _isCloudRestoreInProgress.asStateFlow()

    private val _cloudActionNotice = MutableStateFlow<String?>(null)
    val cloudActionNotice: StateFlow<String?> = _cloudActionNotice.asStateFlow()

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

    // UPI App Integration & Reason Prompt State
    private val upiTrackingPrefs = UpiTrackingPreferences(application)
    private val _isUpiIntegrationDialogOpen = MutableStateFlow(false)
    val isUpiIntegrationDialogOpen: StateFlow<Boolean> = _isUpiIntegrationDialogOpen.asStateFlow()

    private val _isUpiAutoTrackEnabled = MutableStateFlow(upiTrackingPrefs.isUpiAutoTrackEnabled)
    val isUpiAutoTrackEnabled: StateFlow<Boolean> = _isUpiAutoTrackEnabled.asStateFlow()

    private val _defaultUpiAccountId = MutableStateFlow(upiTrackingPrefs.defaultUpiAccountId)
    val defaultUpiAccountId: StateFlow<Long> = _defaultUpiAccountId.asStateFlow()

    private val _disabledUpiPackages = MutableStateFlow(upiTrackingPrefs.disabledPackages)
    val disabledUpiPackages: StateFlow<Set<String>> = _disabledUpiPackages.asStateFlow()

    private val _isNotificationListenerEnabled = MutableStateFlow(
        UpiNotificationHelper.isNotificationListenerEnabled(application)
    )
    val isNotificationListenerEnabled: StateFlow<Boolean> = _isNotificationListenerEnabled.asStateFlow()

    private val _hasPostNotificationsPermission = MutableStateFlow(
        UpiNotificationHelper.hasPostNotificationsPermission(application)
    )
    val hasPostNotificationsPermission: StateFlow<Boolean> = _hasPostNotificationsPermission.asStateFlow()

    // Local Storage Backup & Restore State
    private val _localBackups = MutableStateFlow<List<BackupFileInfo>>(emptyList())
    val localBackups: StateFlow<List<BackupFileInfo>> = _localBackups.asStateFlow()

    private val _lastBackupResult = MutableStateFlow<BackupExportResult?>(null)
    val lastBackupResult: StateFlow<BackupExportResult?> = _lastBackupResult.asStateFlow()

    private val _isBackupInProgress = MutableStateFlow(false)
    val isBackupInProgress: StateFlow<Boolean> = _isBackupInProgress.asStateFlow()

    private val _isRestoreInProgress = MutableStateFlow(false)
    val isRestoreInProgress: StateFlow<Boolean> = _isRestoreInProgress.asStateFlow()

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

    val selectedBalanceAccountIds: StateFlow<Set<Long>> = combine(
        accountsWithBalance,
        _selectedBalanceAccountIds
    ) { accounts, selectedIds ->
        val validIds = accounts.map { it.account.id }.toSet()
        val intersection = selectedIds.intersect(validIds)
        if (intersection.isEmpty() || (validIds.isNotEmpty() && intersection.size == validIds.size)) {
            emptySet()
        } else {
            intersection
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val selectedAccountsTotalBalance: StateFlow<Double> = combine(
        accountsWithBalance,
        selectedBalanceAccountIds
    ) { accounts, selectedIds ->
        if (selectedIds.isEmpty()) {
            accounts.sumOf { it.currentBalance }
        } else {
            accounts.filter { it.account.id in selectedIds }.sumOf { it.currentBalance }
        }
    }.stateIn(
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

    val pendingReasonTransactions: StateFlow<List<TransactionWithAccount>> = repository.pendingReasonTransactions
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
        val p2pOnly: Boolean,
        val needsReasonOnly: Boolean
    )

    private data class CompleteTransactionFilter(
        val query: String,
        val type: TransactionType?,
        val category: String?,
        val contact: String,
        val minAmount: Double?,
        val maxAmount: Double?,
        val p2pOnly: Boolean,
        val needsReasonOnly: Boolean
    )

    // Filtered transactions for the current screen context
    val filteredTransactions: StateFlow<List<TransactionWithAccount>> = combine(
        allTransactions,
        _selectedAccountId,
        combine(
            combine(_searchQuery, _typeFilter, _categoryFilter) { q, t, c -> Triple(q, t, c) },
            combine(
                combine(_contactFilter, _minAmountFilter, _maxAmountFilter) { contact, minA, maxA ->
                    Triple(contact, minA, maxA)
                },
                combine(_isP2pOnlyFilter, _isNeedsReasonOnlyFilter) { p2p, needsReason ->
                    Pair(p2p, needsReason)
                }
            ) { (contact, minA, maxA), (p2p, needsReason) ->
                AdvancedFilterDetail(contact, minA, maxA, p2p, needsReason)
            }
        ) { (q, t, c), adv ->
            CompleteTransactionFilter(q, t, c, adv.contact, adv.minAmount, adv.maxAmount, adv.p2pOnly, adv.needsReasonOnly)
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

            val matchesNeedsReason = !filter.needsReasonOnly || txn.needsReason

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

            matchesAccount && matchesType && matchesCategory && matchesP2pOnly && matchesNeedsReason && matchesContact && matchesMinAmount && matchesMaxAmount && matchesQuery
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

    init {
        if (!onboardingPreferences.hasCleanSlateInitialized) {
            onboardingPreferences.hasCleanSlateInitialized = true
        }

        if (!onboardingPreferences.hasCompletedInitialLoginPrompt && cloudSyncManager.currentUser.value == null) {
            _availableGoogleAccounts.value = cloudSyncManager.getDeviceGoogleAccounts()
        }

        loadLocalBackups()
    }

    // Navigation actions
    fun navigateTo(destination: NavDestination) {
        val current = _currentScreen.value
        if (destination == current) return

        navigationBackStack.add(current)
        if (destination != NavDestination.ACCOUNT_DETAIL) {
            _selectedAccountId.value = null
        }
        _currentScreen.value = destination
    }

    fun openAccountDetails(accountId: Long) {
        if (_currentScreen.value != NavDestination.ACCOUNT_DETAIL) {
            navigationBackStack.add(_currentScreen.value)
        }
        _selectedAccountId.value = accountId
        _currentScreen.value = NavDestination.ACCOUNT_DETAIL
    }

    fun canNavigateBack(): Boolean =
        navigationBackStack.isNotEmpty() || _currentScreen.value == NavDestination.ACCOUNT_DETAIL

    fun navigateBack() {
        val previousScreen = navigationBackStack.removeLastOrNull()
        if (previousScreen != null) {
            if (previousScreen != NavDestination.ACCOUNT_DETAIL) {
                _selectedAccountId.value = null
            }
            _currentScreen.value = previousScreen
        } else if (_currentScreen.value == NavDestination.ACCOUNT_DETAIL) {
            _selectedAccountId.value = null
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

    // Dashboard Selected Bank Accounts Total Balance Controls
    fun toggleDashboardBalanceAccount(accountId: Long) {
        val allIds = accountsWithBalance.value.map { it.account.id }.toSet()
        if (accountId !in allIds) return
        val current = _selectedBalanceAccountIds.value.intersect(allIds)
        val next = when {
            current.isEmpty() -> {
                if (allIds.size <= 1) emptySet() else setOf(accountId)
            }
            accountId in current -> {
                current - accountId
            }
            else -> {
                val updated = current + accountId
                if (updated.size >= allIds.size) emptySet() else updated
            }
        }
        dashboardPreferences.selectedBalanceAccountIds = next
        _selectedBalanceAccountIds.value = next
    }

    fun setDashboardBalanceAccounts(selectedIds: Set<Long>) {
        val allIds = accountsWithBalance.value.map { it.account.id }.toSet()
        val valid = selectedIds.intersect(allIds)
        val normalized = if (valid.isEmpty() || valid.size >= allIds.size) emptySet() else valid
        dashboardPreferences.selectedBalanceAccountIds = normalized
        _selectedBalanceAccountIds.value = normalized
    }

    fun selectAllDashboardBalanceAccounts() {
        dashboardPreferences.selectedBalanceAccountIds = emptySet()
        _selectedBalanceAccountIds.value = emptySet()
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

    fun setNeedsReasonOnlyFilter(needsReasonOnly: Boolean) {
        _isNeedsReasonOnlyFilter.value = needsReasonOnly
    }

    fun openPendingReasonTransactions() {
        clearAllFilters()
        _isNeedsReasonOnlyFilter.value = true
        navigateTo(NavDestination.ALL_TRANSACTIONS)
    }

    fun clearAllFilters() {
        _searchQuery.value = ""
        _typeFilter.value = null
        _categoryFilter.value = null
        _contactFilter.value = ""
        _minAmountFilter.value = null
        _maxAmountFilter.value = null
        _isP2pOnlyFilter.value = false
        _isNeedsReasonOnlyFilter.value = false
    }

    fun clearFilters() {
        clearAllFilters()
    }

    // Transaction CRUD & On-Hold Draft Persistence
    fun openAddTransaction(defaultAccountId: Long? = null) {
        if (defaultAccountId != null) {
            _selectedAccountId.value = defaultAccountId
        }
        val existingDraft = _transactionDraft.value
        if (existingDraft != null && existingDraft.editingTransactionId == null && existingDraft.hasUserContent()) {
            // Resume existing held/in-progress new transaction draft
            _editingTransaction.value = null
            val resumed = existingDraft.copy(
                isSheetOpen = true,
                isOnHold = true,
                selectedAccountId = if (existingDraft.selectedAccountId > 0L) existingDraft.selectedAccountId else (defaultAccountId ?: 0L)
            )
            _transactionDraft.value = resumed
            transactionDraftPrefs.saveDraft(resumed)
        } else {
            _editingTransaction.value = null
            val defaultAcc = defaultAccountId
                ?: _selectedAccountId.value
                ?: accountsWithBalance.value.firstOrNull()?.account?.id
                ?: 0L
            val defaultToAcc = accountsWithBalance.value.firstOrNull { it.account.id != defaultAcc }?.account?.id
                ?: accountsWithBalance.value.getOrNull(1)?.account?.id
                ?: defaultAcc
            val freshDraft = TransactionDraft(
                isSheetOpen = true,
                isOnHold = false,
                editingTransactionId = null,
                selectedAccountId = defaultAcc,
                selectedToAccountId = defaultToAcc
            )
            _transactionDraft.value = freshDraft
            transactionDraftPrefs.saveDraft(freshDraft)
        }
        _isTransactionSheetOpen.value = true
    }

    fun openEditTransaction(transaction: Transaction) {
        _editingTransaction.value = transaction
        val existingDraft = _transactionDraft.value
        val nextDraft = if (existingDraft != null && existingDraft.editingTransactionId == transaction.id) {
            existingDraft.copy(isSheetOpen = true, isOnHold = true)
        } else {
            TransactionDraft.fromTransaction(transaction)
        }
        _transactionDraft.value = nextDraft
        transactionDraftPrefs.saveDraft(nextDraft)
        _isTransactionSheetOpen.value = true
    }

    fun updateTransactionDraft(draft: TransactionDraft) {
        val updated = draft.copy(
            isSheetOpen = _isTransactionSheetOpen.value,
            isOnHold = draft.isOnHold || draft.hasUserContent()
        )
        _transactionDraft.value = updated
        transactionDraftPrefs.saveDraft(updated)
    }

    fun holdTransactionSheet() {
        val currentDraft = _transactionDraft.value
        if (currentDraft != null) {
            val held = currentDraft.copy(isSheetOpen = false, isOnHold = true)
            _transactionDraft.value = held
            transactionDraftPrefs.saveDraft(held)
        }
        _isTransactionSheetOpen.value = false
    }

    fun resumeHeldTransaction() {
        val currentDraft = _transactionDraft.value ?: return
        val editId = currentDraft.editingTransactionId
        if (editId != null && _editingTransaction.value?.id != editId) {
            _editingTransaction.value = allTransactions.value.find { it.transaction.id == editId }?.transaction
        }
        val resumed = currentDraft.copy(isSheetOpen = true, isOnHold = true)
        _transactionDraft.value = resumed
        transactionDraftPrefs.saveDraft(resumed)
        _isTransactionSheetOpen.value = true
    }

    fun discardTransactionDraft() {
        _isTransactionSheetOpen.value = false
        _editingTransaction.value = null
        _transactionDraft.value = null
        transactionDraftPrefs.clearDraft()
    }

    fun closeTransactionSheet() {
        discardTransactionDraft()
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
            val trimmedNote = note.trim()
            val existingNeedsReason = if (id != 0L) {
                repository.getTransactionById(id)?.needsReason == true
            } else {
                false
            }
            val stillNeedsReason = existingNeedsReason && trimmedNote.isBlank()
            val txn = Transaction(
                id = id,
                accountId = accountId,
                amount = amount,
                type = type,
                category = category,
                note = trimmedNote,
                timestamp = timestamp,
                paymentApp = paymentApp,
                receiptImageUri = receiptImageUri,
                receiverContact = receiverContact.trim(),
                needsReason = stillNeedsReason
            )
            if (id == 0L) {
                repository.insertTransaction(txn)
            } else {
                repository.updateTransaction(txn)
                if (!stillNeedsReason) {
                    UpiNotificationHelper.cancelNotificationForTransaction(getApplication(), id)
                }
            }
            discardTransactionDraft()
            // Auto-sync on transaction creation/update if enabled
            triggerAutoCloudSync()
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
            discardTransactionDraft()
            triggerAutoCloudSync()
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
            triggerAutoCloudSync()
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
            // Auto-sync on transaction/account deletion if enabled
            triggerAutoCloudSync()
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

    fun beginExternalAuthFlow() {
        suppressNextAppLock = true
    }

    fun endExternalAuthFlow() {
        suppressNextAppLock = false
        securityPrefs.recordActivity()
    }

    fun onAppForegrounded() {
        refreshUpiIntegrationStatus()
        val persistedDraft = transactionDraftPrefs.loadDraft()
        if (persistedDraft != null && _transactionDraft.value == null) {
            _transactionDraft.value = persistedDraft
            if (persistedDraft.isSheetOpen) {
                _isTransactionSheetOpen.value = true
            }
        }
        if (suppressNextAppLock) {
            securityPrefs.recordActivity()
        } else if (_isAppLockEnabled.value && securityPrefs.shouldLockNow()) {
            _isAppLocked.value = true
        }
    }

    fun onAppBackgrounded() {
        securityPrefs.recordActivity()
        val currentDraft = _transactionDraft.value
        if (currentDraft != null && (_isTransactionSheetOpen.value || currentDraft.hasUserContent())) {
            val heldDraft = currentDraft.copy(
                isSheetOpen = _isTransactionSheetOpen.value,
                isOnHold = true
            )
            _transactionDraft.value = heldDraft
            transactionDraftPrefs.saveDraft(heldDraft)
        }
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
                triggerAutoCloudSync()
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
                triggerAutoCloudSync()
            }
        }
    }

    // Google Cloud Sync Operations
    fun openCloudSyncDialog() {
        _cloudActionNotice.value = null
        _isCloudSyncDialogOpen.value = true
    }

    fun closeCloudSyncDialog() {
        _cloudActionNotice.value = null
        _isCloudSyncDialogOpen.value = false
    }

    fun clearCloudActionNotice() {
        _cloudActionNotice.value = null
    }

    fun openGoogleAccountChooser() {
        _googleSignInError.value = null
        _availableGoogleAccounts.value = cloudSyncManager.getDeviceGoogleAccounts()
        _isAccountChooserOpen.value = true
    }

    fun closeGoogleAccountChooser() {
        _isAccountChooserOpen.value = false
    }

    fun clearGoogleSignInError() {
        _googleSignInError.value = null
    }

    fun skipFirstTimeLogin() {
        onboardingPreferences.hasCompletedInitialLoginPrompt = true
        _isFirstTimeLoginPromptOpen.value = false
        _googleSignInError.value = null
    }

    fun completeFirstTimeLogin(email: String, displayName: String? = null, activity: Activity? = null) {
        onboardingPreferences.hasCompletedInitialLoginPrompt = true
        _isFirstTimeLoginPromptOpen.value = false
        selectGoogleAccount(email, displayName, activity)
    }

    fun selectGoogleAccount(email: String, displayName: String? = null, activity: Activity? = null) {
        viewModelScope.launch {
            _googleSignInError.value = null
            cloudSyncManager.signInWithSelectedAccount(email, displayName)
            closeGoogleAccountChooser()
            onGoogleUserAuthenticated(email, activity)
        }
    }

    private suspend fun onGoogleUserAuthenticated(email: String, activity: Activity? = null) {
        val isLocalDbEmpty = repository.allAccountsOnce().isEmpty() && repository.allTransactionsOnce().isEmpty()
        if (isLocalDbEmpty) {
            restoreCloudBackupInternal(
                email = email,
                activity = activity,
                preauthorizedAccessToken = null,
                notifyWhenNotFound = false
            )
        } else if (cloudSyncManager.isAutoSyncEnabled.value) {
            triggerCloudSyncInternal(
                isManual = false,
                activity = activity,
                preauthorizedAccessToken = null,
                allowInteractiveConsent = activity != null
            )
        }
    }

    fun getSystemAccountPickerIntent(): android.content.Intent {
        return cloudSyncManager.createSystemAccountPickerIntent()
    }

    fun signInWithGoogle(
        activity: android.app.Activity?,
        onLaunchSystemPickerFallback: () -> Unit = { openGoogleAccountChooser() }
    ) {
        _googleSignInError.value = null
        if (activity != null && cloudSyncManager.hasConfiguredWebClientId()) {
            viewModelScope.launch {
                _isGoogleSigningIn.value = true
                val result = cloudSyncManager.signInWithGoogle(activity)
                _isGoogleSigningIn.value = false
                result.onSuccess { user ->
                    onboardingPreferences.hasCompletedInitialLoginPrompt = true
                    _isFirstTimeLoginPromptOpen.value = false
                    closeGoogleAccountChooser()
                    onGoogleUserAuthenticated(user.email, activity)
                }.onFailure { err ->
                    if (err is androidx.credentials.exceptions.GetCredentialCancellationException) {
                        _googleSignInError.value = null
                    } else {
                        onLaunchSystemPickerFallback()
                    }
                }
            }
        } else {
            onLaunchSystemPickerFallback()
        }
    }

    fun signOutGoogle() {
        viewModelScope.launch {
            pendingDriveAction = null
            _pendingDriveConsentRequest.value = null
            _cloudActionNotice.value = null
            cloudSyncManager.signOut()
        }
    }

    fun toggleAutoSync(enabled: Boolean) {
        cloudSyncManager.setAutoSyncEnabled(enabled)
    }

    fun consumePendingDrivePermissionIntent() {
        _pendingDriveConsentRequest.value = null
    }

    private fun emitDriveConsentRequest(
        action: PendingDriveAction,
        pendingIntent: PendingIntent?,
        fallbackIntent: Intent?
    ) {
        pendingDriveAction = action
        _pendingDriveConsentRequest.value = PendingDriveConsentRequest(
            id = nextConsentRequestId++,
            pendingIntent = pendingIntent,
            fallbackIntent = fallbackIntent
        )
    }

    fun onDrivePermissionLaunchFailed(activity: Activity?, error: Throwable) {
        endExternalAuthFlow()
        val action = pendingDriveAction
        pendingDriveAction = null
        _pendingDriveConsentRequest.value = null

        viewModelScope.launch {
            val email = cloudSyncManager.currentUser.value?.email
            when (val fallback = cloudSyncManager.authorizeViaGoogleAuthUtil(email)) {
                is com.example.util.DriveAuthResult.Authorized -> {
                    completeAuthorizedDriveAction(action, activity, fallback.accessToken)
                }
                is com.example.util.DriveAuthResult.ResolutionRequired -> {
                    if (fallback.fallbackIntent != null && action != null) {
                        emitDriveConsentRequest(
                            action = action,
                            pendingIntent = null,
                            fallbackIntent = fallback.fallbackIntent
                        )
                    } else {
                        val msg = error.localizedMessage ?: "Could not open Google Drive permission dialog."
                        cloudSyncManager.reportSyncError(msg)
                        _cloudActionNotice.value = msg
                        _smsSyncSuccessMessage.value = msg
                    }
                }
                is com.example.util.DriveAuthResult.Error -> {
                    cloudSyncManager.reportSyncError(fallback.message)
                    _cloudActionNotice.value = fallback.message
                    _smsSyncSuccessMessage.value = fallback.message
                }
            }
        }
    }

    fun onDrivePermissionResult(activity: Activity?, resultCode: Int, data: Intent?) {
        endExternalAuthFlow()
        val action = pendingDriveAction
        pendingDriveAction = null
        _pendingDriveConsentRequest.value = null

        viewModelScope.launch {
            when (val authResult = cloudSyncManager.extractDriveAuthResultFromIntent(activity, resultCode, data)) {
                is DriveIntentAuthResult.Denied -> {
                    cloudSyncManager.reportSyncError(authResult.message)
                    _cloudActionNotice.value = authResult.message
                    _smsSyncSuccessMessage.value = authResult.message
                }
                is DriveIntentAuthResult.Authorized -> {
                    completeAuthorizedDriveAction(action, activity, authResult.accessToken)
                }
            }
        }
    }

    fun onDriveFallbackPermissionResult(activity: Activity?, resultCode: Int) {
        endExternalAuthFlow()
        val action = pendingDriveAction
        pendingDriveAction = null
        _pendingDriveConsentRequest.value = null

        viewModelScope.launch {
            val email = cloudSyncManager.currentUser.value?.email
            when (val authResult = cloudSyncManager.extractDriveAuthResultFromFallbackIntent(email, resultCode)) {
                is DriveIntentAuthResult.Denied -> {
                    cloudSyncManager.reportSyncError(authResult.message)
                    _cloudActionNotice.value = authResult.message
                    _smsSyncSuccessMessage.value = authResult.message
                }
                is DriveIntentAuthResult.Authorized -> {
                    completeAuthorizedDriveAction(action, activity, authResult.accessToken)
                }
            }
        }
    }

    private suspend fun completeAuthorizedDriveAction(
        action: PendingDriveAction?,
        activity: Activity?,
        accessToken: String
    ) {
        when (action) {
            PendingDriveAction.BACKUP -> triggerCloudSyncInternal(
                isManual = true,
                activity = activity,
                preauthorizedAccessToken = accessToken
            )
            PendingDriveAction.RESTORE -> {
                val email = cloudSyncManager.currentUser.value?.email
                if (!email.isNullOrBlank()) {
                    restoreCloudBackupInternal(
                        email = email,
                        activity = activity,
                        preauthorizedAccessToken = accessToken,
                        notifyWhenNotFound = true
                    )
                }
            }
            PendingDriveAction.AUTHORIZE_ONLY -> {
                val accounts = repository.allAccountsOnce()
                val txns = repository.allTransactionsOnce()
                if (accounts.isNotEmpty() || txns.isNotEmpty()) {
                    triggerCloudSyncInternal(
                        isManual = true,
                        activity = activity,
                        preauthorizedAccessToken = accessToken
                    )
                } else {
                    val msg = "Google Drive permission granted! Add an account or tap Restore to recover a backup."
                    _cloudActionNotice.value = msg
                    _smsSyncSuccessMessage.value = msg
                }
            }
            null -> Unit
        }
    }

    fun authorizeGoogleDriveAccess(activity: Activity? = null) {
        viewModelScope.launch {
            val email = cloudSyncManager.currentUser.value?.email
            if (email.isNullOrBlank()) {
                val msg = "Please sign in with Google to grant Google Drive permission."
                _cloudActionNotice.value = msg
                _smsSyncSuccessMessage.value = msg
                openCloudSyncDialog()
                return@launch
            }
            when (val auth = cloudSyncManager.authorizeGoogleDrive(email, activity)) {
                is com.example.util.DriveAuthResult.Authorized -> {
                    completeAuthorizedDriveAction(PendingDriveAction.AUTHORIZE_ONLY, activity, auth.accessToken)
                }
                is com.example.util.DriveAuthResult.ResolutionRequired -> {
                    emitDriveConsentRequest(
                        action = PendingDriveAction.AUTHORIZE_ONLY,
                        pendingIntent = auth.pendingIntent,
                        fallbackIntent = auth.fallbackIntent
                    )
                }
                is com.example.util.DriveAuthResult.Error -> {
                    cloudSyncManager.reportSyncError(auth.message)
                    _cloudActionNotice.value = auth.message
                    _smsSyncSuccessMessage.value = auth.message
                }
            }
        }
    }

    private fun triggerAutoCloudSync() {
        if (!cloudSyncManager.isAutoSyncEnabled.value || cloudSyncManager.currentUser.value == null) {
            return
        }
        viewModelScope.launch {
            triggerCloudSyncInternal(
                isManual = false,
                activity = null,
                preauthorizedAccessToken = null
            )
        }
    }

    fun triggerCloudSync(
        activity: Activity? = null,
        preauthorizedAccessToken: String? = null
    ) {
        _cloudActionNotice.value = null
        viewModelScope.launch {
            triggerCloudSyncInternal(
                isManual = true,
                activity = activity,
                preauthorizedAccessToken = preauthorizedAccessToken
            )
        }
    }

    private suspend fun triggerCloudSyncInternal(
        isManual: Boolean,
        activity: Activity?,
        preauthorizedAccessToken: String?,
        allowInteractiveConsent: Boolean = isManual
    ) {
        val user = cloudSyncManager.currentUser.value
        if (user == null) {
            if (isManual) {
                val msg = "Please sign in with Google to back up to Google Drive."
                _cloudActionNotice.value = msg
                _smsSyncSuccessMessage.value = msg
                openCloudSyncDialog()
            }
            return
        }

        val accounts = repository.allAccountsOnce()
        val txns = repository.allTransactionsOnce()
        // Guard: Never overwrite an existing cloud backup with an empty database
        if (accounts.isEmpty() && txns.isEmpty()) {
            if (isManual) {
                val msg = "No accounts or transactions to back up yet. Add an account first, or tap Restore."
                _cloudActionNotice.value = msg
                _smsSyncSuccessMessage.value = msg
            }
            return
        }

        val payload = LocalBackupManager.buildBackupJsonPayload(accounts, txns)
        when (
            val result = cloudSyncManager.performCloudSync(
                accountsCount = accounts.size,
                transactionsCount = txns.size,
                payloadJson = payload,
                userEmail = user.email,
                activity = activity,
                preauthorizedAccessToken = preauthorizedAccessToken,
                allowInteractiveConsent = allowInteractiveConsent
            )
        ) {
            is CloudBackupActionResult.Success -> {
                if (isManual) {
                    val msg =
                        "Backed up ${result.accountsCount} accounts & ${result.transactionsCount} transactions to Google Drive!"
                    _cloudActionNotice.value = msg
                    _smsSyncSuccessMessage.value = msg
                }
            }
            is CloudBackupActionResult.NeedsDrivePermission -> {
                emitDriveConsentRequest(
                    action = PendingDriveAction.BACKUP,
                    pendingIntent = result.pendingIntent,
                    fallbackIntent = result.fallbackIntent
                )
            }
            is CloudBackupActionResult.Error -> {
                if (isManual) {
                    _cloudActionNotice.value = result.message
                    _smsSyncSuccessMessage.value = result.message
                }
            }
        }
    }

    fun restoreCloudBackup(
        activity: Activity? = null,
        preauthorizedAccessToken: String? = null
    ) {
        _cloudActionNotice.value = null
        viewModelScope.launch {
            val email = cloudSyncManager.currentUser.value?.email
            if (email.isNullOrBlank()) {
                val msg = "Please sign in with Google to restore from Google Drive."
                _cloudActionNotice.value = msg
                _smsSyncSuccessMessage.value = msg
                openCloudSyncDialog()
                return@launch
            }
            restoreCloudBackupInternal(
                email = email,
                activity = activity,
                preauthorizedAccessToken = preauthorizedAccessToken,
                notifyWhenNotFound = true
            )
        }
    }

    private suspend fun restoreCloudBackupInternal(
        email: String,
        activity: Activity?,
        preauthorizedAccessToken: String?,
        notifyWhenNotFound: Boolean
    ) {
        _isCloudRestoreInProgress.value = true
        try {
            when (
                val fetchResult = cloudSyncManager.fetchCloudBackup(
                    email = email,
                    activity = activity,
                    preauthorizedAccessToken = preauthorizedAccessToken
                )
            ) {
                is CloudRestoreActionResult.NeedsDrivePermission -> {
                    emitDriveConsentRequest(
                        action = PendingDriveAction.RESTORE,
                        pendingIntent = fetchResult.pendingIntent,
                        fallbackIntent = fetchResult.fallbackIntent
                    )
                }
                is CloudRestoreActionResult.NotFound -> {
                    if (notifyWhenNotFound) {
                        val msg = "No cloud backup found in Google Drive for $email."
                        _cloudActionNotice.value = msg
                        _smsSyncSuccessMessage.value = msg
                    }
                }
                is CloudRestoreActionResult.Error -> {
                    if (notifyWhenNotFound) {
                        _cloudActionNotice.value = fetchResult.message
                        _smsSyncSuccessMessage.value = fetchResult.message
                    }
                }
                is CloudRestoreActionResult.Success -> {
                    val restoreResult = LocalBackupManager.restoreFromJsonString(
                        jsonText = fetchResult.payloadJson,
                        repository = repository
                    )
                    _cloudActionNotice.value = restoreResult.message
                    _smsSyncSuccessMessage.value = restoreResult.message
                }
            }
        } finally {
            _isCloudRestoreInProgress.value = false
        }
    }

    // Local Storage Backup & Restore Operations
    fun loadLocalBackups() {
        viewModelScope.launch {
            try {
                val backups = LocalBackupManager.listLocalBackups(getApplication())
                _localBackups.value = backups
            } catch (e: Exception) {
                android.util.Log.e("ExpenseViewModel", "Error loading local backups", e)
            }
        }
    }

    fun exportLocalBackup(onFinished: ((BackupExportResult) -> Unit)? = null) {
        viewModelScope.launch {
            _isBackupInProgress.value = true
            try {
                val accounts = repository.allAccountsOnce()
                val transactions = repository.allTransactionsOnce()
                val result = LocalBackupManager.createLocalBackup(getApplication(), accounts, transactions)
                _lastBackupResult.value = result
                loadLocalBackups()
                if (result.success) {
                    _smsSyncSuccessMessage.value = "Backup saved to: ${result.absolutePath}"
                } else {
                    _smsSyncSuccessMessage.value = result.message
                }
                onFinished?.invoke(result)
            } catch (e: Exception) {
                val errResult = BackupExportResult(
                    success = false,
                    file = null,
                    absolutePath = "",
                    accountsCount = 0,
                    transactionsCount = 0,
                    message = "Export error: ${e.localizedMessage ?: "Unknown error"}"
                )
                _lastBackupResult.value = errResult
                _smsSyncSuccessMessage.value = errResult.message
                onFinished?.invoke(errResult)
            } finally {
                _isBackupInProgress.value = false
            }
        }
    }

    fun restoreLocalBackup(file: File, onFinished: ((BackupRestoreResult) -> Unit)? = null) {
        viewModelScope.launch {
            _isRestoreInProgress.value = true
            try {
                val result = LocalBackupManager.restoreFromFile(file, repository)
                _smsSyncSuccessMessage.value = result.message
                loadLocalBackups()
                onFinished?.invoke(result)
            } catch (e: Exception) {
                val errResult = BackupRestoreResult(
                    success = false,
                    accountsRestored = 0,
                    transactionsRestored = 0,
                    message = "Restore failed: ${e.localizedMessage ?: "Unknown error"}"
                )
                _smsSyncSuccessMessage.value = errResult.message
                onFinished?.invoke(errResult)
            } finally {
                _isRestoreInProgress.value = false
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri, onFinished: ((BackupRestoreResult) -> Unit)? = null) {
        viewModelScope.launch {
            _isRestoreInProgress.value = true
            try {
                val result = LocalBackupManager.restoreFromUri(getApplication(), uri, repository)
                _smsSyncSuccessMessage.value = result.message
                loadLocalBackups()
                onFinished?.invoke(result)
            } catch (e: Exception) {
                val errResult = BackupRestoreResult(
                    success = false,
                    accountsRestored = 0,
                    transactionsRestored = 0,
                    message = "Restore failed: ${e.localizedMessage ?: "Unknown error"}"
                )
                _smsSyncSuccessMessage.value = errResult.message
                onFinished?.invoke(errResult)
            } finally {
                _isRestoreInProgress.value = false
            }
        }
    }

    fun dismissBackupResult() {
        _lastBackupResult.value = null
    }

    // UPI App Integration Controls
    fun refreshUpiIntegrationStatus() {
        val app = getApplication<Application>()
        _isNotificationListenerEnabled.value = UpiNotificationHelper.isNotificationListenerEnabled(app)
        _hasPostNotificationsPermission.value = UpiNotificationHelper.hasPostNotificationsPermission(app)
    }

    fun openUpiIntegrationDialog() {
        refreshUpiIntegrationStatus()
        _isUpiIntegrationDialogOpen.value = true
    }

    fun closeUpiIntegrationDialog() {
        _isUpiIntegrationDialogOpen.value = false
    }

    fun setUpiAutoTrackEnabled(enabled: Boolean) {
        upiTrackingPrefs.isUpiAutoTrackEnabled = enabled
        _isUpiAutoTrackEnabled.value = enabled
    }

    fun setDefaultUpiAccountId(accountId: Long) {
        upiTrackingPrefs.defaultUpiAccountId = accountId
        _defaultUpiAccountId.value = accountId
    }

    fun toggleUpiAppPackage(packageName: String, enabled: Boolean) {
        upiTrackingPrefs.setPackageEnabled(packageName, enabled)
        _disabledUpiPackages.value = upiTrackingPrefs.disabledPackages
    }

    fun openTransactionForReasonById(transactionId: Long) {
        if (transactionId <= 0L) return
        viewModelScope.launch {
            val txn = repository.getTransactionById(transactionId)
            if (txn != null) {
                UpiNotificationHelper.cancelNotificationForTransaction(getApplication(), transactionId)
                openEditTransaction(txn)
            }
        }
    }
}
