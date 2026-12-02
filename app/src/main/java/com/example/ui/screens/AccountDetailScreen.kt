package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Account
import com.example.data.model.AccountWithBalance
import com.example.data.model.PredefinedBanks
import com.example.data.model.Transaction
import com.example.data.model.TransactionType
import com.example.data.model.TransactionWithAccount
import com.example.ui.components.AccountBrandBadge
import com.example.ui.components.TransactionRow
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.util.CurrencyUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDetailScreen(
    accountWithBal: AccountWithBalance?,
    transactions: List<TransactionWithAccount>,
    typeFilter: TransactionType?,
    searchQuery: String,
    onBackClick: () -> Unit,
    onEditAccountClick: (Account) -> Unit,
    onDeleteAccountClick: (Account) -> Unit,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onSearchChange: (String) -> Unit,
    onAddTransactionClick: (Long) -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    onDeleteTransactionClick: (Transaction) -> Unit,
    onDeleteMultipleTransactions: (List<Transaction>) -> Unit,
    modifier: Modifier = Modifier
) {
    if (accountWithBal == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("Account not found.")
        }
        return
    }

    val account = accountWithBal.account
    val shortcutName = remember(account.name, account.type) {
        PredefinedBanks.getShortcut(account.name, account.type)
    }
    val accColor = try {
        Color(android.graphics.Color.parseColor(account.colorHex))
    } catch (e: Exception) {
        MaterialTheme.colorScheme.primary
    }

    var isSelectionMode by remember { mutableStateOf(false) }
    val selectedTxnIds = remember { mutableStateListOf<Long>() }
    var isTypeDropdownExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = shortcutName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("account_detail_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onEditAccountClick(account) },
                        modifier = Modifier.testTag("edit_account_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Account"
                        )
                    }
                    IconButton(
                        onClick = { onDeleteAccountClick(account) },
                        modifier = Modifier.testTag("delete_account_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete Account",
                            tint = ExpenseRed
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (!isSelectionMode) {
                FloatingActionButton(
                    onClick = { onAddTransactionClick(account.id) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("account_add_transaction_fab")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Transaction",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        },
        modifier = modifier.testTag("account_detail_screen")
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 100.dp, start = 16.dp, end = 16.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Account Balance Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.5.dp,
                        accColor.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        // Bank / Mnemonic Account Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                AccountBrandBadge(
                                    accountName = account.name,
                                    accountType = account.type,
                                    colorHex = account.colorHex,
                                    size = 46.dp,
                                    showUserIndicator = true
                                )
                                Column {
                                    Text(
                                        text = shortcutName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val isPredefined = PredefinedBanks.findByName(account.name) != null
                                    Text(
                                        text = if (isPredefined) "Official Indian Bank" else "Custom Account",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPredefined) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accColor.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = account.type.displayName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "CURRENT BALANCE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = CurrencyUtils.formatInr(accountWithBal.currentBalance),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 34.sp
                            ),
                            color = if (accountWithBal.currentBalance < 0) ExpenseRed else MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        // Inflow / Outflow metrics for this account
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                .weight(1f)
                                .background(IncomeGreen.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                            ) {
                                Text(
                                    text = "Total Inflow",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    minLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = CurrencyUtils.formatInr(accountWithBal.totalCredits),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = IncomeGreen,
                                    maxLines = 1,
                                    minLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Column(
                                modifier = Modifier
                                .weight(1f)
                                .background(ExpenseRed.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                            ) {
                                Text(
                                    text = "Total Outflow",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    minLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = CurrencyUtils.formatInr(accountWithBal.totalDebits),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ExpenseRed,
                                    maxLines = 1,
                                    minLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (account.initialBalance != 0.0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Starting Balance: ${CurrencyUtils.formatInr(account.initialBalance)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Search Bar & Filter Chips
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search transactions in notes / category...") },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_txns_search_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Clean Type Filter Dropdown
                    val typeLabel = when (typeFilter) {
                        TransactionType.CREDIT -> "Income (+)"
                        TransactionType.DEBIT -> "Expenses (-)"
                        null -> "All Transactions (${accountWithBal.transactionCount})"
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_type_filter_row")
                    ) {
                        FilterDropdownBox(
                            label = "Filter Transactions by Type",
                            selectedValue = typeLabel,
                            isActive = typeFilter != null,
                            isExpanded = isTypeDropdownExpanded,
                            onClick = { isTypeDropdownExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_type_filter_dropdown")
                        )
                        DropdownMenu(
                            expanded = isTypeDropdownExpanded,
                            onDismissRequest = { isTypeDropdownExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "All Transactions (${accountWithBal.transactionCount})",
                                        fontWeight = if (typeFilter == null) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = if (typeFilter == null) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    onTypeFilterChange(null)
                                    isTypeDropdownExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Income (Credits +)",
                                        fontWeight = if (typeFilter == TransactionType.CREDIT) FontWeight.Bold else FontWeight.Normal,
                                        color = IncomeGreen
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.TrendingUp,
                                        contentDescription = null,
                                        tint = IncomeGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = if (typeFilter == TransactionType.CREDIT) {
                                    { Icon(Icons.Default.Check, contentDescription = null, tint = IncomeGreen, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    onTypeFilterChange(TransactionType.CREDIT)
                                    isTypeDropdownExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Expenses (Debits -)",
                                        fontWeight = if (typeFilter == TransactionType.DEBIT) FontWeight.Bold else FontWeight.Normal,
                                        color = ExpenseRed
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.TrendingDown,
                                        contentDescription = null,
                                        tint = ExpenseRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = if (typeFilter == TransactionType.DEBIT) {
                                    { Icon(Icons.Default.Check, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    onTypeFilterChange(TransactionType.DEBIT)
                                    isTypeDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Transaction History Header & Icon-Only Multi-Select Action
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TRANSACTION HISTORY",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (transactions.isNotEmpty()) {
                        Surface(
                            onClick = {
                                isSelectionMode = !isSelectionMode
                                selectedTxnIds.clear()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelectionMode) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            },
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelectionMode) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("account_toggle_txn_selection_mode")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isSelectionMode) Icons.Default.Close else Icons.Default.Checklist,
                                    contentDescription = if (isSelectionMode) "Exit selection mode" else "Select transactions",
                                    tint = if (isSelectionMode) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Multi-Select Action Banner
            if (isSelectionMode) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = {
                                        if (selectedTxnIds.size == transactions.size) {
                                            selectedTxnIds.clear()
                                        } else {
                                            selectedTxnIds.clear()
                                            selectedTxnIds.addAll(transactions.map { it.transaction.id })
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (selectedTxnIds.size == transactions.size) "Deselect All" else "Select All",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Text(
                                    text = "${selectedTxnIds.size} selected",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }

                            Button(
                                onClick = {
                                    val selectedTxns = transactions
                                        .filter { selectedTxnIds.contains(it.transaction.id) }
                                        .map { it.transaction }
                                    onDeleteMultipleTransactions(selectedTxns)
                                },
                                enabled = selectedTxnIds.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ExpenseRed,
                                    disabledContainerColor = ExpenseRed.copy(alpha = 0.3f)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Delete (${selectedTxnIds.size})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Transactions List
            if (transactions.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No transactions found for this account.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Tap the + button below to add your first transaction.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            } else {
                items(transactions, key = { it.transaction.id }) { txnWithAcc ->
                    val isSelected = selectedTxnIds.contains(txnWithAcc.transaction.id)
                    TransactionRow(
                        txnWithAccount = txnWithAcc,
                        onClick = {
                            if (isSelectionMode) {
                                if (isSelected) {
                                    selectedTxnIds.remove(txnWithAcc.transaction.id)
                                } else {
                                    selectedTxnIds.add(txnWithAcc.transaction.id)
                                }
                            } else {
                                onTransactionClick(txnWithAcc.transaction)
                            }
                        },
                        onDeleteClick = { onDeleteTransactionClick(txnWithAcc.transaction) },
                        showAccountBadge = false,
                        isSelected = isSelected,
                        isSelectionMode = isSelectionMode,
                        onToggleSelect = {
                            if (isSelected) {
                                selectedTxnIds.remove(txnWithAcc.transaction.id)
                            } else {
                                selectedTxnIds.add(txnWithAcc.transaction.id)
                            }
                        }
                    )
                }
            }
        }
    }
}
