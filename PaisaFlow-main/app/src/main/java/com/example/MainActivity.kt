package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.example.ui.ExpenseTrackerApp
import com.example.util.UpiNotificationHelper

class MainActivity : FragmentActivity() {

    private var pendingOpenReasonTxnId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            ExpenseTrackerApp(
                pendingOpenReasonTxnId = pendingOpenReasonTxnId,
                onConsumedOpenReasonTxn = { pendingOpenReasonTxnId = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val txnId = intent?.getLongExtra(UpiNotificationHelper.EXTRA_OPEN_REASON_TXN_ID, -1L) ?: -1L
        if (txnId > 0L) {
            pendingOpenReasonTxnId = txnId
            intent?.removeExtra(UpiNotificationHelper.EXTRA_OPEN_REASON_TXN_ID)
        }
    }
}