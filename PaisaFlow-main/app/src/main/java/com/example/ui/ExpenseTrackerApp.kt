package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.AddEditAccountDialog
import com.example.ui.components.AddEditTransactionSheet
import com.example.ui.components.BankSmsImportDialog
import com.example.ui.components.CloudSyncDialog
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.FirstTimeGoogleLoginDialog
import com.example.ui.components.GoogleAccountChooserDialog
import com.example.ui.components.QrScannerSheet
import com.example.ui.components.SecuritySettingsDialog
import com.example.ui.components.SignInPageDialog
import com.example.ui.components.UpiIntegrationDialog
import com.example.ui.screens.AccountDetailScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.ExpenseTrackerTheme
import com.example.ui.viewmodel.ExpenseViewModel
import com.example.ui.viewmodel.NavDestination
import com.example.util.BiometricAuthManager

@Composable
fun ExpenseTrackerApp(
    viewModel: ExpenseViewModel = viewModel(),
    pendingOpenReasonTxnId: Long? = null,
    onConsumedOpenReasonTxn: () -> Unit = {}
) {
    val darkThemePref by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val selectedThemeId by viewModel.selectedThemeId.collectAsStateWithLifecycle()
    val isSystemDark = isSystemInDarkTheme()
    val useDarkTheme = darkThemePref ?: isSystemDark

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Extract FragmentActivity from context hierarchy for BiometricPrompt
    val activity = remember(context) {
        var ctx = context
        while (ctx is android.content.ContextWrapper) {
            if (ctx is FragmentActivity) break
            ctx = ctx.baseContext
        }
        ctx as? FragmentActivity
    }

    // App Lock State
    val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
    val isAppLockEnabled by viewModel.isAppLockEnabled.collectAsStateWithLifecycle()
    val lockTimeoutMinutes by viewModel.lockTimeoutMinutes.collectAsStateWithLifecycle()
    val isSecurityDialogOpen by viewModel.isSecurityDialogOpen.collectAsStateWithLifecycle()
    val biometricCapability by viewModel.biometricCapability.collectAsStateWithLifecycle()
    val authErrorMessage by viewModel.authErrorMessage.collectAsStateWithLifecycle()

    // Activity lifecycle listener for auto-locking on background/foreground
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    viewModel.onAppForegrounded()
                    viewModel.checkAndRefreshCapability()
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Biometric Unlock Trigger Helper
    val triggerBiometricUnlock = {
        if (activity != null) {
            BiometricAuthManager.promptBiometricUnlock(
                activity = activity,
                title = "Unlock Paisa Flow",
                subtitle = "Verify with Biometrics or Device PIN",
                onSuccess = {
                    viewModel.unlockApp()
                },
                onError = { errorMsg ->
                    viewModel.setAuthErrorMessage(errorMsg)
                },
                onCancel = {
                    // User dismissed prompt
                }
            )
        } else {
            // Simulator or test environment fallback
            viewModel.unlockApp()
        }
    }

    // Auto-prompt on launch / lock if enabled
    LaunchedEffect(isAppLocked) {
        if (isAppLocked && isAppLockEnabled && activity != null) {
            triggerBiometricUnlock()
        }
    }

    val isFirstTimeLoginPromptOpen by viewModel.isFirstTimeLoginPromptOpen.collectAsStateWithLifecycle()
    val pendingDriveConsentRequest by viewModel.pendingDriveConsentRequest.collectAsStateWithLifecycle()

    // Register external ActivityResultLaunchers above the AppLock gate so they stay active
    // even if the device briefly backgrounds during Google Account / Drive consent screens.
    val systemAccountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.endExternalAuthFlow()
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val email = result.data?.getStringExtra(android.accounts.AccountManager.KEY_ACCOUNT_NAME)
            if (!email.isNullOrBlank()) {
                if (isFirstTimeLoginPromptOpen) {
                    viewModel.completeFirstTimeLogin(email, null, activity)
                } else {
                    viewModel.selectGoogleAccount(email, null, activity)
                }
            }
        }
    }

    val drivePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onDrivePermissionResult(activity, result.resultCode, result.data)
    }

    val driveConsentIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onDriveFallbackPermissionResult(activity, result.resultCode)
    }

    LaunchedEffect(pendingDriveConsentRequest?.id) {
        val request = pendingDriveConsentRequest ?: return@LaunchedEffect
        viewModel.beginExternalAuthFlow()
        try {
            when {
                request.pendingIntent != null -> {
                    drivePermissionLauncher.launch(
                        IntentSenderRequest.Builder(request.pendingIntent.intentSender).build()
                    )
                    viewModel.consumePendingDrivePermissionIntent()
                }
                request.fallbackIntent != null -> {
                    driveConsentIntentLauncher.launch(request.fallbackIntent)
                    viewModel.consumePendingDrivePermissionIntent()
                }
                else -> {
                    viewModel.consumePendingDrivePermissionIntent()
                    viewModel.onDrivePermissionResult(activity, android.app.Activity.RESULT_CANCELED, null)
                }
            }
        } catch (e: Exception) {
            viewModel.consumePendingDrivePermissionIntent()
            viewModel.onDrivePermissionLaunchFailed(activity, e)
        }
    }

    ExpenseTrackerTheme(
        darkTheme = useDarkTheme,
        themeId = selectedThemeId
    ) {
        // If the app is locked, render the full-screen AppLockScreen
        if (isAppLocked) {
            AppLockScreen(
                biometricCapability = biometricCapability,
                errorMessage = authErrorMessage,
                onUnlockClick = { triggerBiometricUnlock() },
                onManualFallbackUnlock = { viewModel.unlockApp() },
                onClearError = { viewModel.setAuthErrorMessage(null) }
            )
            return@ExpenseTrackerTheme
        }

        val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
        val accountsWithBal by viewModel.accountsWithBalance.collectAsStateWithLifecycle()
        val totalBalance by viewModel.totalBalance.collectAsStateWithLifecycle()
        val selectedBalanceAccountIds by viewModel.selectedBalanceAccountIds.collectAsStateWithLifecycle()
        val selectedAccountsTotalBalance by viewModel.selectedAccountsTotalBalance.collectAsStateWithLifecycle()
        val allTransactions by viewModel.allTransactions.collectAsStateWithLifecycle()
        val filteredTransactions by viewModel.filteredTransactions.collectAsStateWithLifecycle()
        val selectedAccountWithBal by viewModel.selectedAccountWithBalance.collectAsStateWithLifecycle()
        val monthlyReport by viewModel.monthlyAnalytics.collectAsStateWithLifecycle()
        val comprehensiveReport by viewModel.comprehensiveAnalytics.collectAsStateWithLifecycle()
        val analyticsTimeframe by viewModel.analyticsTimeframe.collectAsStateWithLifecycle()
        val selectedDayEpoch by viewModel.selectedDayEpoch.collectAsStateWithLifecycle()
        val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
        val customStartDate by viewModel.customStartDate.collectAsStateWithLifecycle()
        val customEndDate by viewModel.customEndDate.collectAsStateWithLifecycle()

        val isTransactionSheetOpen by viewModel.isTransactionSheetOpen.collectAsStateWithLifecycle()
        val editingTransaction by viewModel.editingTransaction.collectAsStateWithLifecycle()
        val transactionDraft by viewModel.transactionDraft.collectAsStateWithLifecycle()
        val isAccountDialogOpen by viewModel.isAccountDialogOpen.collectAsStateWithLifecycle()
        val editingAccount by viewModel.editingAccount.collectAsStateWithLifecycle()
        val deleteTarget by viewModel.deleteTarget.collectAsStateWithLifecycle()

        val googleUser by viewModel.googleUser.collectAsStateWithLifecycle()
        val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
        val isCloudSyncDialogOpen by viewModel.isCloudSyncDialogOpen.collectAsStateWithLifecycle()
        val isAutoSyncEnabled by viewModel.isAutoSyncEnabled.collectAsStateWithLifecycle()
        val isAccountChooserOpen by viewModel.isAccountChooserOpen.collectAsStateWithLifecycle()
        val availableGoogleAccounts by viewModel.availableGoogleAccounts.collectAsStateWithLifecycle()
        val isGoogleSigningIn by viewModel.isGoogleSigningIn.collectAsStateWithLifecycle()
        val googleSignInError by viewModel.googleSignInError.collectAsStateWithLifecycle()
        val isCloudRestoreInProgress by viewModel.isCloudRestoreInProgress.collectAsStateWithLifecycle()
        val cloudActionNotice by viewModel.cloudActionNotice.collectAsStateWithLifecycle()
        val isQrScannerOpen by viewModel.isQrScannerOpen.collectAsStateWithLifecycle()
        val isSmsImportDialogOpen by viewModel.isSmsImportDialogOpen.collectAsStateWithLifecycle()
        val detectedSmsTransactions by viewModel.detectedSmsTransactions.collectAsStateWithLifecycle()
        val isScanningSms by viewModel.isScanningSms.collectAsStateWithLifecycle()
        val pendingReasonTransactions by viewModel.pendingReasonTransactions.collectAsStateWithLifecycle()
        val isUpiIntegrationDialogOpen by viewModel.isUpiIntegrationDialogOpen.collectAsStateWithLifecycle()
        val isUpiAutoTrackEnabled by viewModel.isUpiAutoTrackEnabled.collectAsStateWithLifecycle()
        val defaultUpiAccountId by viewModel.defaultUpiAccountId.collectAsStateWithLifecycle()
        val disabledUpiPackages by viewModel.disabledUpiPackages.collectAsStateWithLifecycle()
        val isNotificationListenerEnabled by viewModel.isNotificationListenerEnabled.collectAsStateWithLifecycle()
        val hasPostNotificationsPermission by viewModel.hasPostNotificationsPermission.collectAsStateWithLifecycle()

        LaunchedEffect(pendingOpenReasonTxnId, isAppLocked) {
            if (!isAppLocked && pendingOpenReasonTxnId != null && pendingOpenReasonTxnId > 0L) {
                viewModel.openTransactionForReasonById(pendingOpenReasonTxnId)
                onConsumedOpenReasonTxn()
            }
        }

        val launchSystemAccountPickerFallback = {
            try {
                viewModel.beginExternalAuthFlow()
                systemAccountPickerLauncher.launch(viewModel.getSystemAccountPickerIntent())
            } catch (_: Exception) {
                viewModel.endExternalAuthFlow()
                viewModel.openGoogleAccountChooser()
            }
        }

        val launchGoogleAuthFlow = {
            viewModel.signInWithGoogle(activity) {
                launchSystemAccountPickerFallback()
            }
        }

        val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
        val typeFilter by viewModel.typeFilter.collectAsStateWithLifecycle()
        val categoryFilter by viewModel.categoryFilter.collectAsStateWithLifecycle()
        val contactFilter by viewModel.contactFilter.collectAsStateWithLifecycle()
        val minAmountFilter by viewModel.minAmountFilter.collectAsStateWithLifecycle()
        val maxAmountFilter by viewModel.maxAmountFilter.collectAsStateWithLifecycle()
        val isP2pOnlyFilter by viewModel.isP2pOnlyFilter.collectAsStateWithLifecycle()
        val needsReasonOnlyFilter by viewModel.needsReasonOnlyFilter.collectAsStateWithLifecycle()
        val p2pContacts by viewModel.p2pContacts.collectAsStateWithLifecycle()
        val selectedAccountId by viewModel.selectedAccountId.collectAsStateWithLifecycle()
        val smsSyncSuccessMessage by viewModel.smsSyncSuccessMessage.collectAsStateWithLifecycle()
        val localBackups by viewModel.localBackups.collectAsStateWithLifecycle()
        val lastBackupResult by viewModel.lastBackupResult.collectAsStateWithLifecycle()
        val isBackupInProgress by viewModel.isBackupInProgress.collectAsStateWithLifecycle()
        val isRestoreInProgress by viewModel.isRestoreInProgress.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(smsSyncSuccessMessage) {
            smsSyncSuccessMessage?.let { msg ->
                snackbarHostState.showSnackbar(msg)
                viewModel.clearSmsSyncMessage()
            }
        }

        // Handle System Back Button for screen navigation (only when no overlay/sheet is open)
        val hasActiveOverlay = isTransactionSheetOpen ||
            isAccountDialogOpen ||
            isSecurityDialogOpen ||
            isCloudSyncDialogOpen ||
            isAccountChooserOpen ||
            isFirstTimeLoginPromptOpen ||
            isQrScannerOpen ||
            isSmsImportDialogOpen ||
            isUpiIntegrationDialogOpen ||
            deleteTarget != null

        BackHandler(enabled = currentScreen != NavDestination.DASHBOARD && !hasActiveOverlay) {
            viewModel.navigateBack()
        }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (currentScreen != NavDestination.ACCOUNT_DETAIL && currentScreen != NavDestination.SETTINGS) {
                    FloatingActionButton(
                        onClick = { viewModel.openAddTransaction() },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("fab_add_transaction")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New Transaction",
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            },
            floatingActionButtonPosition = FabPosition.End,
            bottomBar = {
                // Bottom Bar is displayed on primary screens (Dashboard, Analytics, All Transactions)
                if (currentScreen != NavDestination.ACCOUNT_DETAIL) {
                    NavigationBar(
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .testTag("bottom_nav_bar"),
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp
                    ) {
                        // 1. Dashboard
                        NavigationBarItem(
                            selected = currentScreen == NavDestination.DASHBOARD,
                            onClick = { viewModel.navigateTo(NavDestination.DASHBOARD) },
                            icon = {
                                Icon(
                                    imageVector = if (currentScreen == NavDestination.DASHBOARD)
                                        Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet,
                                    contentDescription = "Dashboard"
                                )
                            },
                            label = {
                                Text(
                                    text = "Dashboard",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("nav_item_dashboard")
                        )

                        // 2. Transactions
                        NavigationBarItem(
                            selected = currentScreen == NavDestination.ALL_TRANSACTIONS,
                            onClick = { viewModel.navigateTo(NavDestination.ALL_TRANSACTIONS) },
                            icon = {
                                Icon(
                                    imageVector = if (currentScreen == NavDestination.ALL_TRANSACTIONS)
                                        Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong,
                                    contentDescription = "Transactions"
                                )
                            },
                            label = {
                                Text(
                                    text = "Transactions",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("nav_item_transactions")
                        )

                        // 3. Scan QR
                        NavigationBarItem(
                            selected = false,
                            onClick = { viewModel.openQrScanner() },
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.QrCodeScanner,
                                    contentDescription = "Scan UPI QR"
                                )
                            },
                            label = {
                                Text(
                                    text = "Scan QR",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("nav_item_scan_qr")
                        )

                        // 4. Analytics
                        NavigationBarItem(
                            selected = currentScreen == NavDestination.ANALYTICS,
                            onClick = { viewModel.navigateTo(NavDestination.ANALYTICS) },
                            icon = {
                                Icon(
                                    imageVector = if (currentScreen == NavDestination.ANALYTICS)
                                        Icons.Filled.BarChart else Icons.Outlined.BarChart,
                                    contentDescription = "Analytics"
                                )
                            },
                            label = {
                                Text(
                                    text = "Analytics",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("nav_item_analytics")
                        )

                        // 5. Settings
                        NavigationBarItem(
                            selected = currentScreen == NavDestination.SETTINGS,
                            onClick = { viewModel.navigateTo(NavDestination.SETTINGS) },
                            icon = {
                                Icon(
                                    imageVector = if (currentScreen == NavDestination.SETTINGS)
                                        Icons.Filled.Settings else Icons.Outlined.Settings,
                                    contentDescription = "Settings"
                                )
                            },
                            label = {
                                Text(
                                    text = "Settings",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("nav_item_settings")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        val isForward = targetState.ordinal >= initialState.ordinal
                        if (isForward) {
                            (slideInHorizontally(
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                initialOffsetX = { fullWidth -> (fullWidth * 0.12f).toInt() }
                            ) + fadeIn(
                                animationSpec = tween(220, easing = FastOutSlowInEasing)
                            )).togetherWith(
                                slideOutHorizontally(
                                    animationSpec = tween(200, easing = FastOutLinearInEasing),
                                    targetOffsetX = { fullWidth -> -(fullWidth * 0.12f).toInt() }
                                ) + fadeOut(
                                    animationSpec = tween(180, easing = FastOutLinearInEasing)
                                )
                            )
                        } else {
                            (slideInHorizontally(
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                                initialOffsetX = { fullWidth -> -(fullWidth * 0.12f).toInt() }
                            ) + fadeIn(
                                animationSpec = tween(220, easing = FastOutSlowInEasing)
                            )).togetherWith(
                                slideOutHorizontally(
                                    animationSpec = tween(200, easing = FastOutLinearInEasing),
                                    targetOffsetX = { fullWidth -> (fullWidth * 0.12f).toInt() }
                                ) + fadeOut(
                                    animationSpec = tween(180, easing = FastOutLinearInEasing)
                                )
                            )
                        }.using(
                            SizeTransform(clip = false)
                        )
                    },
                    label = "screen_transition"
                ) { targetScreen ->
                    when (targetScreen) {
                        NavDestination.DASHBOARD -> {
                            DashboardScreen(
                                totalBalance = totalBalance,
                                selectedAccountsTotalBalance = selectedAccountsTotalBalance,
                                selectedBalanceAccountIds = selectedBalanceAccountIds,
                                accountsWithBal = accountsWithBal,
                                recentTransactions = allTransactions,
                                monthlyReport = monthlyReport,
                                isDarkTheme = darkThemePref,
                                isAppLockEnabled = isAppLockEnabled,
                                googleUser = googleUser,
                                cloudSyncStatus = cloudSyncStatus,
                                onToggleTheme = { viewModel.toggleTheme() },
                                onOpenSecuritySettings = { viewModel.openSecurityDialog() },
                                onOpenCloudSync = { viewModel.openCloudSyncDialog() },
                                onToggleBalanceAccount = { accId -> viewModel.toggleDashboardBalanceAccount(accId) },
                                onSetBalanceAccounts = { ids -> viewModel.setDashboardBalanceAccounts(ids) },
                                onSelectAllBalanceAccounts = { viewModel.selectAllDashboardBalanceAccounts() },
                                onAccountClick = { accId -> viewModel.openAccountDetails(accId) },
                                onAddAccountClick = { viewModel.openAddAccount() },
                                onAddTransactionClick = { viewModel.openAddTransaction() },
                                onTransactionClick = { txn -> viewModel.openEditTransaction(txn) },
                                onDeleteTransactionClick = { txn -> viewModel.confirmDeleteTransaction(txn) },
                                onViewAllTransactions = { viewModel.navigateTo(NavDestination.ALL_TRANSACTIONS) },
                                onOpenQrScanner = { viewModel.openQrScanner() },
                                onSyncSmsClick = { viewModel.openSmsImportDialog() },
                                pendingReasonTransactions = pendingReasonTransactions,
                                isUpiAutoTrackActive = isUpiAutoTrackEnabled && isNotificationListenerEnabled && hasPostNotificationsPermission,
                                onOpenUpiIntegration = { viewModel.openUpiIntegrationDialog() },
                                onAddReasonClick = { txn -> viewModel.openEditTransaction(txn) },
                                onViewPendingReasons = { viewModel.openPendingReasonTransactions() }
                            )
                        }

                        NavDestination.ACCOUNT_DETAIL -> {
                            AccountDetailScreen(
                                accountWithBal = selectedAccountWithBal,
                                transactions = filteredTransactions,
                                typeFilter = typeFilter,
                                searchQuery = searchQuery,
                                onBackClick = { viewModel.navigateBack() },
                                onEditAccountClick = { acc -> viewModel.openEditAccount(acc) },
                                onDeleteAccountClick = { acc -> viewModel.confirmDeleteAccount(acc) },
                                onTypeFilterChange = { type -> viewModel.setTypeFilter(type) },
                                onSearchChange = { query -> viewModel.setSearchQuery(query) },
                                onAddTransactionClick = { accId -> viewModel.openAddTransaction(accId) },
                                onTransactionClick = { txn -> viewModel.openEditTransaction(txn) },
                                onDeleteTransactionClick = { txn -> viewModel.confirmDeleteTransaction(txn) },
                                onDeleteMultipleTransactions = { txns -> viewModel.confirmDeleteMultipleTransactions(txns) }
                            )
                        }

                        NavDestination.ANALYTICS -> {
                            AnalyticsScreen(
                                report = comprehensiveReport,
                                selectedTimeframe = analyticsTimeframe,
                                onSelectTimeframe = { tf -> viewModel.setAnalyticsTimeframe(tf) },
                                selectedDayEpoch = selectedDayEpoch,
                                onPreviousDay = { viewModel.previousDay() },
                                onNextDay = { viewModel.nextDay() },
                                onSelectDay = { epoch -> viewModel.selectDay(epoch) },
                                onPreviousMonth = { viewModel.previousMonth() },
                                onNextMonth = { viewModel.nextMonth() },
                                onCurrentMonth = { viewModel.resetToCurrentMonth() },
                                selectedYear = selectedYear,
                                onPreviousYear = { viewModel.previousYear() },
                                onNextYear = { viewModel.nextYear() },
                                onSelectYear = { year -> viewModel.selectYear(year) },
                                customStartEpoch = customStartDate,
                                customEndEpoch = customEndDate,
                                onSetCustomDateRange = { start, end -> viewModel.setCustomDateRange(start, end) },
                                onTransactionClick = { txn -> viewModel.openEditTransaction(txn) }
                            )
                        }

                        NavDestination.ALL_TRANSACTIONS -> {
                            TransactionsScreen(
                                transactions = filteredTransactions,
                                searchQuery = searchQuery,
                                typeFilter = typeFilter,
                                categoryFilter = categoryFilter,
                                contactFilter = contactFilter,
                                minAmountFilter = minAmountFilter,
                                maxAmountFilter = maxAmountFilter,
                                isP2pOnlyFilter = isP2pOnlyFilter,
                                needsReasonOnlyFilter = needsReasonOnlyFilter,
                                pendingReasonCount = pendingReasonTransactions.size,
                                p2pContacts = p2pContacts,
                                onSearchChange = { query -> viewModel.setSearchQuery(query) },
                                onTypeFilterChange = { type -> viewModel.setTypeFilter(type) },
                                onCategoryFilterChange = { cat -> viewModel.setCategoryFilter(cat) },
                                onContactFilterChange = { contact -> viewModel.setContactFilter(contact) },
                                onAmountRangeChange = { min, max -> viewModel.setAmountRangeFilter(min, max) },
                                onP2pOnlyChange = { p2p -> viewModel.setP2pOnlyFilter(p2p) },
                                onNeedsReasonFilterChange = { onlyPending -> viewModel.setNeedsReasonOnlyFilter(onlyPending) },
                                onClearAllFilters = { viewModel.clearAllFilters() },
                                onAddTransactionClick = { viewModel.openAddTransaction() },
                                onTransactionClick = { txn -> viewModel.openEditTransaction(txn) },
                                onDeleteTransactionClick = { txn -> viewModel.confirmDeleteTransaction(txn) },
                                onDeleteMultipleTransactions = { txns -> viewModel.confirmDeleteMultipleTransactions(txns) }
                            )
                        }

                        NavDestination.SETTINGS -> {
                            SettingsScreen(
                                accountsWithBal = accountsWithBal,
                                allTransactions = allTransactions,
                                isDarkTheme = darkThemePref,
                                selectedThemeId = selectedThemeId,
                                isAppLockEnabled = isAppLockEnabled,
                                googleUser = googleUser,
                                cloudSyncStatus = cloudSyncStatus,
                                isCloudRestoreInProgress = isCloudRestoreInProgress,
                                localBackups = localBackups,
                                lastBackupResult = lastBackupResult,
                                isBackupInProgress = isBackupInProgress,
                                isRestoreInProgress = isRestoreInProgress,
                                onSetThemeMode = { isDark -> viewModel.setThemeMode(isDark) },
                                onSelectTheme = { themeId -> viewModel.setAppTheme(themeId) },
                                onAddAccountClick = { viewModel.openAddAccount() },
                                onAccountClick = { accId -> viewModel.openAccountDetails(accId) },
                                onOpenSecuritySettings = { viewModel.openSecurityDialog() },
                                onSignInGoogle = { launchGoogleAuthFlow() },
                                onSignOutGoogle = { viewModel.signOutGoogle() },
                                onSyncNow = { viewModel.triggerCloudSync(activity) },
                                onRestoreBackup = { viewModel.restoreCloudBackup(activity) },
                                onAuthorizeDrive = { viewModel.authorizeGoogleDriveAccess(activity) },
                                onExportLocalBackup = { viewModel.exportLocalBackup() },
                                onRestoreLocalBackupFile = { file -> viewModel.restoreLocalBackup(file) },
                                onRestoreFromUri = { uri -> viewModel.restoreBackupFromUri(uri) },
                                onDismissBackupResult = { viewModel.dismissBackupResult() },
                                onDeleteMultipleAccounts = { accs -> viewModel.confirmDeleteMultipleAccounts(accs) },
                                isUpiAutoTrackEnabled = isUpiAutoTrackEnabled,
                                isNotificationListenerEnabled = isNotificationListenerEnabled,
                                hasPostNotificationsPermission = hasPostNotificationsPermission,
                                pendingReasonCount = pendingReasonTransactions.size,
                                onOpenUpiIntegration = { viewModel.openUpiIntegrationDialog() }
                            )
                        }
                    }
                }

                // Add / Edit Transaction Full-Screen Dialog (automatically resumes when switching between apps)
                if (isTransactionSheetOpen) {
                    AddEditTransactionSheet(
                        accounts = accountsWithBal,
                        editingTransaction = editingTransaction,
                        preselectedAccountId = selectedAccountId,
                        initialDraft = transactionDraft,
                        onDraftChanged = { draft -> viewModel.updateTransactionDraft(draft) },
                        onDismiss = { viewModel.discardTransactionDraft() },
                        onSave = { id, accId, amt, type, cat, note, ts, payApp, receiptUri, receiverContact ->
                            viewModel.saveTransaction(id, accId, amt, type, cat, note, ts, payApp, receiptUri, receiverContact)
                        },
                        onSaveTransfer = { fromAccId, toAccId, amt, note, ts, payApp, receiptUri ->
                            viewModel.saveTransferTransaction(fromAccId, toAccId, amt, note, ts, payApp, receiptUri)
                        }
                    )
                }

                // Add / Edit Account Dialog
                if (isAccountDialogOpen) {
                    AddEditAccountDialog(
                        editingAccount = editingAccount,
                        onDismiss = { viewModel.closeAccountDialog() },
                        onSave = { id, name, type, bal, color ->
                            viewModel.saveAccount(id, name, type, bal, color)
                        }
                    )
                }

                // Delete Confirmation Dialog
                if (deleteTarget != null) {
                    DeleteConfirmationDialog(
                        target = deleteTarget,
                        onDismiss = { viewModel.cancelDelete() },
                        onConfirm = { viewModel.executeDelete() }
                    )
                }

                // Security & App Lock Dialog
                if (isSecurityDialogOpen) {
                    SecuritySettingsDialog(
                        isAppLockEnabled = isAppLockEnabled,
                        lockTimeoutMinutes = lockTimeoutMinutes,
                        biometricCapability = biometricCapability,
                        onDismiss = { viewModel.closeSecurityDialog() },
                        onToggleAppLock = { enable, callback ->
                            if (enable) {
                                if (activity != null) {
                                    BiometricAuthManager.promptBiometricUnlock(
                                        activity = activity,
                                        title = "Set Up Biometric Lock",
                                        subtitle = "Confirm your identity to enable App Lock",
                                        onSuccess = {
                                            viewModel.setAppLockEnabledState(true)
                                            callback(true)
                                        },
                                        onError = { err ->
                                            viewModel.setAuthErrorMessage(err)
                                            callback(false)
                                        },
                                        onCancel = {
                                            callback(false)
                                        }
                                    )
                                } else {
                                    viewModel.setAppLockEnabledState(true)
                                    callback(true)
                                }
                            } else {
                                viewModel.setAppLockEnabledState(false)
                                callback(true)
                            }
                        },
                        onUpdateTimeout = { timeout -> viewModel.updateLockTimeout(timeout) },
                        onLockNow = { viewModel.lockAppNow() }
                    )
                }

                // Google Cloud Sync & Sign In Dialog
                if (isCloudSyncDialogOpen) {
                    SignInPageDialog(
                        currentUser = googleUser,
                        accounts = availableGoogleAccounts,
                        syncStatus = cloudSyncStatus,
                        isAutoSyncEnabled = isAutoSyncEnabled,
                        onSelectAccount = { email, displayName ->
                            viewModel.selectGoogleAccount(email, displayName, activity)
                        },
                        onLaunchSystemPicker = { launchSystemAccountPickerFallback() },
                        onSignInWithGoogle = { launchGoogleAuthFlow() },
                        isSigningIn = isGoogleSigningIn,
                        isRestoring = isCloudRestoreInProgress,
                        signInError = googleSignInError,
                        actionNotice = cloudActionNotice,
                        onDismissNotice = { viewModel.clearCloudActionNotice() },
                        onAuthorizeDrive = { viewModel.authorizeGoogleDriveAccess(activity) },
                        onSyncNow = { viewModel.triggerCloudSync(activity) },
                        onRestoreBackup = { viewModel.restoreCloudBackup(activity) },
                        onToggleAutoSync = { enabled -> viewModel.toggleAutoSync(enabled) },
                        onSignOut = { viewModel.signOutGoogle() },
                        onDismiss = { viewModel.closeCloudSyncDialog() },
                        onOpenLocalBackup = {
                            viewModel.closeCloudSyncDialog()
                            viewModel.navigateTo(NavDestination.SETTINGS)
                        },
                        onExportLocalBackup = { viewModel.exportLocalBackup() },
                        isFirstTime = false
                    )
                }

                // Google "Choose an account" Sheet (fallback / device account chooser)
                if (isAccountChooserOpen) {
                    GoogleAccountChooserDialog(
                        accounts = availableGoogleAccounts,
                        onSelectAccount = { email, displayName ->
                            if (isFirstTimeLoginPromptOpen) {
                                viewModel.completeFirstTimeLogin(email, displayName, activity)
                            } else {
                                viewModel.selectGoogleAccount(email, displayName, activity)
                            }
                        },
                        onLaunchSystemPicker = {
                            try {
                                viewModel.beginExternalAuthFlow()
                                systemAccountPickerLauncher.launch(viewModel.getSystemAccountPickerIntent())
                            } catch (_: Exception) {
                                viewModel.endExternalAuthFlow()
                                // Stay in chooser so user can enter email manually if system picker is unavailable
                            }
                        },
                        onDismiss = { viewModel.closeGoogleAccountChooser() }
                    )
                }

                // UPI QR Code Scanner & Instant Payment Sheet
                if (isQrScannerOpen) {
                    QrScannerSheet(
                        accounts = accountsWithBal,
                        onDismiss = { viewModel.closeQrScanner() },
                        onPaymentCompleted = { accId, amt, cat, note, payApp, receiptUri, receiverContact ->
                            viewModel.recordUpiPayment(accId, amt, cat, note, payApp, receiptUri, receiverContact)
                        }
                    )
                }

                // Bank SMS Transaction Sync & Import Dialog
                if (isSmsImportDialogOpen) {
                    BankSmsImportDialog(
                        accounts = accountsWithBal,
                        detectedTransactions = detectedSmsTransactions,
                        isScanning = isScanningSms,
                        onScanSms = { viewModel.scanBankSms() },
                        onUpdateTransactionAccount = { txnId, accId ->
                            viewModel.updateSmsTransactionAccount(txnId, accId)
                        },
                        onUpdateTransactionNote = { txnId, note ->
                            viewModel.updateSmsTransactionNote(txnId, note)
                        },
                        onImport = { selectedTxns, updateBalances ->
                            viewModel.importSmsTransactions(selectedTxns, updateBalances)
                        },
                        onDismiss = { viewModel.closeSmsImportDialog() }
                    )
                }

                // UPI App Integration & Reason Prompt Settings Dialog
                if (isUpiIntegrationDialogOpen) {
                    UpiIntegrationDialog(
                        isAutoTrackEnabled = isUpiAutoTrackEnabled,
                        isNotificationListenerEnabled = isNotificationListenerEnabled,
                        hasPostNotificationsPermission = hasPostNotificationsPermission,
                        defaultAccountId = defaultUpiAccountId,
                        disabledPackages = disabledUpiPackages,
                        accounts = accountsWithBal,
                        onRefreshStatus = { viewModel.refreshUpiIntegrationStatus() },
                        onToggleAutoTrack = { enabled -> viewModel.setUpiAutoTrackEnabled(enabled) },
                        onSelectDefaultAccount = { accId -> viewModel.setDefaultUpiAccountId(accId) },
                        onToggleAppPackage = { pkg, enabled -> viewModel.toggleUpiAppPackage(pkg, enabled) },
                        onDismiss = { viewModel.closeUpiIntegrationDialog() }
                    )
                }

                // First-time Login Onboarding Dialog
                if (isFirstTimeLoginPromptOpen) {
                    SignInPageDialog(
                        currentUser = googleUser,
                        accounts = availableGoogleAccounts,
                        syncStatus = cloudSyncStatus,
                        isAutoSyncEnabled = isAutoSyncEnabled,
                        onSelectAccount = { email, displayName ->
                            viewModel.completeFirstTimeLogin(email, displayName, activity)
                        },
                        onLaunchSystemPicker = { launchSystemAccountPickerFallback() },
                        onSignInWithGoogle = { launchGoogleAuthFlow() },
                        isSigningIn = isGoogleSigningIn,
                        isRestoring = isCloudRestoreInProgress,
                        signInError = googleSignInError,
                        actionNotice = cloudActionNotice,
                        onDismissNotice = { viewModel.clearCloudActionNotice() },
                        onAuthorizeDrive = { viewModel.authorizeGoogleDriveAccess(activity) },
                        onSyncNow = { viewModel.triggerCloudSync(activity) },
                        onRestoreBackup = { viewModel.restoreCloudBackup(activity) },
                        onToggleAutoSync = { enabled -> viewModel.toggleAutoSync(enabled) },
                        onSignOut = { viewModel.signOutGoogle() },
                        onDismiss = { viewModel.skipFirstTimeLogin() },
                        onOpenLocalBackup = {
                            viewModel.skipFirstTimeLogin()
                            viewModel.navigateTo(NavDestination.SETTINGS)
                        },
                        onExportLocalBackup = { viewModel.exportLocalBackup() },
                        isFirstTime = true
                    )
                }
            }
        }
    }
}

