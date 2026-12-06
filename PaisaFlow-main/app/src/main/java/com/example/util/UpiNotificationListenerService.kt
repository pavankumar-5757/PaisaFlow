package com.example.util

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.db.AppDatabase
import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.data.model.Transaction
import com.example.data.model.TransactionType
import com.example.data.repository.ExpenseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Collections

/**
 * Listens to real-time notifications posted by supported UPI apps on the user's device,
 * immediately records the transaction's date, time, amount, and UPI app used, and shows an
 * interactive notification prompting the user to enter the reason for the transaction.
 */
class UpiNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentProcessedKeys: MutableSet<String> =
        Collections.synchronizedSet(LinkedHashSet())

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val prefs = UpiTrackingPreferences(applicationContext)
        if (!prefs.isUpiAutoTrackEnabled || !prefs.isPackageEnabled(pkg)) return

        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val titleBig = extras.getCharSequence("android.title.big")?.toString().orEmpty()
        val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString().orEmpty()
        val infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString().orEmpty()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString() }
            .orEmpty()

        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
        val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val postTime = if (sbn.postTime > 0L) sbn.postTime else System.currentTimeMillis()

        val parsed = UpiNotificationParser.parse(
            packageName = pkg,
            title = titleBig.ifBlank { title },
            text = listOf(text, summaryText, infoText).filter { it.isNotBlank() }.joinToString(" "),
            bigText = bigText,
            subText = subText,
            textLines = textLines,
            timestamp = postTime,
            isOngoing = isOngoing,
            isGroupSummary = isGroupSummary
        ) ?: run {
            Log.d(TAG, "No completed transaction details in notification from $pkg")
            return
        }

        // Quick in-memory guard against notification updates / re-posts for the same event
        val dedupBucket = postTime / 60_000L
        val eventSignature = "${sbn.key}|${parsed.appOption.id}|${parsed.amount}|$dedupBucket"
        synchronized(recentProcessedKeys) {
            if (!recentProcessedKeys.add(eventSignature)) return
            if (recentProcessedKeys.size > 200) {
                val first = recentProcessedKeys.firstOrNull()
                if (first != null) recentProcessedKeys.remove(first)
            }
        }

        serviceScope.launch {
            try {
                recordAndPromptUpiTransaction(applicationContext, parsed, prefs)
            } catch (error: Exception) {
                synchronized(recentProcessedKeys) { recentProcessedKeys.remove(eventSignature) }
                Log.e(TAG, "Could not save a detected UPI transaction", error)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "UPI notification access connected")
    }

    override fun onListenerDisconnected() {
        Log.w(TAG, "UPI notification access disconnected")
        super.onListenerDisconnected()
    }

    companion object {
        private const val TAG = "PaisaFlowUpiTracker"

        internal suspend fun recordAndPromptUpiTransaction(
            context: Context,
            parsed: ParsedUpiNotification,
            prefs: UpiTrackingPreferences = UpiTrackingPreferences(context)
        ): Long {
            val db = AppDatabase.getDatabase(context.applicationContext, CoroutineScope(Dispatchers.IO))
            val repository = ExpenseRepository(db.accountDao(), db.transactionDao())

            // Database-level deduplication for the same amount + UPI app within 90 seconds
            val duplicate = repository.findRecentDuplicateUpiTransaction(
                amount = parsed.amount,
                paymentApp = parsed.appOption.name,
                timestamp = parsed.timestamp
            )
            if (duplicate != null) {
                return duplicate.id
            }

            val accounts = repository.allAccountsOnce()
            val resolvedAccountId = resolveTargetAccountId(accounts, parsed, prefs)
                ?: repository.insertAccount(
                    Account(
                        name = "Primary Bank Account",
                        type = AccountType.BANK,
                        initialBalance = 0.0,
                        colorHex = "#047857"
                    )
                )

            val initialCategory = if (parsed.payeeOrSender.isNotBlank()) {
                GeminiCategorySuggester.localClassify(parsed.payeeOrSender, parsed.type).category
            } else {
                if (parsed.type == TransactionType.CREDIT) "Other Income" else "Other Expense"
            }

            val txn = Transaction(
                accountId = resolvedAccountId,
                amount = parsed.amount,
                type = parsed.type,
                category = initialCategory,
                note = "",
                timestamp = parsed.timestamp,
                paymentApp = parsed.appOption.name,
                receiverContact = parsed.payeeOrSender,
                needsReason = true
            )

            val insertedId = repository.insertTransaction(txn)

            UpiNotificationHelper.showEnterReasonNotification(
                context = context.applicationContext,
                transactionId = insertedId,
                amount = parsed.amount,
                type = parsed.type,
                paymentApp = parsed.appOption.name,
                payeeOrSender = parsed.payeeOrSender,
                timestamp = parsed.timestamp
            )

            return insertedId
        }

        private fun resolveTargetAccountId(
            accounts: List<Account>,
            parsed: ParsedUpiNotification,
            prefs: UpiTrackingPreferences
        ): Long? {
            if (accounts.isEmpty()) return null

            if (!parsed.accountSnippet.isNullOrBlank()) {
                val matchedBySnippet = accounts.find {
                    it.name.contains(parsed.accountSnippet, ignoreCase = true)
                }
                if (matchedBySnippet != null) return matchedBySnippet.id
            }

            val preferredId = prefs.defaultUpiAccountId
            if (preferredId > 0L) {
                val preferred = accounts.find { it.id == preferredId }
                if (preferred != null) return preferred.id
            }

            return accounts.firstOrNull { it.type == AccountType.BANK }?.id
                ?: accounts.first().id
        }
    }
}
