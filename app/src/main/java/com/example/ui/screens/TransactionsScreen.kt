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
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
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
    p2pContacts: List<String> = emptyList(),
    onSearchChange: (String) -> Unit,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onContactFilterChange: (String) -> Unit = {},
    onAmountRangeChange: (Double?, Double?) -> Unit = { _, _ -> },
    onP2pOnlyChange: (Boolean) -> Unit = {},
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

    val activeCategories = remember(typeFilter) {
        if (typeFilter == TransactionType.CREDIT) {
            CategoryConstants.incomeCategories
        } else if (typeFilter == TransactionType.DEBIT) {
            CategoryConstants.expenseCategories
        } else {
            CategoryConstants.allCategories
        }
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
            // Header & Multi-selection toggle
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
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

                    if (transactions.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                isSelectionMode = !isSelectionMode
                                selectedTxnIds.clear()
                            },
                            modifier = Modifier.testTag("toggle_txn_selection_mode")
                        ) {
                            Icon(
                                imageVector = if (isSelectionMode) Icons.Default.Close else Icons.Default.Checklist,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isSelectionMode) "Done" else "Select",
                                fontWeight = FontWeight.Bold
                            )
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

            // Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search by contact, name, amount, notes...") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Search")
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear Search",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("global_search_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )
            }

            // =========================================================================
            // SINGLE-LINE TYPE FILTER BOXES: "Both (All)", "Credit (+)", "Debit (-)"
            // =========================================================================
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .testTag("transaction_type_filter_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1. Both / All Types Box
                    SingleLineFilterBox(
                        title = "Both (All)",
                        isSelected = typeFilter == null,
                        selectedColor = MaterialTheme.colorScheme.primary,
                        onClick = { onTypeFilterChange(null) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    // 2. Credit Box
                    SingleLineFilterBox(
                        title = "Credit (+)",
                        isSelected = typeFilter == TransactionType.CREDIT,
                        selectedColor = IncomeGreen,
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        onClick = { onTypeFilterChange(TransactionType.CREDIT) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    // 3. Debit Box
                    SingleLineFilterBox(
                        title = "Debit (-)",
                        isSelected = typeFilter == TransactionType.DEBIT,
                        selectedColor = ExpenseRed,
                        icon = Icons.AutoMirrored.Filled.TrendingDown,
                        onClick = { onTypeFilterChange(TransactionType.DEBIT) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }

            // =========================================================================
            // P2P & ADVANCED FILTER ROW: "P2P Only", "Filter by Name/Contact", "Filter by Amount"
            // =========================================================================
            item {
                val isAnyFilterActive = searchQuery.isNotBlank() ||
                        typeFilter != null ||
                        categoryFilter != null ||
                        contactFilter.isNotBlank() ||
                        minAmountFilter != null ||
                        maxAmountFilter != null ||
                        isP2pOnlyFilter

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // P2P Only Filter Chip
                    item {
                        FilterChip(
                            selected = isP2pOnlyFilter,
                            onClick = { onP2pOnlyChange(!isP2pOnlyFilter) },
                            label = { Text("P2P Only") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }

                    // Filter by Name / Contact Chip
                    item {
                        val hasContactFilter = contactFilter.isNotBlank()
                        FilterChip(
                            selected = hasContactFilter,
                            onClick = { showContactFilterDialog = true },
                            label = {
                                Text(
                                    if (hasContactFilter) "Recipient: $contactFilter"
                                    else "Filter by Name / Contact"
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            trailingIcon = {
                                if (hasContactFilter) {
                                    IconButton(
                                        onClick = { onContactFilterChange("") },
                                        modifier = Modifier.size(16.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove contact filter",
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        )
                    }

                    // Filter by Amount Chip
                    item {
                        val hasAmountFilter = minAmountFilter != null || maxAmountFilter != null
                        val amountText = when {
                            minAmountFilter != null && maxAmountFilter != null ->
                                "₹${minAmountFilter.toInt()} - ₹${maxAmountFilter.toInt()}"
                            minAmountFilter != null -> "≥ ₹${minAmountFilter.toInt()}"
                            maxAmountFilter != null -> "≤ ₹${maxAmountFilter.toInt()}"
                            else -> "Filter by Amount"
                        }
                        FilterChip(
                            selected = hasAmountFilter,
                            onClick = { showAmountFilterDialog = true },
                            label = { Text(amountText) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Payments,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            trailingIcon = {
                                if (hasAmountFilter) {
                                    IconButton(
                                        onClick = { onAmountRangeChange(null, null) },
                                        modifier = Modifier.size(16.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove amount filter",
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        )
                    }

                    // Clear / Reset All Filters
                    if (isAnyFilterActive) {
                        item {
                            TextButton(
                                onClick = onClearAllFilters,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Reset All",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }

            // Recent P2P Contacts / Recipients horizontal chip list (when available)
            if (p2pContacts.isNotEmpty()) {
                item {
                    Column {
                        Text(
                            text = "RECENT P2P RECIPIENTS / CONTACTS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                fontSize = 10.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(p2pContacts) { contact ->
                                val isSelected = contactFilter.equals(contact, ignoreCase = true)
                                val hasDigits = contact.any { it.isDigit() }
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) onContactFilterChange("")
                                        else onContactFilterChange(contact)
                                    },
                                    label = { Text(contact, fontSize = 11.sp) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (hasDigits) Icons.Default.Phone else Icons.Default.Person,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Category Filter Scroll Row
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = categoryFilter == null,
                            onClick = { onCategoryFilterChange(null) },
                            label = { Text("All Categories") }
                        )
                    }

                    items(activeCategories, key = { it.name }) { cat ->
                        FilterChip(
                            selected = categoryFilter == cat.name,
                            onClick = {
                                onCategoryFilterChange(if (categoryFilter == cat.name) null else cat.name)
                            },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            // Transaction Count Info
            item {
                Text(
                    text = "${transactions.size} TRANSACTIONS FOUND",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
