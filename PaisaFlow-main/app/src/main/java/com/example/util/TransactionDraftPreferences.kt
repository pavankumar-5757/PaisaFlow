package com.example.util

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.CategoryConstants
import com.example.data.model.Transaction
import com.example.data.model.TransactionType
import org.json.JSONObject

data class TransactionDraft(
    val isSheetOpen: Boolean = false,
    val isOnHold: Boolean = false,
    val editingTransactionId: Long? = null,
    val formMode: String = "DEBIT", // "DEBIT", "CREDIT", "TRANSFER"
    val amountText: String = "",
    val selectedAccountId: Long = 0L,
    val selectedToAccountId: Long = 0L,
    val selectedCategory: String = CategoryConstants.expenseCategories.first().name,
    val selectedPaymentApp: String = "",
    val noteText: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val receiptImageUri: String? = null,
    val receiverContact: String = "",
    val userOverrodeCategory: Boolean = false,
    val needsReason: Boolean = false
) {
    fun hasUserContent(): Boolean {
        return editingTransactionId != null ||
            amountText.isNotBlank() ||
            noteText.isNotBlank() ||
            receiverContact.isNotBlank() ||
            !receiptImageUri.isNullOrBlank() ||
            selectedPaymentApp.isNotBlank() ||
            isOnHold
    }

    companion object {
        fun fromTransaction(transaction: Transaction): TransactionDraft {
            val mode = when {
                transaction.transferLinkedId != null || transaction.category == "Self Transfer" -> "TRANSFER"
                transaction.type == TransactionType.CREDIT -> "CREDIT"
                else -> "DEBIT"
            }
            val amtStr = if (transaction.amount % 1.0 == 0.0) {
                transaction.amount.toInt().toString()
            } else {
                transaction.amount.toString()
            }
            return TransactionDraft(
                isSheetOpen = true,
                isOnHold = true,
                editingTransactionId = transaction.id,
                formMode = mode,
                amountText = amtStr,
                selectedAccountId = transaction.accountId,
                selectedToAccountId = transaction.transferToAccountId ?: 0L,
                selectedCategory = transaction.category,
                selectedPaymentApp = transaction.paymentApp,
                noteText = transaction.note,
                timestamp = transaction.timestamp,
                receiptImageUri = transaction.receiptImageUri,
                receiverContact = transaction.receiverContact,
                userOverrodeCategory = true,
                needsReason = transaction.needsReason
            )
        }
    }
}

class TransactionDraftPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveDraft(draft: TransactionDraft) {
        val json = JSONObject().apply {
            put("isSheetOpen", draft.isSheetOpen)
            put("isOnHold", draft.isOnHold)
            if (draft.editingTransactionId != null) {
                put("editingTransactionId", draft.editingTransactionId)
            }
            put("formMode", draft.formMode)
            put("amountText", draft.amountText)
            put("selectedAccountId", draft.selectedAccountId)
            put("selectedToAccountId", draft.selectedToAccountId)
            put("selectedCategory", draft.selectedCategory)
            put("selectedPaymentApp", draft.selectedPaymentApp)
            put("noteText", draft.noteText)
            put("timestamp", draft.timestamp)
            if (!draft.receiptImageUri.isNullOrBlank()) {
                put("receiptImageUri", draft.receiptImageUri)
            }
            put("receiverContact", draft.receiverContact)
            put("userOverrodeCategory", draft.userOverrodeCategory)
            put("needsReason", draft.needsReason)
        }
        prefs.edit().putString(KEY_DRAFT_JSON, json.toString()).apply()
    }

    fun loadDraft(): TransactionDraft? {
        val raw = prefs.getString(KEY_DRAFT_JSON, null) ?: return null
        return try {
            val json = JSONObject(raw)
            val editingId = if (json.has("editingTransactionId") && !json.isNull("editingTransactionId")) {
                json.optLong("editingTransactionId", -1L).takeIf { it > 0L }
            } else {
                null
            }
            val receiptUri = if (json.has("receiptImageUri") && !json.isNull("receiptImageUri")) {
                json.optString("receiptImageUri").takeIf { it.isNotBlank() && it != "null" }
            } else {
                null
            }
            TransactionDraft(
                isSheetOpen = json.optBoolean("isSheetOpen", false),
                isOnHold = json.optBoolean("isOnHold", false),
                editingTransactionId = editingId,
                formMode = json.optString("formMode", "DEBIT"),
                amountText = json.optString("amountText", ""),
                selectedAccountId = json.optLong("selectedAccountId", 0L),
                selectedToAccountId = json.optLong("selectedToAccountId", 0L),
                selectedCategory = json.optString(
                    "selectedCategory",
                    CategoryConstants.expenseCategories.first().name
                ),
                selectedPaymentApp = json.optString("selectedPaymentApp", ""),
                noteText = json.optString("noteText", ""),
                timestamp = json.optLong("timestamp", System.currentTimeMillis()),
                receiptImageUri = receiptUri,
                receiverContact = json.optString("receiverContact", ""),
                userOverrodeCategory = json.optBoolean("userOverrodeCategory", false),
                needsReason = json.optBoolean("needsReason", false)
            )
        } catch (e: Exception) {
            null
        }
    }

    fun clearDraft() {
        prefs.edit().remove(KEY_DRAFT_JSON).apply()
    }

    companion object {
        private const val PREFS_NAME = "expense_tracker_transaction_draft_prefs"
        private const val KEY_DRAFT_JSON = "active_transaction_draft_json"
    }
}
