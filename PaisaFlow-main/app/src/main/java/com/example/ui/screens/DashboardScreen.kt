package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AccountWithBalance
import com.example.data.model.MonthlyAnalyticsReport
import com.example.data.model.PredefinedBanks
import com.example.data.model.Transaction
import com.example.data.model.TransactionWithAccount
import com.example.ui.components.AccountBrandBadge
import com.example.ui.components.SelectBalanceAccountsDialog
import com.example.ui.components.TransactionRow
import com.example.ui.components.UserProfileAvatar
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.util.CloudSyncStatus
import com.example.util.CurrencyUtils
import com.example.util.DateUtils
import com.example.util.GoogleUserProfile

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DashboardScreen(
    totalBalance: Double,
    accountsWithBal: List<AccountWithBalance>,
    recentTransactions: List<TransactionWithAccount>,
    monthlyReport: MonthlyAnalyticsReport?,
    isDarkTheme: Boolean?,
    isAppLockEnabled: Boolean,
    googleUser: GoogleUserProfile?,
    cloudSyncStatus: CloudSyncStatus,
    onToggleTheme: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onOpenCloudSync: () -> Unit,
    onAccountClick: (Long) -> Unit,
    onAddAccountClick: () -> Unit,
    onAddTransactionClick: () -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    onDeleteTransactionClick: (Transaction) -> Unit,
    onViewAllTransactions: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onSyncSmsClick: () -> Unit = {},
    selectedAccountsTotalBalance: Double = totalBalance,
    selectedBalanceAccountIds: Set<Long> = emptySet(),
    onToggleBalanceAccount: (Long) -> Unit = {},
    onSetBalanceAccounts: (Set<Long>) -> Unit = {},
    onSelectAllBalanceAccounts: () -> Unit = {},
    pendingReasonTransactions: List<TransactionWithAccount> = emptyList(),
    isUpiAutoTrackActive: Boolean = false,
    onOpenUpiIntegration: () -> Unit = {},
    onAddReasonClick: (Transaction) -> Unit = {},
    onViewPendingReasons: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val thisMonthIncome = monthlyReport?.totalIncome ?: 0.0
    val thisMonthExpense = monthlyReport?.totalExpense ?: 0.0

    var showSelectBalanceAccountsDialog by remember { mutableStateOf(false) }
    var isBalanceDropdownExpanded by remember { mutableStateOf(false) }
    val isBalanceFiltered = selectedBalanceAccountIds.isNotEmpty()
    val displayedBalance = if (isBalanceFiltered) selectedAccountsTotalBalance else totalBalance

    // Pair up accounts so each horizontal swipe displays exactly 2 bank accounts
    val accountPairs = remember(accountsWithBal) {
        accountsWithBal.chunked(2)
    }

    val displayRecentTransactions = remember(recentTransactions) {
        recentTransactions.take(8)
    }

    // Scroll state for dashboard
    val listState = rememberLazyListState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen")
    ) {
        // Compute height for total balance tile and individual bank accounts pager
        val viewportHeight = maxHeight
        val totalBalanceHeight = (viewportHeight * 0.16f).coerceIn(112.dp, 130.dp)
        val individualBanksHeight = (viewportHeight * 0.25f).coerceIn(160.dp, 215.dp)

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize(),
            contentPadding = PaddingValues(bottom = 90.dp, start = 16.dp, end = 16.dp, top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // App Header (Avatar top-left beside app name, greeting below app name)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        // User Avatar (Google profile picture beside app name, no alphabets)
                        UserProfileAvatar(
                            user = googleUser,
                            size = 46.dp,
                            onClick = onOpenCloudSync
                        )

                        Column {
                            Text(
                                text = "Paisa Flow",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )

                            val greetingName = remember(googleUser) {
                                if (googleUser != null && googleUser.displayName.isNotBlank()) {
                                    googleUser.displayName.trim()
                                } else {
                                    "User"
                                }
                            }

                            Text(
                                text = "Hello, $greetingName 👋",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // UPI Auto-Track status pill
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isUpiAutoTrackActive) {
                                IncomeGreen.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            },
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isUpiAutoTrackActive) {
                                    IncomeGreen.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                }
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onOpenUpiIntegration() }
                                .testTag("open_upi_integration_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = "UPI App Integration",
                                    tint = if (isUpiAutoTrackActive) IncomeGreen else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isUpiAutoTrackActive) "UPI On" else "UPI Sync",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isUpiAutoTrackActive) IncomeGreen else MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // Google Cloud Sync status badge
                        if (googleUser != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenCloudSync() }
                                    .testTag("open_cloud_sync_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = when (cloudSyncStatus) {
                                            is CloudSyncStatus.Syncing -> Icons.Default.Sync
                                            is CloudSyncStatus.Synced -> Icons.Default.CloudDone
                                            else -> Icons.Default.CloudSync
                                        },
                                        contentDescription = "Cloud Sync Status",
                                        tint = when (cloudSyncStatus) {
                                            is CloudSyncStatus.Synced -> IncomeGreen
                                            is CloudSyncStatus.Error -> ExpenseRed
                                            else -> MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = when (cloudSyncStatus) {
                                            is CloudSyncStatus.Syncing -> "Syncing"
                                            is CloudSyncStatus.Synced -> "Synced"
                                            is CloudSyncStatus.Error -> "Sync Error"
                                            is CloudSyncStatus.Idle -> "Cloud"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (cloudSyncStatus is CloudSyncStatus.Error) ExpenseRed else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // TILE 1: TOTAL BALANCE (ALL OR SELECTED BANK ACCOUNTS)
            // =========================================================================
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = totalBalanceHeight)
                        .testTag("total_balance_tile"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = totalBalanceHeight)
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.surfaceVariant
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = if (isBalanceFiltered) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                },
                                shape = RoundedCornerShape(22.dp)
                            )
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.Center
                        ) {
                            // Header Row: Label + Select Accounts Button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .background(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AccountBalance,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isBalanceFiltered) {
                                            "SELECTED BALANCE (${selectedBalanceAccountIds.size}/${accountsWithBal.size})"
                                        } else {
                                            "TOTAL BALANCE"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            letterSpacing = 1.1.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isBalanceFiltered) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        minLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("total_balance_label")
                                    )
                                }

                                if (accountsWithBal.isNotEmpty()) {
                                    Box {
                                        Surface(
                                            onClick = { isBalanceDropdownExpanded = true },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isBalanceFiltered) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                            },
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isBalanceFiltered) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                                }
                                            ),
                                            modifier = Modifier.testTag("select_balance_accounts_btn")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Tune,
                                                    contentDescription = "Filter bank accounts for total balance",
                                                    tint = if (isBalanceFiltered) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.primary
                                                    },
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = if (isBalanceFiltered) {
                                                        "${selectedBalanceAccountIds.size} of ${accountsWithBal.size}"
                                                    } else {
                                                        "All (${accountsWithBal.size})"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = if (isBalanceFiltered) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Icon(
                                                    imageVector = if (isBalanceDropdownExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = if (isBalanceFiltered) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }

                                        DropdownMenu(
                                            expanded = isBalanceDropdownExpanded,
                                            onDismissRequest = { isBalanceDropdownExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "All Accounts (${CurrencyUtils.formatInr(totalBalance, showDecimals = false)})",
                                                        fontWeight = if (!isBalanceFiltered) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.AccountBalance,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                },
                                                trailingIcon = if (!isBalanceFiltered) {
                                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                                } else null,
                                                onClick = {
                                                    onSelectAllBalanceAccounts()
                                                    isBalanceDropdownExpanded = false
                                                }
                                            )
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                            accountsWithBal.forEach { accWithBal ->
                                                val acc = accWithBal.account
                                                val isSelected = if (isBalanceFiltered) acc.id in selectedBalanceAccountIds else true
                                                val label = PredefinedBanks.getShortcut(acc.name, acc.type)
                                                DropdownMenuItem(
                                                    text = {
                                                        Column {
                                                            Text(
                                                                text = label,
                                                                fontWeight = if (acc.id in selectedBalanceAccountIds) FontWeight.Bold else FontWeight.Normal
                                                            )
                                                            Text(
                                                                text = CurrencyUtils.formatInr(accWithBal.currentBalance, showDecimals = false),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    },
                                                    leadingIcon = {
                                                        AccountBrandBadge(
                                                            accountName = acc.name,
                                                            accountType = acc.type,
                                                            colorHex = acc.colorHex,
                                                            size = 20.dp,
                                                            showUserIndicator = false
                                                        )
                                                    },
                                                    trailingIcon = if (isSelected) {
                                                        {
                                                            Icon(
                                                                imageVector = Icons.Default.Check,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    } else null,
                                                    onClick = {
                                                        onToggleBalanceAccount(acc.id)
                                                    }
                                                )
                                            }
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "Choose Accounts...",
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Tune,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                },
                                                onClick = {
                                                    isBalanceDropdownExpanded = false
                                                    showSelectBalanceAccountsDialog = true
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = CurrencyUtils.formatInr(displayedBalance),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 32.sp,
                                    letterSpacing = (-0.5).sp
                                ),
                                color = if (displayedBalance < 0) ExpenseRed else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                minLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("total_balance_text")
                            )

                            // Secondary line showing All Accounts comparison + quick Reset when filtered
                            AnimatedVisibility(visible = isBalanceFiltered) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "All ${accountsWithBal.size} accounts: ${CurrencyUtils.formatInr(totalBalance)}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("all_accounts_reference_balance")
                                    )
                                    Text(
                                        text = "Show All",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onSelectAllBalanceAccounts() }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                            .testTag("reset_balance_selection_btn")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================================
            // TILE 2: INDIVIDUAL BANK BALANCES (COVERING NEXT 1/4th VERTICAL SPACE, 2 ACCOUNTS PER SWIPE)
            // =========================================================================================
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                text = "BANK ACCOUNTS",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                minLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (accountPairs.size > 1) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "(${accountPairs.size} Pages)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    minLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            TextButton(
                                onClick = onSyncSmsClick,
                                modifier = Modifier.testTag("sync_sms_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sms,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Sync SMS",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    minLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            TextButton(
                                onClick = onAddAccountClick,
                                modifier = Modifier.testTag("add_account_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Add Bank",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    minLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (accountPairs.isEmpty()) {
                        // Empty state card
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(individualBanksHeight),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "No bank accounts added yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(onClick = onAddAccountClick) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Predefined Bank")
                                }
                            }
                        }
                    } else {
                        val pagerState = rememberPagerState(pageCount = { accountPairs.size })
                        val pagerFlingBehavior = PagerDefaults.flingBehavior(
                            state = pagerState,
                            snapAnimationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(individualBanksHeight)
                                .testTag("bank_accounts_pager"),
                            pageSpacing = 10.dp,
                            beyondViewportPageCount = 1,
                            flingBehavior = pagerFlingBehavior,
                            key = { pageIndex ->
                                val pair = accountPairs.getOrNull(pageIndex)
                                if (pair != null) {
                                    val id1 = pair.getOrNull(0)?.account?.id ?: 0L
                                    val id2 = pair.getOrNull(1)?.account?.id ?: -1L
                                    "${id1}_$id2"
                                } else {
                                    pageIndex
                                }
                            }
                        ) { pageIndex ->
                            val pair = accountPairs[pageIndex]

                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // First Bank Account in the pair
                                BankTileItem(
                                    accountWithBal = pair[0],
                                    onClick = { onAccountClick(pair[0].account.id) },
                                    isFilterActive = isBalanceFiltered,
                                    isIncludedInTotal = !isBalanceFiltered || pair[0].account.id in selectedBalanceAccountIds,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )

                                // Second Bank Account in the pair, or Add Bank card if odd count
                                if (pair.size > 1) {
                                    BankTileItem(
                                        accountWithBal = pair[1],
                                        onClick = { onAccountClick(pair[1].account.id) },
                                        isFilterActive = isBalanceFiltered,
                                        isIncludedInTotal = !isBalanceFiltered || pair[1].account.id in selectedBalanceAccountIds,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                } else {
                                    // Add shortcut placeholder
                                    AddBankTilePlaceholder(
                                        onClick = onAddAccountClick,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                            }
                        }

                        // Page Dots Indicator with smooth animated pill indicator
                        if (accountPairs.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(accountPairs.size) { iteration ->
                                    val isSelected = pagerState.currentPage == iteration
                                    val dotWidth by animateDpAsState(
                                        targetValue = if (isSelected) 16.dp else 6.dp,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        ),
                                        label = "dot_width"
                                    )
                                    val dotColor by animateColorAsState(
                                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                        animationSpec = tween(150),
                                        label = "dot_color"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 3.dp)
                                            .height(6.dp)
                                            .width(dotWidth)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // PENDING UPI REASONS BANNER (when auto-recorded UPI txns await reason)
            // =========================================================================
            if (pendingReasonTransactions.isNotEmpty()) {
                item {
                    val latest = pendingReasonTransactions.first().transaction
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_pending_upi_reasons_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .background(
                                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.EditNote,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "${pendingReasonTransactions.size} UPI Transaction${if (pendingReasonTransactions.size == 1) "" else "s"} Need Reason",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        Text(
                                            text = "${CurrencyUtils.formatInr(latest.amount)} via ${latest.paymentApp.ifBlank { "UPI" }} • ${DateUtils.formatDateTime(latest.timestamp)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onAddReasonClick(latest) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Enter Reason", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                if (pendingReasonTransactions.size > 1) {
                                    OutlinedButton(
                                        onClick = onViewPendingReasons,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("View All (${pendingReasonTransactions.size})", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // TILE 3: RECENT TRANSACTIONS (BELOW THE INDIVIDUAL BANK BALANCES)
            // =========================================================================
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RECENT TRANSACTIONS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (recentTransactions.isNotEmpty()) {
                        TextButton(
                            onClick = onViewAllTransactions,
                            modifier = Modifier.testTag("view_all_transactions_btn")
                        ) {
                            Text("View All", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Recent Transactions List
            if (recentTransactions.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No transactions recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(onClick = onAddTransactionClick) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Record Transaction")
                            }
                        }
                    }
                }
            } else {
                items(displayRecentTransactions, key = { it.transaction.id }) { txnWithAcc ->
                    TransactionRow(
                        txnWithAccount = txnWithAcc,
                        onClick = { onTransactionClick(txnWithAcc.transaction) },
                        onDeleteClick = { onDeleteTransactionClick(txnWithAcc.transaction) },
                        showAccountBadge = true
                    )
                }
            }
        }

        // Bottom Middle: QR Scanner option in Dashboard
        Surface(
            onClick = onOpenQrScanner,
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            tonalElevation = 6.dp,
            shadowElevation = 4.dp,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
                .testTag("dashboard_qr_scanner_btn")
        ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = "Scan UPI QR Code",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Scan UPI QR",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        if (showSelectBalanceAccountsDialog) {
            SelectBalanceAccountsDialog(
                accountsWithBal = accountsWithBal,
                selectedAccountIds = selectedBalanceAccountIds,
                onApply = { selectedIds -> onSetBalanceAccounts(selectedIds) },
                onDismiss = { showSelectBalanceAccountsDialog = false }
            )
        }
    }

/**
 * Individual Bank Account Tile for the 2-per-screen swipeable pager
 */
@Composable
fun BankTileItem(
    accountWithBal: AccountWithBalance,
    onClick: () -> Unit,
    isFilterActive: Boolean = false,
    isIncludedInTotal: Boolean = true,
    modifier: Modifier = Modifier
) {
    val account = accountWithBal.account
    val accColor = remember(account.colorHex) {
        try {
            Color(android.graphics.Color.parseColor(account.colorHex))
        } catch (_: Exception) {
            Color(0xFF6750A4)
        }
    }

    // Attempt to match predefined bank for short code badge
    val matchedPredefinedBank = remember(account.name) {
        PredefinedBanks.findByName(account.name)
    }

    val shortcutName = remember(account.name, account.type) {
        PredefinedBanks.getShortcut(account.name, account.type)
    }

    Card(
        onClick = onClick,
        modifier = modifier
            .alpha(if (isFilterActive && !isIncludedInTotal) 0.68f else 1f)
            .testTag("bank_tile_${account.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isFilterActive && isIncludedInTotal) 1.5.dp else 1.dp,
            color = if (isFilterActive && isIncludedInTotal) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isFilterActive && isIncludedInTotal) 2.dp else 1.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Header: Bank Badge & Type
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    AccountBrandBadge(
                        accountName = account.name,
                        accountType = account.type,
                        colorHex = account.colorHex,
                        size = 36.dp,
                        showUserIndicator = true
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isFilterActive && isIncludedInTotal) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Included in selected total balance",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(16.dp)
                                    .testTag("bank_tile_included_${account.id}")
                            )
                        }
                        Box(
                            modifier = Modifier
                                .background(
                                    if (matchedPredefinedBank != null) MaterialTheme.colorScheme.surfaceVariant
                                    else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (matchedPredefinedBank != null) {
                                    matchedPredefinedBank.shortCode
                                } else {
                                    "USER • ${account.type.displayName.substringBefore(" ")}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (matchedPredefinedBank != null) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                // Middle: Shortcut Bank Name
                Column {
                    Text(
                        text = shortcutName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Balance",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Bottom: Current Account Balance
                Text(
                    text = CurrencyUtils.formatInr(accountWithBal.currentBalance),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp
                    ),
                    color = if (accountWithBal.currentBalance < 0) ExpenseRed else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Placeholder card shown when there is an odd count of bank accounts
 */
@Composable
fun AddBankTilePlaceholder(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.testTag("add_bank_tile_placeholder"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Add Another Bank",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                minLines = 2,
                maxLines = 2,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Select Indian Bank",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
