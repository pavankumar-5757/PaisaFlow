package com.example.util

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Telephony
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BankSmsReader {

    val SMS_PERMISSIONS = arrayOf(
        android.Manifest.permission.READ_SMS,
        android.Manifest.permission.RECEIVE_SMS
    )

    fun hasSmsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Reads inbox SMS messages and parses them into bank transactions.
     * @param maxMessages Maximum SMS messages to scan from inbox (e.g. 150)
     */
    suspend fun readBankSms(
        context: Context,
        maxMessages: Int = 200
    ): List<ParsedBankTransaction> = withContext(Dispatchers.IO) {
        if (!hasSmsPermission(context)) {
            return@withContext emptyList()
        }

        val results = mutableListOf<ParsedBankTransaction>()
        val uri: Uri = Telephony.Sms.Inbox.CONTENT_URI
        val projection = arrayOf(
            Telephony.Sms.Inbox._ID,
            Telephony.Sms.Inbox.ADDRESS,
            Telephony.Sms.Inbox.BODY,
            Telephony.Sms.Inbox.DATE
        )

        try {
            val cursor = context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${Telephony.Sms.Inbox.DATE} DESC"
            )

            cursor?.use {
                val addressCol = it.getColumnIndexOrThrow(Telephony.Sms.Inbox.ADDRESS)
                val bodyCol = it.getColumnIndexOrThrow(Telephony.Sms.Inbox.BODY)
                val dateCol = it.getColumnIndexOrThrow(Telephony.Sms.Inbox.DATE)

                var count = 0
                while (it.moveToNext() && count < maxMessages) {
                    count++
                    val address = it.getString(addressCol) ?: ""
                    val body = it.getString(bodyCol) ?: ""
                    val date = it.getLong(dateCol)

                    val parsed = BankSmsParser.parse(
                        sender = address,
                        body = body,
                        timestamp = date
                    )
                    if (parsed != null) {
                        results.add(parsed)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        results
    }
}
