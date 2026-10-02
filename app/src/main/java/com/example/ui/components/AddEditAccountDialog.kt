package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.data.model.PredefinedBank
import com.example.data.model.PredefinedBanks
import com.example.util.CurrencyUtils

import androidx.compose.material3.ExperimentalMaterial3Api

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AddEditAccountDialog(
    editingAccount: Account?,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        name: String,
        type: AccountType,
        initialBalance: Double,
        colorHex: String
    ) -> Unit
) {
    // 0 = Predefined Indian Banks, 1 = Add Manually
    var selectedTab by remember { mutableIntStateOf(if (editingAccount != null) 1 else 0) }

    // Manual / Common Form State
    var name by remember { mutableStateOf(editingAccount?.name ?: "") }
    var type by remember { mutableStateOf(editingAccount?.type ?: AccountType.BANK) }
    var initialBalanceText by remember {
        mutableStateOf(
            if (editingAccount != null) {
                if (editingAccount.initialBalance % 1.0 == 0.0) {
                    editingAccount.initialBalance.toInt().toString()
                } else {
                    editingAccount.initialBalance.toString()
                }
            } else "0"
        )
    }

    val colorOptions = listOf(
        "#004C8F", // HDFC Navy
        "#1E3A8A", // SBI Royal Blue
        "#B02A30", // ICICI Maroon
        "#97144D", // Axis Burgundy
        "#ED1C24", // Kotak Red
        "#047857", // Emerald Green
        "#0284C7", // Sky Blue
        "#7C3AED", // Purple
        "#D97706", // Amber
        "#475569"  // Slate
    )

    var selectedColorHex by remember {
        mutableStateOf(editingAccount?.colorHex ?: colorOptions.first())
    }

    // Predefined Banks Search & Selected Bank
    var searchQuery by remember { mutableStateOf("") }
    var selectedPredefinedBank by remember { mutableStateOf<PredefinedBank?>(null) }
    var bankAccountNickname by remember { mutableStateOf("") }
    var predefinedBankBalanceText by remember { mutableStateOf("0") }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    val filteredBanks = remember(searchQuery) {
        if (searchQuery.isBlank()) {
            PredefinedBanks.list
        } else {
            PredefinedBanks.list.filter { bank ->
                bank.name.contains(searchQuery, ignoreCase = true) ||
                bank.shortCode.contains(searchQuery, ignoreCase = true) ||
                bank.category.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (editingAccount == null) "Add Bank Account" else "Edit Account",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                if (editingAccount == null) {
                    Text(
                        text = "Choose from popular Indian banks or add your bank manually",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            ) {
                // If creating a new account, show Tabs (Predefined vs Manual)
                if (editingAccount == null) {
                    PrimaryTabRow(
                        selectedTabIndex = selectedTab,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Indian Banks", fontWeight = FontWeight.SemiBold) }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Add Manually", fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }

                if (selectedTab == 0 && editingAccount == null) {
                    // Predefined Indian Banks Selection View
                    if (selectedPredefinedBank == null) {
                        // Search bar
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search SBI, HDFC, ICICI, Axis...", fontSize = 13.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(24.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_predefined_banks"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "SELECT YOUR BANK (${filteredBanks.size} AVAILABLE)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filteredBanks, key = { it.id }) { bank ->
                                val bankColor = try {
                                    Color(android.graphics.Color.parseColor(bank.primaryColorHex))
                                } catch (e: Exception) {
                                    MaterialTheme.colorScheme.primary
                                }

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            selectedPredefinedBank = bank
                                            bankAccountNickname = bank.name
                                            selectedColorHex = bank.primaryColorHex
                                            type = AccountType.BANK
                                        }
                                        .testTag("bank_item_${bank.shortCode}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Bank Official Vector Logo
                                        BankLogoView(
                                            bank = bank,
                                            size = 38.dp
                                        )

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = bank.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                            Text(
                                                text = "${bank.category} • ${bank.tagline}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }

                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Select",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            item {
                                // Fallback option inside list
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedTab = 1 },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Can't find your bank? Add manually",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Selected Predefined Bank Setup View
                        val bank = selectedPredefinedBank!!
                        val bankColor = try {
                            Color(android.graphics.Color.parseColor(bank.primaryColorHex))
                        } catch (e: Exception) {
                            MaterialTheme.colorScheme.primary
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = bankColor.copy(alpha = 0.12f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, bankColor.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BankLogoView(
                                    bank = bank,
                                    size = 42.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bank.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = bank.tagline,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { selectedPredefinedBank = null }) {
                                    Text("Change")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = bankAccountNickname,
                            onValueChange = {
                                bankAccountNickname = it
                                errorMessage = null
                            },
                            label = { Text("Account Label / Name") },
                            placeholder = { Text("e.g. ${bank.name} - 4921") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("predefined_bank_nickname_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = predefinedBankBalanceText,
                            onValueChange = {
                                if (it.isEmpty() || it == "-" || it.matches(Regex("^-?\\d*\\.?\\d{0,2}$"))) {
                                    predefinedBankBalanceText = it
                                    errorMessage = null
                                }
                            },
                            label = { Text("Starting Balance") },
                            prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                            placeholder = { Text("0.00") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("predefined_bank_balance_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                } else {
                    // Manual Add / Edit Form View: Live Mnemonic & Indicator Preview
                    val previewMnemonic = generateAccountMnemonic(if (name.isNotBlank()) name else "My Account")
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AccountBrandBadge(
                                accountName = if (name.isNotBlank()) name else "My Account",
                                accountType = type,
                                colorHex = selectedColorHex,
                                size = 42.dp,
                                showUserIndicator = true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (name.isNotBlank()) name else "Account Name",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "USER MNEMONIC",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Mnemonic: \"$previewMnemonic\" • ${type.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            errorMessage = null
                        },
                        label = { Text("Account / Bank Name") },
                        placeholder = { Text("e.g. Canara Bank, Paytm Wallet, Cash") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_name_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Account Type",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AccountType.values().forEach { accType ->
                            FilterChip(
                                selected = type == accType,
                                onClick = { type = accType },
                                label = { Text(accType.displayName, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("account_type_${accType.name}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = initialBalanceText,
                        onValueChange = {
                            if (it.isEmpty() || it == "-" || it.matches(Regex("^-?\\d*\\.?\\d{0,2}$"))) {
                                initialBalanceText = it
                                errorMessage = null
                            }
                        },
                        label = { Text("Starting Balance") },
                        prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                        placeholder = { Text("0.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("initial_balance_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Card Accent Color",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        colorOptions.take(7).forEach { colorHex ->
                            val isSelected = selectedColorHex.equals(colorHex, ignoreCase = true)
                            val parsedColor = Color(android.graphics.Color.parseColor(colorHex))

                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(parsedColor)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColorHex = colorHex }
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedTab == 0 && editingAccount == null) {
                        // Predefined bank flow
                        val bank = selectedPredefinedBank
                        if (bank == null) {
                            errorMessage = "Please select a bank from the list or switch to Add Manually."
                            return@Button
                        }
                        val finalName = if (bankAccountNickname.trim().isNotEmpty()) {
                            bankAccountNickname.trim()
                        } else {
                            bank.name
                        }
                        val bal = CurrencyUtils.parseAmount(predefinedBankBalanceText) ?: 0.0
                        onSave(
                            0L,
                            finalName,
                            AccountType.BANK,
                            bal,
                            bank.primaryColorHex
                        )
                    } else {
                        // Manual form flow
                        if (name.trim().isEmpty()) {
                            errorMessage = "Account name cannot be empty."
                            return@Button
                        }
                        val bal = CurrencyUtils.parseAmount(initialBalanceText) ?: 0.0
                        onSave(
                            editingAccount?.id ?: 0L,
                            name.trim(),
                            type,
                            bal,
                            selectedColorHex
                        )
                    }
                },
                modifier = Modifier.testTag("save_account_button")
            ) {
                Text(if (editingAccount == null) "Create Bank Account" else "Save Changes")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        modifier = Modifier.testTag("add_edit_account_dialog")
    )
}
