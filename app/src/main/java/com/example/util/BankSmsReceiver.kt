package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

/**
 * BroadcastReceiver listening for real-time incoming bank SMS messages.
 */
class BankSmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return

        if (Telephony.Sms.Intents.SMS_RECEIVED_ACTION == intent.action) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            for (sms in messages) {
                val sender = sms.displayOriginatingAddress ?: ""
                val body = sms.displayMessageBody ?: ""
                val timestamp = sms.timestampMillis

                if (BankSmsParser.isBankSms(sender, body)) {
                    val parsed = BankSmsParser.parse(sender, body, timestamp)
                    if (parsed != null) {
                        // Notify listener or store pending detection
                        PendingSmsStore.addPending(parsed)
                    }
                }
            }
        }
    }
}

/**
 * In-memory pending buffer for incoming bank SMS transactions
 */
object PendingSmsStore {
    private val pendingTransactions = mutableListOf<ParsedBankTransaction>()
    var onTransactionReceived: ((ParsedBankTransaction) -> Unit)? = null

    fun addPending(transaction: ParsedBankTransaction) {
        synchronized(pendingTransactions) {
            pendingTransactions.add(0, transaction)
        }
        onTransactionReceived?.invoke(transaction)
    }

    fun getPending(): List<ParsedBankTransaction> {
        synchronized(pendingTransactions) {
            return pendingTransactions.toList()
        }
    }

    fun clear() {
        synchronized(pendingTransactions) {
            pendingTransactions.clear()
        }
    }
}
