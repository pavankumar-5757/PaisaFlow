package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.util.CategorySuggestion
import com.example.util.GeminiCategorySuggester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import coil.compose.AsyncImage
import com.example.data.model.AccountWithBalance
import com.example.data.model.CategoryConstants
import com.example.data.model.PaymentAppConstants
import com.example.data.model.Transaction
import com.example.data.model.TransactionType
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.util.CurrencyUtils
import com.example.util.DateUtils
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditTransactionSheet(
    accounts: List<AccountWithBalance>,
    editingTransaction: Transaction?,
    preselectedAccountId: Long?,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        accountId: Long,
        amount: Double,
        type: TransactionType,
        category: String,
        note: String,
        timestamp: Long,
        paymentApp: String,
        receiptImageUri: String?,
        receiverContact: String
    ) -> Unit,
    onSaveTransfer: (
        fromAccountId: Long,
        toAccountId: Long,
        amount: Double,
        note: String,
        timestamp: Long,
        paymentApp: String,
        receiptImageUri: String?
    ) -> Unit = { _, _, _, _, _, _, _ -> }
) {
    val editKey = editingTransaction?.id ?: -1L

    val initialMode = if (editingTransaction?.transferLinkedId != null || editingTransaction?.category == "Self Transfer") {
        FormTransactionMode.TRANSFER
    } else if (editingTransaction?.type == TransactionType.CREDIT) {
        FormTransactionMode.CREDIT
    } else {
        FormTransactionMode.DEBIT
    }

    var formMode by remember(editKey) { mutableStateOf(initialMode) }

    var type by remember(editKey, formMode) {
        mutableStateOf(
            if (formMode == FormTransactionMode.CREDIT) TransactionType.CREDIT else TransactionType.DEBIT
        )
    }

    var amountText by remember(editKey) {
        mutableStateOf(
            if (editingTransaction != null) {
                if (editingTransaction.amount % 1.0 == 0.0) {
                    editingTransaction.amount.toInt().toString()
                } else {
                    editingTransaction.amount.toString()
                }
            } else ""
        )
    }

    val defaultAccId = editingTransaction?.accountId
        ?: preselectedAccountId
        ?: accounts.firstOrNull()?.account?.id
        ?: 0L

    var selectedAccountId by remember(editKey) { mutableLongStateOf(defaultAccId) }

    val defaultToAccId = editingTransaction?.transferToAccountId
        ?: accounts.firstOrNull { it.account.id != defaultAccId }?.account?.id
        ?: accounts.getOrNull(1)?.account?.id
        ?: defaultAccId

    var selectedToAccountId by remember(editKey) { mutableLongStateOf(defaultToAccId) }

    val initialCat = editingTransaction?.category ?: if (formMode == FormTransactionMode.TRANSFER) {
        "Self Transfer"
    } else if (type == TransactionType.DEBIT) {
        CategoryConstants.expenseCategories.first().name
    } else {
        CategoryConstants.incomeCategories.first().name
    }

    var selectedCategory by remember(editKey) { mutableStateOf(initialCat) }
    var selectedPaymentApp by remember(editKey) { mutableStateOf(editingTransaction?.paymentApp ?: "") }
    var noteText by remember(editKey) { mutableStateOf(editingTransaction?.note ?: "") }
    var timestamp by remember(editKey) { mutableLongStateOf(editingTransaction?.timestamp ?: System.currentTimeMillis()) }
    var receiptImageUri by remember(editKey) { mutableStateOf(editingTransaction?.receiptImageUri) }
    var receiverContact by remember(editKey) { mutableStateOf(editingTransaction?.receiverContact ?: "") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            receiptImageUri = uri.toString()
        }
    }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    val categories = if (type == TransactionType.DEBIT) {
        CategoryConstants.expenseCategories
    } else {
        CategoryConstants.incomeCategories
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val view = LocalView.current
    val isImeVisible = WindowInsets.isImeVisible

    var isNotesFocused by remember { mutableStateOf(false) }
    var isAmountFocused by remember { mutableStateOf(false) }
    var lastTypingOrFocusTime by remember { mutableLongStateOf(0L) }
    var showDiscardConfirmDialog by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    var isAiSuggesting by remember { mutableStateOf(false) }
    var aiSuggestedCategory by remember { mutableStateOf<CategorySuggestion?>(null) }
    var lastAnalyzedText by remember { mutableStateOf("") }
    var userOverrodeCategory by remember { mutableStateOf(editingTransaction != null) }

    fun triggerGeminiCategorization(force: Boolean = false) {
        val query = noteText.trim().ifBlank { receiverContact.trim() }
        if (query.length < 2) {
            aiSuggestedCategory = null
            return
        }
        if (!force && query.equals(lastAnalyzedText, ignoreCase = true)) {
            return
        }
        lastAnalyzedText = query
        isAiSuggesting = true
        coroutineScope.launch {
            try {
                val suggestion = GeminiCategorySuggester.suggestCategory(
                    merchantOrDescription = query,
                    transactionType = type
                )
                aiSuggestedCategory = suggestion
                if (!userOverrodeCategory && formMode != FormTransactionMode.TRANSFER) {
                    selectedCategory = suggestion.category
                }
            } finally {
                isAiSuggesting = false
            }
        }
    }

    // Auto-suggest when merchant/note or recipient changes (debounced by 600ms)
    LaunchedEffect(noteText, receiverContact, type) {
        val query = noteText.trim().ifBlank { receiverContact.trim() }
        if (query.length >= 3 && !query.equals(lastAnalyzedText, ignoreCase = true)) {
            delay(600)
            triggerGeminiCategorization()
        }
    }

    // Check if the form is active (user has entered any data, selected custom options, or is editing an existing transaction)
    val isFormActive by remember(
        editingTransaction,
        amountText,
        noteText,
        receiverContact,
        receiptImageUri,
        selectedCategory,
        initialCat,
        selectedPaymentApp,
        selectedAccountId,
        defaultAccId,
        formMode,
        initialMode
    ) {
        derivedStateOf {
            editingTransaction != null ||
                amountText.isNotBlank() ||
                noteText.isNotBlank() ||
                receiverContact.isNotBlank() ||
                receiptImageUri != null ||
                selectedPaymentApp.isNotBlank() ||
                selectedCategory != initialCat ||
                selectedAccountId != defaultAccId ||
                formMode != initialMode
        }
    }

    // Modal bottom sheet state that intercepts swipe-to-dismiss gestures and prompts confirmation if form is active
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { targetValue ->
            if (targetValue == SheetValue.Hidden) {
                if (isFormActive) {
                    // Accidental or deliberate swipe down: prevent direct dismissal and prompt "Are you sure?" confirmation dialog!
                    showDiscardConfirmDialog = true
                    false
                } else {
                    true
                }
            } else {
                true
            }
        }
    )

    // Consumes downward scroll deltas and downward flings when the form is active,
    // so that scrolling up to the top of the form or fast swiping NEVER triggers the parent
    // ModalBottomSheet's swipe-to-dismiss behavior.
    val disableSwipeNestedScroll = remember(isFormActive) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                // If form is active and there's remaining downward scroll, consume it completely
                return if (isFormActive && available.y > 0f) {
                    Offset(0f, available.y)
                } else {
                    Offset.Zero
                }
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                // If form is active and there's downward fling, consume it to prevent dismissing
                return if (isFormActive && available.y > 0f) {
                    Velocity(0f, available.y)
                } else {
                    Velocity.Zero
                }
            }
        }
    }

    val dismissKeyboardOnly: () -> Unit = {
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        isNotesFocused = false
        isAmountFocused = false
        lastTypingOrFocusTime = 0L
    }

    val dismissSheetOrConfirm: () -> Unit = {
        if (isFormActive) {
            showDiscardConfirmDialog = true
        } else {
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (isFormActive) {
                showDiscardConfirmDialog = true
            } else {
                onDismiss()
            }
        },
        sheetState = sheetState,
        dragHandle = null,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = false
        ),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("add_edit_transaction_sheet")
    ) {
        // When typing in notes or amount, back button ONLY hides the keyboard and clears focus; does not discard
        BackHandler(enabled = true) {
            val recentlyActive = (System.currentTimeMillis() - lastTypingOrFocusTime) < 1200L
            if (isNotesFocused || isAmountFocused || recentlyActive || isImeVisible) {
                dismissKeyboardOnly()
            } else {
                dismissSheetOrConfirm()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .nestedScroll(disableSwipeNestedScroll)
                .verticalScroll(rememberScrollState())
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = if (editingTransaction == null) "Add Transaction" else "Edit Transaction",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isFormActive) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Swipe-to-dismiss disabled while editing",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { dismissSheetOrConfirm() },
                    modifier = Modifier.testTag("close_transaction_sheet_button")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Date & Time Selection - Top of Page, Center Aligned
            val context = LocalContext.current
            val cal = remember(timestamp) {
                Calendar.getInstance().apply { timeInMillis = timestamp }
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    onClick = {
                        val year = cal.get(Calendar.YEAR)
                        val month = cal.get(Calendar.MONTH)
                        val day = cal.get(Calendar.DAY_OF_MONTH)

                        DatePickerDialog(context, { _, selectedYear, selectedMonth, selectedDay ->
                            val currentHour = cal.get(Calendar.HOUR_OF_DAY)
                            val currentMinute = cal.get(Calendar.MINUTE)

                            TimePickerDialog(context, { _, selectedHour, selectedMinute ->
                                val newCal = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, selectedYear)
                                    set(Calendar.MONTH, selectedMonth)
                                    set(Calendar.DAY_OF_MONTH, selectedDay)
                                    set(Calendar.HOUR_OF_DAY, selectedHour)
                                    set(Calendar.MINUTE, selectedMinute)
                                    set(Calendar.SECOND, 0)
                                }
                                timestamp = newCal.timeInMillis
                            }, currentHour, currentMinute, false).show()

                        }, year, month, day).show()
                    },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.testTag("select_transaction_date_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Date",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${DateUtils.formatDateOnly(timestamp)} • ${DateUtils.formatTimeOnly(timestamp)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Change Time",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Segmented Debit / Credit / Transfer Switch
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                SegmentedButton(
                    selected = formMode == FormTransactionMode.DEBIT,
                    onClick = {
                        formMode = FormTransactionMode.DEBIT
                        type = TransactionType.DEBIT
                        if (CategoryConstants.expenseCategories.none { it.name == selectedCategory }) {
                            selectedCategory = CategoryConstants.expenseCategories.first().name
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = ExpenseRed.copy(alpha = 0.18f),
                        activeContentColor = ExpenseRed,
                        activeBorderColor = ExpenseRed
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("type_debit_btn")
                ) {
                    Text(
                        text = "Debit\n(Expense)",
                        fontWeight = FontWeight.SemiBold,
                        minLines = 1,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp
                    )
                }

                SegmentedButton(
                    selected = formMode == FormTransactionMode.CREDIT,
                    onClick = {
                        formMode = FormTransactionMode.CREDIT
                        type = TransactionType.CREDIT
                        if (CategoryConstants.incomeCategories.none { it.name == selectedCategory }) {
                            selectedCategory = CategoryConstants.incomeCategories.first().name
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = IncomeGreen.copy(alpha = 0.18f),
                        activeContentColor = IncomeGreen,
                        activeBorderColor = IncomeGreen
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("type_credit_btn")
                ) {
                    Text(
                        text = "Credit\n(Income)",
                        fontWeight = FontWeight.SemiBold,
                        minLines = 1,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp
                    )
                }

                SegmentedButton(
                    selected = formMode == FormTransactionMode.TRANSFER,
                    onClick = {
                        formMode = FormTransactionMode.TRANSFER
                        type = TransactionType.DEBIT
                        selectedCategory = "Self Transfer"
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        activeBorderColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("type_transfer_btn")
                ) {
                    Text(
                        text = "Transfer\n(Between)",
                        fontWeight = FontWeight.SemiBold,
                        minLines = 1,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Amount Input with ₹ Prefix
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    lastTypingOrFocusTime = System.currentTimeMillis()
                    if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                        amountText = input
                        errorMessage = null
                    }
                },
                label = { Text("Amount (Indian Rupee)") },
                prefix = {
                    Text(
                        "₹ ",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (type == TransactionType.CREDIT) IncomeGreen else ExpenseRed
                    )
                },
                placeholder = { Text("0.00") },
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged {
                        isAmountFocused = it.isFocused
                        if (it.isFocused) lastTypingOrFocusTime = System.currentTimeMillis()
                    }
                    .testTag("transaction_amount_input"),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (type == TransactionType.CREDIT) IncomeGreen else ExpenseRed,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (formMode == FormTransactionMode.TRANSFER) {
                // Transfer Mode: Source Account
                Text(
                    text = "Transfer From Account",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    accounts.forEach { accWithBal ->
                        val acc = accWithBal.account
                        val isSelected = selectedAccountId == acc.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedAccountId = acc.id },
                            leadingIcon = {
                                AccountBrandBadge(
                                    accountName = acc.name,
                                    accountType = acc.type,
                                    colorHex = acc.colorHex,
                                    size = 18.dp,
                                    showUserIndicator = false
                                )
                            },
                            label = {
                                Text(
                                    text = "${acc.name} (${CurrencyUtils.formatInr(accWithBal.currentBalance, showDecimals = false)})",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("transfer_from_account_${acc.id}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Transfer indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.SyncAlt,
                        contentDescription = "Transfer between accounts",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Transfer Mode: Destination Account
                Text(
                    text = "Transfer To Account",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    accounts.forEach { accWithBal ->
                        val acc = accWithBal.account
                        val isSelected = selectedToAccountId == acc.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedToAccountId = acc.id },
                            leadingIcon = {
                                AccountBrandBadge(
                                    accountName = acc.name,
                                    accountType = acc.type,
                                    colorHex = acc.colorHex,
                                    size = 18.dp,
                                    showUserIndicator = false
                                )
                            },
                            label = {
                                Text(
                                    text = "${acc.name} (${CurrencyUtils.formatInr(accWithBal.currentBalance, showDecimals = false)})",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.testTag("transfer_to_account_${acc.id}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Transfer Note
                OutlinedTextField(
                    value = noteText,
                    onValueChange = {
                        noteText = it
                        lastTypingOrFocusTime = System.currentTimeMillis()
                    },
                    label = { Text("Transfer Note / Remarks (Optional)") },
                    placeholder = { Text("e.g. Monthly savings, Emergency fund") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged {
                            isNotesFocused = it.isFocused
                            if (it.isFocused) lastTypingOrFocusTime = System.currentTimeMillis()
                        }
                        .testTag("transaction_notes_input"),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )
            } else {
                // Normal Account Selection
                Text(
                    text = "Select Account",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    accounts.forEach { accWithBal ->
                        val acc = accWithBal.account
                        val isSelected = selectedAccountId == acc.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedAccountId = acc.id },
                            leadingIcon = {
                                AccountBrandBadge(
                                    accountName = acc.name,
                                    accountType = acc.type,
                                    colorHex = acc.colorHex,
                                    size = 18.dp,
                                    showUserIndicator = false
                                )
                            },
                            label = {
                                Text(
                                    text = acc.name,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("select_account_${acc.id}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Merchant / Note / Description input field with Gemini auto-suggest
                OutlinedTextField(
                    value = noteText,
                    onValueChange = {
                        noteText = it
                        lastTypingOrFocusTime = System.currentTimeMillis()
                    },
                    label = { Text("Merchant / Description / Note") },
                    placeholder = { Text("e.g. Swiggy, Uber, Starbucks, Amazon, Rent") },
                    singleLine = false,
                    maxLines = 2,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        keyboardType = KeyboardType.Text,
                        autoCorrectEnabled = true
                    ),
                    trailingIcon = {
                        if (isAiSuggesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            IconButton(
                                onClick = { triggerGeminiCategorization(force = true) },
                                modifier = Modifier.testTag("ai_suggest_trailing_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Suggest Category with Gemini",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged {
                            isNotesFocused = it.isFocused
                            if (it.isFocused) lastTypingOrFocusTime = System.currentTimeMillis()
                        }
                        .testTag("transaction_notes_input"),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )

                // Gemini Category Suggestion Live Banner
                AnimatedVisibility(visible = isAiSuggesting || aiSuggestedCategory != null) {
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_suggestion_banner"),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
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
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (isAiSuggesting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Gemini is analyzing category...",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else if (aiSuggestedCategory != null) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = "Gemini Suggestion",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = if (aiSuggestedCategory!!.isAiGenerated) "Gemini Suggests:" else "Smart Suggestion:",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = aiSuggestedCategory!!.category,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (aiSuggestedCategory!!.reasoning.isNotBlank()) {
                                                Text(
                                                    text = aiSuggestedCategory!!.reasoning,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                if (!isAiSuggesting && aiSuggestedCategory != null) {
                                    if (selectedCategory != aiSuggestedCategory!!.category) {
                                        Button(
                                            onClick = {
                                                selectedCategory = aiSuggestedCategory!!.category
                                                userOverrodeCategory = false
                                            },
                                            modifier = Modifier
                                                .height(32.dp)
                                                .testTag("ai_apply_category_btn"),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                "Apply",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "Selected",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Category Selection Grid Header with Gemini action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { triggerGeminiCategorization(force = true) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("ai_suggest_category_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Gemini Auto-Categorize",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Gemini Suggest",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val isSelected = selectedCategory == cat.name
                        val isAiMatch = cat.name == aiSuggestedCategory?.category
                        Surface(
                            onClick = {
                                selectedCategory = cat.name
                                userOverrodeCategory = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                cat.color.copy(alpha = 0.2f)
                            } else if (isAiMatch) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                            border = androidx.compose.foundation.BorderStroke(
                                width = if (isSelected || isAiMatch) 1.5.dp else 1.dp,
                                color = if (isSelected) cat.color else if (isAiMatch) MaterialTheme.colorScheme.primary else Color.Transparent
                            ),
                            modifier = Modifier.testTag("category_chip_${cat.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isAiMatch && !isSelected) Icons.Default.AutoAwesome else cat.icon,
                                    contentDescription = cat.name,
                                    tint = if (isAiMatch && !isSelected) MaterialTheme.colorScheme.primary else cat.color,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected || isAiMatch) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (isAiMatch) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = "AI",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Payment App / Mode Selector
            Text(
                text = "Payment App / Method (Optional)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentAppConstants.popularApps.forEach { appInfo ->
                    val isSelected = selectedPaymentApp == appInfo.name
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedPaymentApp = if (isSelected) "" else appInfo.name
                        },
                        label = {
                            Text(
                                text = appInfo.name,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        modifier = Modifier.testTag("pay_app_chip_${appInfo.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Screenshot Attachment of payment (Completely Optional) - placed below Payment App
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ),
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = if (receiptImageUri != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Payment Screenshot / Receipt (Optional)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (receiptImageUri != null) {
                            IconButton(
                                onClick = { receiptImageUri = null },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove Screenshot",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (receiptImageUri != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = receiptImageUri,
                                contentDescription = "Payment Screenshot",
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Screenshot attached",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Optional receipt proof stored",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("Change", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("attach_screenshot_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Attach Payment Screenshot (Optional)",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            // P2P Receiver / Contact Details (when P2P category is selected or transfer)
            AnimatedVisibility(visible = selectedCategory.contains("P2P", ignoreCase = true) || formMode == FormTransactionMode.TRANSFER) {
                val hasDigits = receiverContact.any { it.isDigit() }
                Column {
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = receiverContact,
                        onValueChange = { receiverContact = it },
                        label = {
                            Text(
                                if (selectedCategory.contains("P2P", ignoreCase = true))
                                    "Recipient Name or Contact Number *"
                                else
                                    "Recipient Name or Contact Number"
                            )
                        },
                        placeholder = { Text("Contact number, or name if contact unavailable") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (hasDigits) Icons.Default.Phone else Icons.Default.Person,
                                contentDescription = if (hasDigits) "Contact Number" else "Recipient Name",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            if (receiverContact.isNotBlank()) {
                                IconButton(onClick = { receiverContact = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear Recipient",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            keyboardType = KeyboardType.Text
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("p2p_receiver_contact_input"),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        supportingText = {
                            Text(
                                text = "Enter phone number, or recipient's name if contact number is not available",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Save Transaction Button
            Button(
                onClick = {
                    val amt = CurrencyUtils.parseAmount(amountText)
                    if (amt == null || amt <= 0.0) {
                        errorMessage = "Please enter a valid amount greater than ₹0."
                        return@Button
                    }
                    if (formMode == FormTransactionMode.TRANSFER) {
                        if (selectedAccountId == 0L || selectedToAccountId == 0L) {
                            errorMessage = "Please select both from and to accounts."
                            return@Button
                        }
                        if (selectedAccountId == selectedToAccountId) {
                            errorMessage = "From and To accounts must be different."
                            return@Button
                        }
                        onSaveTransfer(
                            selectedAccountId,
                            selectedToAccountId,
                            amt,
                            noteText,
                            timestamp,
                            selectedPaymentApp,
                            receiptImageUri
                        )
                    } else {
                        if (selectedAccountId == 0L) {
                            errorMessage = "Please select or create an account."
                            return@Button
                        }
                        if (editingTransaction == null && selectedCategory.contains("P2P", ignoreCase = true) && receiverContact.trim().isBlank() && noteText.trim().isBlank()) {
                            errorMessage = "For P2P transactions, please enter the recipient's name or contact number."
                            return@Button
                        }
                        onSave(
                            editingTransaction?.id ?: 0L,
                            selectedAccountId,
                            amt,
                            type,
                            selectedCategory,
                            noteText,
                            timestamp,
                            selectedPaymentApp,
                            receiptImageUri,
                            receiverContact
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_transaction_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = when (formMode) {
                        FormTransactionMode.CREDIT -> IncomeGreen
                        FormTransactionMode.DEBIT -> ExpenseRed
                        FormTransactionMode.TRANSFER -> MaterialTheme.colorScheme.primary
                    }
                )
            ) {
                Text(
                    text = when {
                        editingTransaction != null -> "Update Transaction"
                        formMode == FormTransactionMode.TRANSFER -> "Record Transfer"
                        formMode == FormTransactionMode.CREDIT -> "Add Credit Transaction"
                        else -> "Add Debit Transaction"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }

    // "Are you sure?" confirmation dialog before discarding transaction details
    if (showDiscardConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Warning",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Are you sure?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.testTag("discard_dialog_title")
                )
            },
            text = {
                Text(
                    text = if (editingTransaction != null) {
                        "Are you sure you want to discard your changes to this transaction?"
                    } else {
                        "Are you sure you want to discard this transaction? Any entered details will be lost."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirmDialog = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_discard_button")
                ) {
                    Text(
                        "Discard",
                        minLines = 1,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showDiscardConfirmDialog = false },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("cancel_discard_button")
                ) {
                    Text(
                        "Keep Editing",
                        minLines = 1,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            },
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.testTag("discard_transaction_dialog")
        )
    }
}

enum class FormTransactionMode {
    DEBIT,
    CREDIT,
    TRANSFER
}
