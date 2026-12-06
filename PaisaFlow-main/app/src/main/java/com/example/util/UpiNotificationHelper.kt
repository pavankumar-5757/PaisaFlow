package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.TransactionType

/**
 * Manages interactive notifications for auto-captured UPI transactions, allowing the user
 * to enter the transaction reason directly from the notification shade via RemoteInput
 * or tap to open the app.
 */
object UpiNotificationHelper {

    const val CHANNEL_ID = "upi_transaction_reason_channel"
    const val CHANNEL_NAME = "UPI Transaction Reason Prompts"
    const val CHANNEL_DESCRIPTION =
        "Prompts you to enter the reason whenever a transaction is completed in a supported UPI app."

    const val KEY_TEXT_REASON = "key_upi_transaction_reason"
    const val ACTION_SUBMIT_REASON = "com.example.action.SUBMIT_UPI_REASON"
    const val EXTRA_TRANSACTION_ID = "extra_upi_transaction_id"
    const val EXTRA_NOTIFICATION_ID = "extra_upi_notification_id"
    const val EXTRA_OPEN_REASON_TXN_ID = "extra_open_reason_transaction_id"

    private const val NOTIFICATION_ID_BASE = 20_000

    fun notificationIdForTransaction(transactionId: Long): Int {
        return NOTIFICATION_ID_BASE + ((transactionId and 0xFFFFL).toInt())
    }

    fun hasPostNotificationsPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
        if (enabledPackages.contains(context.packageName)) return true

        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val component = ComponentName(context, UpiNotificationListenerService::class.java)
        return flat.contains(component.flattenToString()) ||
            flat.contains(component.flattenToShortString())
    }

    fun buildNotificationListenerSettingsIntent(): Intent {
        return Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CHANNEL_DESCRIPTION
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun showEnterReasonNotification(
        context: Context,
        transactionId: Long,
        amount: Double,
        type: TransactionType,
        paymentApp: String,
        payeeOrSender: String = "",
        timestamp: Long = System.currentTimeMillis()
    ) {
        if (!hasPostNotificationsPermission(context)) return
        ensureChannel(context)

        val notificationId = notificationIdForTransaction(transactionId)
        val formattedAmount = CurrencyUtils.formatInr(amount)
        val actionVerb = if (type == TransactionType.CREDIT) "Received" else "Paid"
        val appLabel = paymentApp.ifBlank { "UPI" }

        val title = "$actionVerb $formattedAmount via $appLabel"
        val partyDetail = if (payeeOrSender.isNotBlank()) {
            val preposition = if (type == TransactionType.CREDIT) "From" else "To"
            "$preposition $payeeOrSender • "
        } else {
            ""
        }
        val timeStr = DateUtils.formatTimeOnly(timestamp)
        val contentText = "${partyDetail}Enter the reason for this transaction ($timeStr)"

        // Tap notification -> open app directly on this transaction
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_REASON_TXN_ID, transactionId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Inline Direct Reply -> submit reason without opening app
        val remoteInput = RemoteInput.Builder(KEY_TEXT_REASON)
            .setLabel("Reason (e.g. Lunch, Groceries, Cab)")
            .build()

        val replyIntent = Intent(context, UpiReasonReplyReceiver::class.java).apply {
            action = ACTION_SUBMIT_REASON
            putExtra(EXTRA_TRANSACTION_ID, transactionId)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            replyIntent,
            replyFlags
        )

        val replyAction = NotificationCompat.Action.Builder(
            R.drawable.ic_notification,
            "Enter Reason",
            replyPendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .build()

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$contentText\nRecorded on ${DateUtils.formatDateTime(timestamp)}. Reply here or tap to add later in Paisa Flow.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(replyAction)

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun showReasonSavedConfirmation(
        context: Context,
        notificationId: Int,
        amount: Double,
        type: TransactionType,
        paymentApp: String,
        reason: String,
        category: String
    ) {
        if (!hasPostNotificationsPermission(context)) return
        ensureChannel(context)

        val formattedAmount = CurrencyUtils.formatInr(amount)
        val sign = if (type == TransactionType.CREDIT) "+" else "-"
        val appLabel = paymentApp.ifBlank { "UPI" }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val confirmation = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Saved: $sign$formattedAmount • $category")
            .setContentText("\"$reason\" via $appLabel")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setAutoCancel(true)
            .setTimeoutAfter(4000L)
            .setContentIntent(contentPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, confirmation)
        } catch (_: SecurityException) {
            // Ignore
        }
    }

    fun cancelNotificationForTransaction(context: Context, transactionId: Long) {
        if (transactionId <= 0L) return
        try {
            NotificationManagerCompat.from(context).cancel(notificationIdForTransaction(transactionId))
        } catch (_: Exception) {
            // Ignore
        }
    }
}
