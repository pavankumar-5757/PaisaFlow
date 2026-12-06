package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.example.data.db.AppDatabase
import com.example.data.repository.ExpenseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles inline RemoteInput replies from the UPI transaction notification so the user can
 * record the reason for a UPI transaction without leaving their current screen.
 */
class UpiReasonReplyReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        if (intent.action != UpiNotificationHelper.ACTION_SUBMIT_REASON) return

        val transactionId = intent.getLongExtra(UpiNotificationHelper.EXTRA_TRANSACTION_ID, -1L)
        if (transactionId <= 0L) return

        val notificationId = intent.getIntExtra(
            UpiNotificationHelper.EXTRA_NOTIFICATION_ID,
            UpiNotificationHelper.notificationIdForTransaction(transactionId)
        )

        val remoteInput = RemoteInput.getResultsFromIntent(intent)
        val reason = remoteInput?.getCharSequence(UpiNotificationHelper.KEY_TEXT_REASON)
            ?.toString()
            ?.trim()
            .orEmpty()

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val db = AppDatabase.getDatabase(context.applicationContext, this)
                val repository = ExpenseRepository(db.accountDao(), db.transactionDao())
                val existing = repository.getTransactionById(transactionId)

                if (existing != null && reason.isNotBlank()) {
                    val suggestion = GeminiCategorySuggester.suggestCategory(
                        merchantOrDescription = reason,
                        transactionType = existing.type
                    )
                    repository.updateTransactionReason(
                        transactionId = transactionId,
                        reason = reason,
                        category = suggestion.category
                    )
                    UpiNotificationHelper.showReasonSavedConfirmation(
                        context = context.applicationContext,
                        notificationId = notificationId,
                        amount = existing.amount,
                        type = existing.type,
                        paymentApp = existing.paymentApp,
                        reason = reason,
                        category = suggestion.category
                    )
                } else if (existing != null) {
                    // Blank reply submitted: keep transaction recorded with needsReason = true
                    UpiNotificationHelper.showEnterReasonNotification(
                        context = context.applicationContext,
                        transactionId = existing.id,
                        amount = existing.amount,
                        type = existing.type,
                        paymentApp = existing.paymentApp,
                        payeeOrSender = existing.receiverContact,
                        timestamp = existing.timestamp
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
