package com.example.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.ExpenseRed
import com.example.ui.viewmodel.DeleteItemTarget
import com.example.util.CurrencyUtils

@Composable
fun DeleteConfirmationDialog(
    target: DeleteItemTarget?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    if (target == null) return

    val title = when (target) {
        is DeleteItemTarget.TargetTransaction -> "Delete Transaction?"
        is DeleteItemTarget.TargetAccount -> "Delete Account?"
        is DeleteItemTarget.TargetMultipleTransactions -> "Delete ${target.transactions.size} Transactions?"
        is DeleteItemTarget.TargetMultipleAccounts -> "Delete ${target.accounts.size} Bank Accounts?"
    }

    val message = when (target) {
        is DeleteItemTarget.TargetTransaction ->
            "Are you sure you want to delete this ${CurrencyUtils.formatInr(target.transaction.amount)} transaction (${target.transaction.category})? This will update the account and dashboard balances."
        is DeleteItemTarget.TargetAccount ->
            "Are you sure you want to delete the account '${target.account.name}'? All transactions associated with this account will also be permanently deleted."
        is DeleteItemTarget.TargetMultipleTransactions ->
            "Are you sure you want to delete ${target.transactions.size} selected transactions? This will update corresponding account balances."
        is DeleteItemTarget.TargetMultipleAccounts ->
            "Are you sure you want to delete ${target.accounts.size} selected bank accounts? All transactions associated with these accounts will also be permanently deleted."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text("Delete", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        modifier = Modifier.testTag("delete_confirmation_dialog")
    )
}
