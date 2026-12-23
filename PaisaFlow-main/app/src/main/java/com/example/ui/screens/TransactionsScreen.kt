package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryConstants
import com.example.data.model.Transaction
import com.example.data.model.TransactionType
import com.example.data.model.TransactionWithAccount
import com.example.ui.components.TransactionRow
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.util.CurrencyUtils

@Composable
fun TransactionsScreen(
    transactions: List<TransactionWithAccount>,
    searchQuery: String,
    typeFilter: TransactionType?,
    categoryFilter: String?,
    contactFilter: String = "",
    minAmountFilter: Double? = null,
    maxAmountFilter: Double? = null,
    isP2pOnlyFilter: Boolean = false,
    needsReasonOnlyFilter: Boolean = false,
    pendingReasonCount: Int = 0,
    p2pContacts: List<String> = emptyList(),
    onSearchChange: (String) -> Unit,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onContactFilterChange: (String) -> Unit = {},
    onAmountRangeChange: (Double?, Double?) -> Unit = { _, _ -> },
    onP2pOnlyChange: (Boolean) -> Unit = {},
    onNeedsReasonFilterChange: (Boolean) -> Unit = {},
    onClearAllFilters: () -> Unit = {},
    onAddTransactionClick: () -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    onDeleteTransactionClick: (Transaction) -> Unit,
    onDeleteMultipleTransactions: (List<Transaction>) -> Unit,
    modifier: Modifier = Modifier
) {
    var isSelectionMode by remember { mutableStateOf(false) }
    val selectedTxnIds = remember { mutableStateListOf<Long>() }
    var showContactFilterDialog by remember { mutableStateOf(false) }
    var showAmountFilterDialog by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }

    var isTypeDropdownExpanded by remember { mutableStateOf(false) }
    var isCategoryDropdownExpanded by remember { mutableStateOf(false) }
    var isContactDropdownExpanded by remember { mutableStateOf(false) }
    var isAmountDropdownExpanded by remember { mutableStateOf(false) }

    val activeCategories = remember(typeFilter) {
        if (typeFilter == TransactionType.CREDIT) {
            CategoryConstants.incomeCategories
        } else if (typeFilter == TransactionType.DEBIT) {
            CategoryConstants.expenseCategories
        } else {
            CategoryConstants.allCategories
        }
    }
    val incomingTotal = remember(transactions) {
        transactions.asSequence()
            .filter { it.transaction.type == TransactionType.CREDIT }
            .sumOf { it.transaction.amount }
    }
    val outgoingTotal = remember(transactions) {
        transactions.asSequence()
            .filter { it.transaction.type == TransactionType.DEBIT }
            .sumOf { it.transaction.amount }
    }
    val remainingTotal = incomingTotal - outgoingTotal
    val remainingColor = when {
        remainingTotal > 0.0 -> IncomeGreen
        remainingTotal < 0.0 -> ExpenseRed
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Scaffold(
        modifier = modifier.testTag("transactions_screen")
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 100.dp, start = 16.dp, end = 16.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "All Transactions",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Comprehensive record across all accounts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                                    text = "${selectedTxnIds.size} of ${transactions.size} selected",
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
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("delete_selected_txns_btn")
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

            // Search and optional filter controls
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search transactions") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear Search", modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("global_search_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                    IconButton(
                        onClick = { showFilters = !showFilters },
                        modifier = Modifier.testTag("transaction_filters_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = if (showFilters) "Hide filters" else "Show filters",
                            tint = if (showFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // =========================================================================
            // CLEAN COMPACT FILTER DROPDOWNS: Type, Category, Recipient/P2P, Amount
            // =========================================================================
            item {
                val isAnyFilterActive = searchQuery.isNotBlank() ||
                    typeFilter != null ||
                    categoryFilter != null ||
                    contactFilter.isNotBlank() ||
                    minAmountFilter != null ||
                    maxAmountFilter != null ||
                    isP2pOnlyFilter ||
                    needsReasonOnlyFilter

                val typeLabel = when (typeFilter) {
                    TransactionType.CREDIT -> "Credit (+)"
                    TransactionType.DEBIT -> "Debit (-)"
                    null -> "All Types"
                }

                val categoryLabel = categoryFilter ?: "All Categories"

                val contactLabel = when {
                    contactFilter.isNotBlank() -> contactFilter
                    isP2pOnlyFilter -> "P2P Only"
                    else -> "All Recipients"
                }

                val amountLabel = when {
                    minAmountFilter != null && maxAmountFilter != null ->
                        "₹${minAmountFilter.toInt()} - ₹${maxAmountFilter.toInt()}"
                    minAmountFilter != null -> "≥ ₹${minAmountFilter.toInt()}"
                    maxAmountFilter != null -> "≤ ₹${maxAmountFilter.toInt()}"
                    else -> "Any Amount"
                }

                AnimatedVisibility(visible = showFilters) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                    // Row 1: Type Dropdown & Category Dropdown
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transaction_type_filter_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 1. Type Filter Dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            FilterDropdownBox(
                                label = "Type",
                                selectedValue = typeLabel,
                                isActive = typeFilter != null,
                                isExpanded = isTypeDropdownExpanded,
                                onClick = { isTypeDropdownExpanded = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("txn_type_filter_dropdown")
                            )
                            DropdownMenu(
                                expanded = isTypeDropdownExpanded,
                                onDismissRequest = { isTypeDropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "All Types (Both)",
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
                                            "Credit (+) Income",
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
                                            "Debit (-) Expense",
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

                        // 2. Category Filter Dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            FilterDropdownBox(
                                label = "Category",
                                selectedValue = categoryLabel,
                                isActive = categoryFilter != null,
                                isExpanded = isCategoryDropdownExpanded,
                                onClick = { isCategoryDropdownExpanded = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("txn_category_filter_dropdown")
                            )
                            DropdownMenu(
                                expanded = isCategoryDropdownExpanded,
                                onDismissRequest = { isCategoryDropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "All Categories",
                                            fontWeight = if (categoryFilter == null) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    trailingIcon = if (categoryFilter == null) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    onClick = {
                                        onCategoryFilterChange(null)
                                        isCategoryDropdownExpanded = false
                                    }
                                )
                                activeCategories.forEach { cat ->
                                    val isSelected = categoryFilter == cat.name
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                cat.name,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = cat.icon,
                                                contentDescription = null,
                                                tint = cat.color,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        trailingIcon = if (isSelected) {
                                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        onClick = {
                                            onCategoryFilterChange(cat.name)
                                            isCategoryDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Row 2: Recipient/P2P Dropdown & Amount Range Dropdown
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 3. Recipient / P2P Filter Dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            FilterDropdownBox(
                                label = "Recipient / P2P",
                                selectedValue = contactLabel,
                                isActive = contactFilter.isNotBlank() || isP2pOnlyFilter,
                                isExpanded = isContactDropdownExpanded,
                                onClick = { isContactDropdownExpanded = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("txn_recipient_filter_dropdown")
                            )
                            DropdownMenu(
                                expanded = isContactDropdownExpanded,
                                onDismissRequest = { isContactDropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "All Recipients",
                                            fontWeight = if (contactFilter.isBlank() && !isP2pOnlyFilter) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    trailingIcon = if (contactFilter.isBlank() && !isP2pOnlyFilter) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    onClick = {
                                        onContactFilterChange("")
                                        onP2pOnlyChange(false)
                                        isContactDropdownExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "P2P Transfers Only",
                                            fontWeight = if (isP2pOnlyFilter && contactFilter.isBlank()) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    trailingIcon = if (isP2pOnlyFilter && contactFilter.isBlank()) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    onClick = {
                                        onP2pOnlyChange(!isP2pOnlyFilter)
                                        isContactDropdownExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Search Name / Phone...") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        isContactDropdownExpanded = false
                                        showContactFilterDialog = true
                                    }
                                )
                                if (p2pContacts.isNotEmpty()) {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    p2pContacts.forEach { contact ->
                                        val isSelected = contactFilter.equals(contact, ignoreCase = true)
                                        val hasDigits = contact.any { it.isDigit() }
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    contact,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (hasDigits) Icons.Default.Phone else Icons.Default.Person,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            trailingIcon = if (isSelected) {
                                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null,
                                            onClick = {
                                                onContactFilterChange(if (isSelected) "" else contact)
                                                isContactDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // 4. Amount Range Filter Dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            val hasAmountFilter = minAmountFilter != null || maxAmountFilter != null
                            FilterDropdownBox(
                                label = "Amount",
                                selectedValue = amountLabel,
                                isActive = hasAmountFilter,
                                isExpanded = isAmountDropdownExpanded,
                                onClick = { isAmountDropdownExpanded = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("txn_amount_filter_dropdown")
                            )
                            DropdownMenu(
                                expanded = isAmountDropdownExpanded,
                                onDismissRequest = { isAmountDropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "Any Amount",
                                            fontWeight = if (!hasAmountFilter) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    trailingIcon = if (!hasAmountFilter) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    onClick = {
                                        onAmountRangeChange(null, null)
                                        isAmountDropdownExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        val sel = minAmountFilter == null && maxAmountFilter == 500.0
                                        Text("Under ₹500", fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                                    },
                                    onClick = {
                                        onAmountRangeChange(null, 500.0)
                                        isAmountDropdownExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        val sel = minAmountFilter == 500.0 && maxAmountFilter == 2000.0
                                        Text("₹500 – ₹2,000", fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                                    },
                                    onClick = {
                                        onAmountRangeChange(500.0, 2000.0)
                                        isAmountDropdownExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        val sel = minAmountFilter == 2000.0 && maxAmountFilter == 10000.0
                                        Text("₹2,000 – ₹10,000", fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                                    },
                                    onClick = {
                                        onAmountRangeChange(2000.0, 10000.0)
                                        isAmountDropdownExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        val sel = minAmountFilter == 10000.0 && maxAmountFilter == null
                                        Text("Above ₹10,000", fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                                    },
                                    onClick = {
                                        onAmountRangeChange(10000.0, null)
                                        isAmountDropdownExpanded = false
                                    }
                                )
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                DropdownMenuItem(
                                    text = { Text("Custom Amount Range...") },
                                    onClick = {
                                        isAmountDropdownExpanded = false
                                        showAmountFilterDialog = true
                                    }
                                )
                            }
                        }
                    }

                    // Quick Filter Chip for Pending UPI Reasons
                    if (pendingReasonCount > 0 || needsReasonOnlyFilter) {
                        FilterChip(
                            selected = needsReasonOnlyFilter,
                            onClick = { onNeedsReasonFilterChange(!needsReasonOnlyFilter) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.EditNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (needsReasonOnlyFilter) {
                                        "Showing Pending Reasons ($pendingReasonCount)"
                                    } else {
                                        "Needs Reason ($pendingReasonCount)"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ),
                            modifier = Modifier.testTag("filter_needs_reason_chip")
                        )
                    }

                    // Active filter reset action if any filter is applied
                    if (isAnyFilterActive) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onClearAllFilters,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Reset All Filters",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                    }
                }
            }

            // Transaction Count Info & Icon-only Multi-Select Toggle Button in the appropriate position
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${transactions.size} TRANSACTIONS FOUND",
                        style = MaterialTheme.typography.labelSmall.copy(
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
                                .testTag("toggle_txn_selection_mode")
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

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("transaction_totals_summary"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Matched totals",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = IncomeGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Incoming",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IncomeGreen
                                    )
                                    Text(
                                        text = CurrencyUtils.formatInr(incomingTotal),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = IncomeGreen,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = ExpenseRed,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Outgoing",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ExpenseRed
                                    )
                                    Text(
                                        text = CurrencyUtils.formatInr(outgoingTotal),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = ExpenseRed,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Remaining",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = remainingColor
                            )
                            Text(
                                text = CurrencyUtils.formatInr(remainingTotal),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = remainingColor
                            )
                        }
                    }
                }
            }

            // List of Transactions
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
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No transactions matched your filters.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(onClick = onAddTransactionClick) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Transaction")
                            }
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
                        showAccountBadge = true,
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

    // Dialog for Filtering by Recipient Name or Contact Number
    if (showContactFilterDialog) {
        var tempContact by remember { mutableStateOf(contactFilter) }
        AlertDialog(
            onDismissRequest = { showContactFilterDialog = false },
            title = {
                Text("Filter by Name or Contact", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Search or filter P2P transactions by recipient name or phone number",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = tempContact,
                        onValueChange = { tempContact = it },
                        label = { Text("Recipient Name or Phone") },
                        placeholder = { Text("e.g. Rahul, Sneha, or 9876543210") },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null)
                        },
                        trailingIcon = {
                            if (tempContact.isNotBlank()) {
                                IconButton(onClick = { tempContact = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (p2pContacts.isNotEmpty()) {
                        Text(
                            "Or choose from recent:",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(p2pContacts) { c ->
                                FilterChip(
                                    selected = tempContact.equals(c, ignoreCase = true),
                                    onClick = { tempContact = c },
                                    label = { Text(c, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onContactFilterChange(tempContact.trim())
                        showContactFilterDialog = false
                    }
                ) {
                    Text("Apply Filter")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onContactFilterChange("")
                        showContactFilterDialog = false
                    }
                ) {
                    Text("Clear")
                }
            }
        )
    }

    // Dialog for Filtering by Amount Range
    if (showAmountFilterDialog) {
        var minText by remember {
            mutableStateOf(minAmountFilter?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
        }
        var maxText by remember {
            mutableStateOf(maxAmountFilter?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
        }

        AlertDialog(
            onDismissRequest = { showAmountFilterDialog = false },
            title = {
                Text("Filter by Amount (₹)", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        "Set minimum and/or maximum transaction amount to filter",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Quick presets
                    Text(
                        "Quick Presets:",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = minText == "" && maxText == "500",
                            onClick = { minText = ""; maxText = "500" },
                            label = { Text("< ₹500", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = minText == "500" && maxText == "2000",
                            onClick = { minText = "500"; maxText = "2000" },
                            label = { Text("500-2k", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = minText == "2000" && maxText == "10000",
                            onClick = { minText = "2000"; maxText = "10000" },
                            label = { Text("2k-10k", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = minText == "10000" && maxText == "",
                            onClick = { minText = "10000"; maxText = "" },
                            label = { Text("> 10k", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = minText,
                            onValueChange = { minText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Min Amount (₹)") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxText,
                            onValueChange = { maxText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Max Amount (₹)") },
                            placeholder = { Text("No limit") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val min = minText.toDoubleOrNull()
                        val max = maxText.toDoubleOrNull()
                        onAmountRangeChange(min, max)
                        showAmountFilterDialog = false
                    }
                ) {
                    Text("Apply Filter")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onAmountRangeChange(null, null)
                        showAmountFilterDialog = false
                    }
                ) {
                    Text("Clear")
                }
            }
        )
    }
}

/**
 * Clean, unified dropdown filter trigger box used across screens for a neat appearance.
 */
@Composable
fun FilterDropdownBox(
    label: String,
    selectedValue: String,
    isActive: Boolean,
    isExpanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = androidx.compose.foundation.BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = selectedValue,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = "Expand $label filter",
                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Compact, single-line filter box ensuring "All Types", "Income", and "Expenses"
 * fit seamlessly without wrapping or breaking lines.
 */
@Composable
fun SingleLineFilterBox(
    title: String,
    isSelected: Boolean,
    selectedColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) selectedColor.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            if (isSelected) 1.5.dp else 1.dp,
            if (isSelected) selectedColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .testTag("filter_box_${title.lowercase().replace(" ", "_")}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) selectedColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = if (isSelected) selectedColor else MaterialTheme.colorScheme.onSurface,
                minLines = 1,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

