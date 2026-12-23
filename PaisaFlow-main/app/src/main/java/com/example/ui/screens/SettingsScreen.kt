package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import android.app.DatePickerDialog
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.ui.text.font.FontFamily
import com.example.util.BackupExportResult
import com.example.util.BackupFileInfo
import com.example.util.LocalBackupManager
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Account
import com.example.data.model.AccountWithBalance
import com.example.data.model.PredefinedBanks
import com.example.data.model.TransactionWithAccount
import com.example.ui.components.AccountBrandBadge
import com.example.ui.components.ContinueWithGoogleButton
import com.example.ui.components.GoogleAccountAvatar
import com.example.ui.components.UserProfileAvatar
import com.example.ui.theme.AppThemes
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.ExpenseRed
import com.example.util.CloudSyncStatus
import com.example.util.CurrencyUtils
import com.example.util.DateUtils
import com.example.util.ExcelExportManager
import com.example.util.GoogleUserProfile
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    accountsWithBal: List<AccountWithBalance>,
    allTransactions: List<TransactionWithAccount>,
    isDarkTheme: Boolean?,
    selectedThemeId: String = "default",
    isAppLockEnabled: Boolean,
    googleUser: GoogleUserProfile?,
    cloudSyncStatus: CloudSyncStatus,
    isCloudRestoreInProgress: Boolean = false,
    localBackups: List<BackupFileInfo> = emptyList(),
    lastBackupResult: BackupExportResult? = null,
    isBackupInProgress: Boolean = false,
    isRestoreInProgress: Boolean = false,
    onSetThemeMode: (Boolean?) -> Unit,
    onSelectTheme: (String) -> Unit = {},
    onAddAccountClick: () -> Unit,
    onAccountClick: (Long) -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onSignInGoogle: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onSyncNow: () -> Unit,
    onRestoreBackup: () -> Unit = {},
    onAuthorizeDrive: () -> Unit = onSyncNow,
    onExportLocalBackup: () -> Unit = {},
    onRestoreLocalBackupFile: (File) -> Unit = {},
    onRestoreFromUri: (Uri) -> Unit = {},
    onDismissBackupResult: () -> Unit = {},
    onDeleteMultipleAccounts: (List<Account>) -> Unit = {},
    isUpiAutoTrackEnabled: Boolean = true,
    isNotificationListenerEnabled: Boolean = false,
    hasPostNotificationsPermission: Boolean = true,
    pendingReasonCount: Int = 0,
    onOpenUpiIntegration: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    var selectedSettingsPage by remember { mutableStateOf<SettingsPage?>(null) }
    BackHandler(enabled = selectedSettingsPage != null) { selectedSettingsPage = null }

    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var selectedExportAccountId by remember { mutableStateOf<Long?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var exportResultMessage by remember { mutableStateOf<String?>(null) }
    var lastExportedFile by remember { mutableStateOf<File?>(null) }

    // Local Backup State
    var pendingRestoreBackupFile by remember { mutableStateOf<BackupFileInfo?>(null) }
    var isBackupsListExpanded by remember { mutableStateOf(false) }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onRestoreFromUri(uri)
        }
    }

    // Statement Scope & Date Range Dropdown Selection
    var statementDatePreset by remember { mutableStateOf("all") } // "all", "this_month", "last_30_days", "custom"
    var isScopeDropdownExpanded by remember { mutableStateOf(false) }
    var isPeriodDropdownExpanded by remember { mutableStateOf(false) }

    var statementFromMillis by remember {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_MONTH, -30)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        mutableStateOf(cal.timeInMillis)
    }

    var statementToMillis by remember {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        mutableStateOf(cal.timeInMillis)
    }

    val statementFilteredTxns = remember(allTransactions, selectedExportAccountId, statementDatePreset, statementFromMillis, statementToMillis) {
        allTransactions.filter { item ->
            val matchesAccount = selectedExportAccountId == null || item.transaction.accountId == selectedExportAccountId
            val matchesDate = if (statementDatePreset == "all") {
                true
            } else {
                item.transaction.timestamp in statementFromMillis..statementToMillis
            }
            matchesAccount && matchesDate
        }
    }

    val statementDateRangeLabel = remember(statementDatePreset, statementFromMillis, statementToMillis) {
        if (statementDatePreset == "all") {
            "All Time"
        } else {
            "${DateUtils.formatDateOnly(statementFromMillis)} to ${DateUtils.formatDateOnly(statementToMillis)}"
        }
    }

    var isAccountSelectionMode by remember { mutableStateOf(false) }
    val selectedAccountIds = remember { mutableStateListOf<Long>() }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (selectedSettingsPage != null) {
                        IconButton(onClick = { selectedSettingsPage = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Settings")
                        }
                    }
                },
                title = {
                    Column {
                        Text(
                            text = selectedSettingsPage?.title ?: "Settings",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        if (selectedSettingsPage == null) {
                            Text(
                                text = "Paisa Flow Personal Finance",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier.testTag("screen_settings")
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            if (selectedSettingsPage == null) {
                items(SettingsPage.values().toList(), key = { it.name }) { page ->
                    SettingsPageRow(page = page) { selectedSettingsPage = page }
                }
            }

            if (selectedSettingsPage == SettingsPage.BACKUP_RESTORE) {
            // 1. Google Sign In & Cloud Backup Section
            item {
                GoogleAccountCard(
                    googleUser = googleUser,
                    cloudSyncStatus = cloudSyncStatus,
                    isCloudRestoreInProgress = isCloudRestoreInProgress,
                    onSignInClick = onSignInGoogle,
                    onSignOutClick = onSignOutGoogle,
                    onSyncNowClick = onSyncNow,
                    onRestoreClick = onRestoreBackup,
                    onAuthorizeDriveClick = onAuthorizeDrive
                )
            }

            // 2. Local Storage Backup & Restore Section (Offline)
            item {
                SettingsSectionHeader(title = "Local Backup")
                LocalStorageBackupCard(
                    accountsCount = accountsWithBal.size,
                    transactionsCount = allTransactions.size,
                    isBackupInProgress = isBackupInProgress,
                    isRestoreInProgress = isRestoreInProgress,
                    lastBackupResult = lastBackupResult,
                    localBackups = localBackups,
                    isBackupsListExpanded = isBackupsListExpanded,
                    onToggleBackupsExpanded = { isBackupsListExpanded = !isBackupsListExpanded },
                    onExportClick = onExportLocalBackup,
                    onImportFileClick = {
                        try {
                            documentPickerLauncher.launch(arrayOf("application/json", "*/*"))
                        } catch (e: Exception) {
                            Toast.makeText(context, "Could not open file picker", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRestoreDetectedFile = { backupInfo ->
                        pendingRestoreBackupFile = backupInfo
                    },
                    onDismissResult = onDismissBackupResult,
                    onShareFile = { file ->
                        LocalBackupManager.shareBackupFile(context, file)
                    },
                    onCopyPath = { path ->
                        LocalBackupManager.copyPathToClipboard(context, path)
                        Toast.makeText(context, "Backup path copied to clipboard!", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            }

            if (selectedSettingsPage == SettingsPage.SECURITY_PRIVACY) {
            // UPI App Integration Section
            item {
                val isUpiReady = isUpiAutoTrackEnabled && isNotificationListenerEnabled && hasPostNotificationsPermission
                SettingsSectionHeader(title = "UPI App Integration")
                OutlinedCard(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenUpiIntegration() }
                        .testTag("card_upi_integration_settings")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isUpiReady) {
                                    com.example.ui.theme.IncomeGreen.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = "UPI Auto-Track",
                                        tint = if (isUpiReady) {
                                            com.example.ui.theme.IncomeGreen
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "UPI Auto-Track & Reason Prompts",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = when {
                                        !isUpiAutoTrackEnabled -> "Auto-tracking paused"
                                        !isNotificationListenerEnabled -> "Tap to grant Notification Access"
                                        !hasPostNotificationsPermission -> "Tap to allow prompt notifications"
                                        pendingReasonCount > 0 -> "Active • $pendingReasonCount pending reason(s)"
                                        else -> "Active • Monitoring supported UPI apps"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isUpiReady) {
                                        com.example.ui.theme.IncomeGreen
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            }

            if (selectedSettingsPage == SettingsPage.BANK_ACCOUNTS) {
            // Bank Accounts Section
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Connected Accounts",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "${accountsWithBal.size} active account${if (accountsWithBal.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (accountsWithBal.isNotEmpty()) {
                                    Surface(
                                        onClick = {
                                            isAccountSelectionMode = !isAccountSelectionMode
                                            selectedAccountIds.clear()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isAccountSelectionMode) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                        },
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (isAccountSelectionMode) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("toggle_account_selection_mode")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isAccountSelectionMode) Icons.Default.Close else Icons.Default.Checklist,
                                                contentDescription = if (isAccountSelectionMode) "Exit selection mode" else "Select accounts",
                                                tint = if (isAccountSelectionMode) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = onAddAccountClick,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                                    modifier = Modifier.testTag("settings_btn_add_account")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Bank", fontSize = 13.sp)
                                }
                            }
                        }

                        // Multi-Select Action Banner for Accounts
                        if (isAccountSelectionMode) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TextButton(
                                            onClick = {
                                                if (selectedAccountIds.size == accountsWithBal.size) {
                                                    selectedAccountIds.clear()
                                                } else {
                                                    selectedAccountIds.clear()
                                                    selectedAccountIds.addAll(accountsWithBal.map { it.account.id })
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (selectedAccountIds.size == accountsWithBal.size) "Deselect All" else "Select All",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }

                                        Text(
                                            text = "${selectedAccountIds.size} selected",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            val selectedAccs = accountsWithBal
                                                .filter { selectedAccountIds.contains(it.account.id) }
                                                .map { it.account }
                                            onDeleteMultipleAccounts(selectedAccs)
                                        },
                                        enabled = selectedAccountIds.isNotEmpty(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ExpenseRed,
                                            disabledContainerColor = ExpenseRed.copy(alpha = 0.3f)
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("delete_selected_accounts_btn")
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Delete (${selectedAccountIds.size})",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        if (accountsWithBal.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(8.dp))

                            accountsWithBal.forEach { accWithBal ->
                                val isSelected = selectedAccountIds.contains(accWithBal.account.id)
                                AccountSettingItem(
                                    accountWithBal = accWithBal,
                                    isSelectionMode = isAccountSelectionMode,
                                    isSelected = isSelected,
                                    onToggleSelect = {
                                        if (isSelected) {
                                            selectedAccountIds.remove(accWithBal.account.id)
                                        } else {
                                            selectedAccountIds.add(accWithBal.account.id)
                                        }
                                    },
                                    onClick = {
                                        if (isAccountSelectionMode) {
                                            if (isSelected) {
                                                selectedAccountIds.remove(accWithBal.account.id)
                                            } else {
                                                selectedAccountIds.add(accWithBal.account.id)
                                            }
                                        } else {
                                            onAccountClick(accWithBal.account.id)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            }

            if (selectedSettingsPage == SettingsPage.FINANCIAL_STATEMENTS) {
            // Download Statements in Excel Workbook
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_statement_export")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF107C41), // Microsoft Excel brand green
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.TableChart,
                                        contentDescription = "Excel",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Download Excel Workbook",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Multi-sheet statement (.xlsx) with balance summary & categorized transactions",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Scope & Period Dropdown Selectors Side-by-Side
                        val selectedAccountLabel = remember(selectedExportAccountId, accountsWithBal) {
                            if (selectedExportAccountId == null) {
                                "All Accounts"
                            } else {
                                val found = accountsWithBal.find { it.account.id == selectedExportAccountId }
                                if (found != null) {
                                    PredefinedBanks.getShortcut(found.account.name, found.account.type)
                                } else {
                                    "All Accounts"
                                }
                            }
                        }

                        val selectedPeriodLabel = remember(statementDatePreset) {
                            when (statementDatePreset) {
                                "this_month" -> "This Month"
                                "last_30_days" -> "Last 30 Days"
                                "custom" -> "Custom Range"
                                else -> "All Time"
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // 1. Statement Scope Dropdown
                            Box(modifier = Modifier.weight(1f)) {
                                Surface(
                                    onClick = { isScopeDropdownExpanded = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (selectedExportAccountId != null) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("statement_scope_dropdown")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Scope",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = selectedAccountLabel,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isScopeDropdownExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = "Select Scope",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = isScopeDropdownExpanded,
                                    onDismissRequest = { isScopeDropdownExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "All Accounts",
                                                fontWeight = if (selectedExportAccountId == null) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.AccountBalance,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        trailingIcon = if (selectedExportAccountId == null) {
                                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        onClick = {
                                            selectedExportAccountId = null
                                            isScopeDropdownExpanded = false
                                        }
                                    )
                                    accountsWithBal.forEach { accWithBal ->
                                        val shortcut = PredefinedBanks.getShortcut(accWithBal.account.name, accWithBal.account.type)
                                        val isSelected = selectedExportAccountId == accWithBal.account.id
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = shortcut,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            leadingIcon = {
                                                AccountBrandBadge(
                                                    accountName = accWithBal.account.name,
                                                    accountType = accWithBal.account.type,
                                                    colorHex = accWithBal.account.colorHex,
                                                    size = 18.dp,
                                                    showUserIndicator = false
                                                )
                                            },
                                            trailingIcon = if (isSelected) {
                                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            onClick = {
                                                selectedExportAccountId = accWithBal.account.id
                                                isScopeDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            // 2. Statement Period Dropdown
                            Box(modifier = Modifier.weight(1f)) {
                                Surface(
                                    onClick = { isPeriodDropdownExpanded = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (statementDatePreset != "all") MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("statement_period_dropdown")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Period",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = selectedPeriodLabel,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isPeriodDropdownExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = "Select Period",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = isPeriodDropdownExpanded,
                                    onDismissRequest = { isPeriodDropdownExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "All Time",
                                                fontWeight = if (statementDatePreset == "all") FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                                        },
                                        trailingIcon = if (statementDatePreset == "all") {
                                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        onClick = {
                                            statementDatePreset = "all"
                                            isPeriodDropdownExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "This Month",
                                                fontWeight = if (statementDatePreset == "this_month") FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                        },
                                        trailingIcon = if (statementDatePreset == "this_month") {
                                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        onClick = {
                                            statementDatePreset = "this_month"
                                            val calStart = Calendar.getInstance().apply {
                                                set(Calendar.DAY_OF_MONTH, 1)
                                                set(Calendar.HOUR_OF_DAY, 0)
                                                set(Calendar.MINUTE, 0)
                                                set(Calendar.SECOND, 0)
                                                set(Calendar.MILLISECOND, 0)
                                            }
                                            val calEnd = Calendar.getInstance().apply {
                                                set(Calendar.HOUR_OF_DAY, 23)
                                                set(Calendar.MINUTE, 59)
                                                set(Calendar.SECOND, 59)
                                                set(Calendar.MILLISECOND, 999)
                                            }
                                            statementFromMillis = calStart.timeInMillis
                                            statementToMillis = calEnd.timeInMillis
                                            isPeriodDropdownExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Last 30 Days",
                                                fontWeight = if (statementDatePreset == "last_30_days") FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                        },
                                        trailingIcon = if (statementDatePreset == "last_30_days") {
                                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        onClick = {
                                            statementDatePreset = "last_30_days"
                                            val calStart = Calendar.getInstance().apply {
                                                add(Calendar.DAY_OF_MONTH, -30)
                                                set(Calendar.HOUR_OF_DAY, 0)
                                                set(Calendar.MINUTE, 0)
                                                set(Calendar.SECOND, 0)
                                                set(Calendar.MILLISECOND, 0)
                                            }
                                            val calEnd = Calendar.getInstance().apply {
                                                set(Calendar.HOUR_OF_DAY, 23)
                                                set(Calendar.MINUTE, 59)
                                                set(Calendar.SECOND, 59)
                                                set(Calendar.MILLISECOND, 999)
                                            }
                                            statementFromMillis = calStart.timeInMillis
                                            statementToMillis = calEnd.timeInMillis
                                            isPeriodDropdownExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Custom Range",
                                                fontWeight = if (statementDatePreset == "custom") FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                                        },
                                        trailingIcon = if (statementDatePreset == "custom") {
                                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        onClick = {
                                            statementDatePreset = "custom"
                                            isPeriodDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = statementDatePreset == "custom") {
                            Column {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // From Date Picker
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                val c = Calendar.getInstance().apply { timeInMillis = statementFromMillis }
                                                DatePickerDialog(
                                                    context,
                                                    { _, y, m, d ->
                                                        val newCal = Calendar.getInstance().apply {
                                                            set(Calendar.YEAR, y)
                                                            set(Calendar.MONTH, m)
                                                            set(Calendar.DAY_OF_MONTH, d)
                                                            set(Calendar.HOUR_OF_DAY, 0)
                                                            set(Calendar.MINUTE, 0)
                                                            set(Calendar.SECOND, 0)
                                                            set(Calendar.MILLISECOND, 0)
                                                        }
                                                        statementFromMillis = newCal.timeInMillis
                                                        statementDatePreset = "custom"
                                                    },
                                                    c.get(Calendar.YEAR),
                                                    c.get(Calendar.MONTH),
                                                    c.get(Calendar.DAY_OF_MONTH)
                                                ).show()
                                            }
                                            .testTag("statement_from_date_picker"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = androidx.compose.foundation.BorderStroke(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "From Date",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.CalendarMonth,
                                                    contentDescription = "From Date",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = DateUtils.formatDateOnly(statementFromMillis),
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    minLines = 1,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    // To Date Picker
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                val c = Calendar.getInstance().apply { timeInMillis = statementToMillis }
                                                DatePickerDialog(
                                                    context,
                                                    { _, y, m, d ->
                                                        val newCal = Calendar.getInstance().apply {
                                                            set(Calendar.YEAR, y)
                                                            set(Calendar.MONTH, m)
                                                            set(Calendar.DAY_OF_MONTH, d)
                                                            set(Calendar.HOUR_OF_DAY, 23)
                                                            set(Calendar.MINUTE, 59)
                                                            set(Calendar.SECOND, 59)
                                                            set(Calendar.MILLISECOND, 999)
                                                        }
                                                        statementToMillis = newCal.timeInMillis
                                                        statementDatePreset = "custom"
                                                    },
                                                    c.get(Calendar.YEAR),
                                                    c.get(Calendar.MONTH),
                                                    c.get(Calendar.DAY_OF_MONTH)
                                                ).show()
                                            }
                                            .testTag("statement_to_date_picker"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = androidx.compose.foundation.BorderStroke(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "To Date",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.CalendarMonth,
                                                    contentDescription = "To Date",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = DateUtils.formatDateOnly(statementToMillis),
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    minLines = 1,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Transaction Count in Date Range
                        Text(
                            text = "Scope: ${statementFilteredTxns.size} transaction${if (statementFilteredTxns.size == 1) "" else "s"} ($statementDateRangeLabel)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = if (statementFilteredTxns.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Export Actions
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        isExporting = true
                                        try {
                                            val filterAccName = accountsWithBal.find { it.account.id == selectedExportAccountId }?.account?.name

                                            val file = ExcelExportManager.generateExcelWorkbook(
                                                context = context,
                                                accounts = accountsWithBal,
                                                transactions = statementFilteredTxns,
                                                accountFilterName = filterAccName,
                                                dateRangeLabel = statementDateRangeLabel
                                            )
                                            lastExportedFile = file

                                            val mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                            val saved = ExcelExportManager.saveToDownloads(context, file, mime)
                                            exportResultMessage = if (saved) {
                                                "Excel statement saved to Downloads: ${file.name}"
                                            } else {
                                                "Generated: ${file.name}"
                                            }
                                            Toast.makeText(context, exportResultMessage, Toast.LENGTH_LONG).show()
                                        } catch (e: Exception) {
                                            exportResultMessage = "Export error: ${e.localizedMessage}"
                                            Toast.makeText(context, exportResultMessage, Toast.LENGTH_SHORT).show()
                                        } finally {
                                            isExporting = false
                                        }
                                    }
                                },
                                enabled = !isExporting,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("btn_download_excel"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF107C41)
                                )
                            ) {
                                if (isExporting) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generating...", minLines = 1, maxLines = 2, textAlign = TextAlign.Center)
                                } else {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save Excel (.xlsx)", fontSize = 13.sp, minLines = 1, maxLines = 2, textAlign = TextAlign.Center)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        isExporting = true
                                        try {
                                            val filterAccName = accountsWithBal.find { it.account.id == selectedExportAccountId }?.account?.name

                                            val file = ExcelExportManager.generateExcelWorkbook(
                                                context = context,
                                                accounts = accountsWithBal,
                                                transactions = statementFilteredTxns,
                                                accountFilterName = filterAccName,
                                                dateRangeLabel = statementDateRangeLabel
                                            )
                                            val mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                            ExcelExportManager.shareFile(context, file, mime, "Share Excel Statement")
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Error sharing: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                        } finally {
                                            isExporting = false
                                        }
                                    }
                                },
                                enabled = !isExporting,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("btn_share_excel")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share", fontSize = 13.sp, minLines = 1, maxLines = 2, textAlign = TextAlign.Center)
                            }
                        }

                        // CSV Option
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        isExporting = true
                                        try {
                                            val filterAccName = accountsWithBal.find { it.account.id == selectedExportAccountId }?.account?.name

                                            val file = ExcelExportManager.generateCsvStatement(
                                                context = context,
                                                transactions = statementFilteredTxns,
                                                accountFilterName = filterAccName,
                                                dateRangeLabel = statementDateRangeLabel
                                            )
                                            val saved = ExcelExportManager.saveToDownloads(context, file, "text/csv")
                                            val msg = if (saved) "CSV statement saved to Downloads: ${file.name}" else "Generated: ${file.name}"
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "CSV error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                        } finally {
                                            isExporting = false
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Or Export as CSV (.csv)", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        if (exportResultMessage != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = exportResultMessage ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }

            if (selectedSettingsPage == SettingsPage.APPEARANCE) {
            // Toggle Dark Theme Section
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_theme_selector")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Theme Mode",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Choose light, dark, or sync with your system display mode",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeOptionButton(
                                title = "System",
                                icon = Icons.Default.BrightnessAuto,
                                isSelected = isDarkTheme == null,
                                onClick = { onSetThemeMode(null) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            ThemeOptionButton(
                                title = "Light",
                                icon = Icons.Default.LightMode,
                                isSelected = isDarkTheme == false,
                                onClick = { onSetThemeMode(false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            ThemeOptionButton(
                                title = "Dark",
                                icon = Icons.Default.DarkMode,
                                isSelected = isDarkTheme == true,
                                onClick = { onSetThemeMode(true) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = "Color Palette",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Select an attractive financial accent theme",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppThemes.allThemes.forEach { theme ->
                                val isSelected = selectedThemeId == theme.id || (selectedThemeId == "default" && theme.id == "default")
                                Surface(
                                    onClick = { onSelectTheme(theme.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(72.dp)
                                        .testTag("theme_btn_${theme.id}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    border = androidx.compose.foundation.BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            theme.previewColors.forEach { c ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .background(c, CircleShape)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = theme.displayName.substringBefore(" "),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            if (selectedSettingsPage == SettingsPage.SECURITY_PRIVACY) {
            // App Security & Biometric
            item {
                OutlinedCard(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSecuritySettings() }
                        .testTag("card_security_settings")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isAppLockEnabled) Icons.Default.Lock else Icons.Default.Fingerprint,
                                        contentDescription = "Security",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Biometric & App Lock",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = if (isAppLockEnabled) "App Lock Enabled (PIN / Fingerprint)" else "App Lock Disabled",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isAppLockEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Privacy Policy & Legal
            item {
                OutlinedCard(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showPrivacyPolicyDialog = true }
                        .testTag("card_privacy_policy")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.PrivacyTip,
                                        contentDescription = "Privacy Policy",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Privacy Policy",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "100% on-device private financial vault",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    // Privacy Policy Dialog
    if (showPrivacyPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyPolicyDialog = false },
            icon = {
                Icon(
                    Icons.Default.PrivacyTip,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Paisa Flow Privacy Policy",
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PrivacyBulletItem(
                        title = "100% On-Device Financial Storage",
                        description = "Your bank balances, account numbers, and personal transaction records are strictly stored on your device's local database. No external tracking servers ever access your financial data."
                    )
                    PrivacyBulletItem(
                        title = "Optional Google Drive Sync",
                        description = "When you choose to sign in with Google, backups are saved solely to your private Google account. You remain in complete control of your data at all times."
                    )
                    PrivacyBulletItem(
                        title = "Hardware Biometric Security",
                        description = "Fingerprint and Face unlock rely solely on Android's secure hardware Keystore. No biometric data or PINs ever leave your device."
                    )
                    PrivacyBulletItem(
                        title = "Camera & QR Code Privacy",
                        description = "Camera permission is used only during active scanning to decode UPI QR codes offline. No camera footage or photographs are recorded or uploaded."
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showPrivacyPolicyDialog = false }) {
                    Text("I Understand")
                }
            }
        )
    }

    // Local Backup Restore Confirmation Dialog
    if (pendingRestoreBackupFile != null) {
        val target = pendingRestoreBackupFile!!
        AlertDialog(
            onDismissRequest = { pendingRestoreBackupFile = null },
            icon = {
                Icon(
                    Icons.Default.Restore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Restore Transactions Backup?",
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Are you sure you want to restore transactions and accounts from this backup file?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "File: ${target.name}",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "Path: ${target.absolutePath}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Contains ${target.transactionsCount} transactions & ${target.accountsCount} accounts (${LocalBackupManager.formatFileSize(target.sizeBytes)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        text = "Duplicate transactions will be safely skipped. New accounts and transactions will be safely imported into your local vault.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val file = target.file
                        pendingRestoreBackupFile = null
                        onRestoreLocalBackupFile(file)
                    }
                ) {
                    Text("Restore Data")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingRestoreBackupFile = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private enum class SettingsPage(val title: String, val icon: ImageVector, val accent: Color) {
    BANK_ACCOUNTS("Bank Accounts", Icons.Default.AccountBalance, Color(0xFF3F72AF)),
    FINANCIAL_STATEMENTS("Financial Statements", Icons.Default.Description, Color(0xFF208B57)),
    APPEARANCE("Appearance & Display", Icons.Default.LightMode, Color(0xFFAA6C39)),
    BACKUP_RESTORE("Backup & Restore", Icons.Default.Restore, Color(0xFF6750A4)),
    SECURITY_PRIVACY("Security & Privacy", Icons.Default.Lock, Color(0xFFB24A62))
}

@Composable
private fun SettingsPageRow(page: SettingsPage, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        brush = androidx.compose.ui.graphics.Brush.linearGradient(
                            colors = listOf(page.accent, page.accent.copy(alpha = 0.72f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.2f),
                    modifier = Modifier.align(Alignment.TopStart).padding(5.dp).size(10.dp)
                ) {}
                Icon(
                    imageVector = page.icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = page.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    title: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        if (actionText != null && onActionClick != null) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clickable { onActionClick() }
                    .padding(4.dp)
            )
        }
    }
}

@Composable
private fun GoogleAccountCard(
    googleUser: GoogleUserProfile?,
    cloudSyncStatus: CloudSyncStatus,
    isCloudRestoreInProgress: Boolean = false,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onRestoreClick: () -> Unit = {},
    onAuthorizeDriveClick: () -> Unit = onSyncNowClick
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_google_account")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (googleUser != null) {
                // Signed in state
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GoogleAccountAvatar(
                            displayName = googleUser.displayName,
                            email = googleUser.email,
                            photoUrl = googleUser.photoUrl,
                            size = 46.dp
                        )
                        Column {
                            Text(
                                text = googleUser.displayName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = googleUser.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onSignOutClick,
                        modifier = Modifier.testTag("btn_google_sign_out")
                    ) {
                        Icon(
                            Icons.Default.Logout,
                            contentDescription = "Sign Out",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(10.dp))

                // Sync status info
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isCloudRestoreInProgress || cloudSyncStatus is CloudSyncStatus.Syncing -> Icons.Default.Sync
                            cloudSyncStatus is CloudSyncStatus.Synced -> Icons.Default.CloudDone
                            else -> Icons.Default.CloudSync
                        },
                        contentDescription = null,
                        tint = if (cloudSyncStatus is CloudSyncStatus.Error) ExpenseRed else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = when {
                            isCloudRestoreInProgress -> "Restoring backup from Google Drive..."
                            cloudSyncStatus is CloudSyncStatus.Syncing -> "Backing up data to Google Drive..."
                            cloudSyncStatus is CloudSyncStatus.Synced -> "Synced to Google Drive (${cloudSyncStatus.accountsCount} accounts, ${cloudSyncStatus.transactionsCount} txns)"
                            cloudSyncStatus is CloudSyncStatus.Error -> "Cloud Sync Issue"
                            else -> "Ready to back up to Google Drive"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (cloudSyncStatus is CloudSyncStatus.Error) ExpenseRed else MaterialTheme.colorScheme.onSurface
                    )
                }
                if (cloudSyncStatus is CloudSyncStatus.Synced && !isCloudRestoreInProgress) {
                    val timeStr = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(cloudSyncStatus.timestamp))
                    Text(
                        text = "Last sync: $timeStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 22.dp, top = 2.dp)
                    )
                } else if (cloudSyncStatus is CloudSyncStatus.Error && !isCloudRestoreInProgress) {
                    Text(
                        text = cloudSyncStatus.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = ExpenseRed,
                        modifier = Modifier.padding(start = 22.dp, top = 2.dp)
                    )
                    val needsPermissionAction =
                        cloudSyncStatus.message.contains("permission", ignoreCase = true) ||
                            cloudSyncStatus.message.contains("authorize", ignoreCase = true)
                    if (needsPermissionAction) {
                        OutlinedButton(
                            onClick = onAuthorizeDriveClick,
                            enabled = cloudSyncStatus !is CloudSyncStatus.Syncing && !isCloudRestoreInProgress,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .padding(start = 22.dp, top = 8.dp)
                                .testTag("btn_grant_drive_permission")
                        ) {
                            Text("Grant Google Drive Permission", fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Sync Now and Restore buttons
                val isBusy = cloudSyncStatus is CloudSyncStatus.Syncing || isCloudRestoreInProgress
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSyncNowClick,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_sync_now")
                    ) {
                        if (cloudSyncStatus is CloudSyncStatus.Syncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Syncing", fontSize = 12.sp)
                        } else {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Back Up", fontSize = 12.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = onRestoreClick,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_restore_now")
                    ) {
                        if (isCloudRestoreInProgress) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restoring", fontSize = 12.sp)
                        } else {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore", fontSize = 12.sp)
                        }
                    }
                }
            } else {
                // Not signed in state
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Google Drive Cloud Backup",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Sync accounts & transactions securely to your private Google account",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                ContinueWithGoogleButton(
                    onClick = onSignInClick,
                    text = "Sign in with Google",
                    modifier = Modifier.testTag("btn_google_sign_in")
                )
            }
        }
    }
}

@Composable
private fun AccountSettingItem(
    accountWithBal: AccountWithBalance,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onClick: () -> Unit
) {
    val shortcutName = remember(accountWithBal.account.name, accountWithBal.account.type) {
        PredefinedBanks.getShortcut(accountWithBal.account.name, accountWithBal.account.type)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    modifier = Modifier.size(24.dp)
                )
            }

            AccountBrandBadge(
                accountName = accountWithBal.account.name,
                accountType = accountWithBal.account.type,
                colorHex = accountWithBal.account.colorHex,
                size = 36.dp
            )
            Column {
                Text(
                    text = shortcutName,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = accountWithBal.account.type.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = CurrencyUtils.formatInr(accountWithBal.currentBalance),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = if (accountWithBal.currentBalance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            if (!isSelectionMode) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForwardIos,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ThemeOptionButton(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (isSelected) null else CardDefaults.outlinedCardBorder(),
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                minLines = 1,
                maxLines = 2,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PrivacyBulletItem(title: String, description: String) {
    Column {
        Text(
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LocalStorageBackupCard(
    accountsCount: Int,
    transactionsCount: Int,
    isBackupInProgress: Boolean,
    isRestoreInProgress: Boolean,
    lastBackupResult: BackupExportResult?,
    localBackups: List<BackupFileInfo>,
    isBackupsListExpanded: Boolean,
    onToggleBackupsExpanded: () -> Unit,
    onExportClick: () -> Unit,
    onImportFileClick: () -> Unit,
    onRestoreDetectedFile: (BackupFileInfo) -> Unit,
    onDismissResult: () -> Unit,
    onShareFile: (File) -> Unit,
    onCopyPath: (String) -> Unit
) {
    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_local_backup")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = "Local Storage",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Local Storage Backup",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.padding(start = 2.dp)
                        ) {
                            Text(
                                text = "100% Offline",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "Export transactions to internal storage as backup (.json) with full offline privacy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Current Data Status
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Current App Data:",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$accountsCount Bank Accounts • $transactionsCount Transactions",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Main Actions: Export Backup & Import File
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onExportClick,
                    enabled = !isBackupInProgress && !isRestoreInProgress,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_export_local_backup")
                ) {
                    if (isBackupInProgress) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Exporting...", fontSize = 12.sp)
                    } else {
                        Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Backup", fontSize = 12.sp)
                    }
                }

                OutlinedButton(
                    onClick = onImportFileClick,
                    enabled = !isBackupInProgress && !isRestoreInProgress,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_import_local_backup")
                ) {
                    if (isRestoreInProgress) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restoring...", fontSize = 12.sp)
                    } else {
                        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import & Restore", fontSize = 12.sp)
                    }
                }
            }

            // Saved Backup Path Result Banner (when export succeeds)
            if (lastBackupResult != null) {
                Spacer(modifier = Modifier.height(12.dp))
                if (lastBackupResult.success) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("banner_backup_path_result")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Backup Saved Successfully!",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = onDismissResult,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Dismiss",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "SAVED BACKUP PATH:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))

                            // Exact File Path Container
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = lastBackupResult.absolutePath,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${lastBackupResult.accountsCount} accounts • ${lastBackupResult.transactionsCount} transactions included",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { onCopyPath(lastBackupResult.absolutePath) },
                                    modifier = Modifier.testTag("btn_copy_backup_path")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Copy Path", fontSize = 12.sp)
                                }
                                if (lastBackupResult.file != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = { onShareFile(lastBackupResult.file) },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                                        modifier = Modifier.testTag("btn_share_backup_file")
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Share File", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = lastBackupResult.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissResult, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Detected Backups List
            if (localBackups.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleBackupsExpanded() }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Detected Backups on Device (${localBackups.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Icon(
                        imageVector = if (isBackupsListExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isBackupsListExpanded) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        localBackups.forEach { backup ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = backup.name,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = LocalBackupManager.formatFileSize(backup.sizeBytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${backup.accountsCount} accounts • ${backup.transactionsCount} txns • ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(backup.timestamp))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = backup.absolutePath,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = { onCopyPath(backup.absolutePath) }
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Copy Path", fontSize = 11.sp)
                                        }

                                        TextButton(
                                            onClick = { onShareFile(backup.file) }
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Share", fontSize = 11.sp)
                                        }

                                        Spacer(modifier = Modifier.width(4.dp))
                                        Button(
                                            onClick = { onRestoreDetectedFile(backup) },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = ButtonDefaults.ButtonWithIconContentPadding
                                        ) {
                                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Restore", fontSize = 11.sp)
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
}
