package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.data.model.Transaction
import com.example.data.model.TransactionType
import com.example.data.repository.ExpenseRepository
import com.example.util.LocalBackupManager
import com.example.util.UpiNotificationHelper
import com.example.util.UpiNotificationListenerService
import com.example.util.UpiNotificationParser
import com.example.util.UpiReasonReplyReceiver
import com.example.util.UpiTrackingPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpiIntegrationTest {

    private var testDb: AppDatabase? = null

    @Before
    fun setUpTestDb() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        testDb = db
        AppDatabase.setTestInstance(db)
    }

    @After
    fun tearDownTestDb() {
        AppDatabase.setTestInstance(null)
        testDb?.close()
        testDb = null
    }

    @Test
    fun `parser detects Google Pay debit notification with payee and account snippet`() {
        val ts = 1786963200000L
        val parsed = UpiNotificationParser.parse(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Paid ₹350.00 to Starbucks",
            text = "Paid using HDFC Bank ••••4321",
            timestamp = ts
        )
        assertNotNull(parsed)
        assertEquals("Google Pay", parsed!!.appOption.name)
        assertEquals(350.0, parsed.amount, 0.001)
        assertEquals(TransactionType.DEBIT, parsed.type)
        assertEquals("Starbucks", parsed.payeeOrSender)
        assertEquals("4321", parsed.accountSnippet)
        assertEquals(ts, parsed.timestamp)
    }

    @Test
    fun `parser detects PhonePe Paytm BHIM CRED and Amazon Pay transactions`() {
        val phonepe = UpiNotificationParser.parse(
            packageName = "com.phonepe.app",
            title = "Payment Successful",
            text = "Paid ₹1,250 to Swiggy via PhonePe UPI"
        )
        assertNotNull(phonepe)
        assertEquals("PhonePe", phonepe!!.appOption.name)
        assertEquals(1250.0, phonepe.amount, 0.001)
        assertEquals(TransactionType.DEBIT, phonepe.type)
        assertEquals("Swiggy", phonepe.payeeOrSender)

        val paytmCredit = UpiNotificationParser.parse(
            packageName = "net.one97.paytm",
            title = "Money Received",
            text = "Received Rs. 800.50 from Rohan Verma"
        )
        assertNotNull(paytmCredit)
        assertEquals("Paytm", paytmCredit!!.appOption.name)
        assertEquals(800.5, paytmCredit.amount, 0.001)
        assertEquals(TransactionType.CREDIT, paytmCredit.type)
        assertEquals("Rohan Verma", paytmCredit.payeeOrSender)

        val bhim = UpiNotificationParser.parse(
            packageName = "in.org.npci.upiapp",
            title = "Transaction Successful",
            text = "Paid ₹95.00 to Metro Rail"
        )
        assertNotNull(bhim)
        assertEquals("BHIM UPI", bhim!!.appOption.name)
        assertEquals(95.0, bhim.amount, 0.001)

        val cred = UpiNotificationParser.parse(
            packageName = "com.dreamplug.androidapp",
            title = "Payment successful",
            text = "Paid ₹2,499 to Airtel via CRED UPI"
        )
        assertNotNull(cred)
        assertEquals("CRED", cred!!.appOption.name)
        assertEquals(2499.0, cred.amount, 0.001)

        val amazon = UpiNotificationParser.parse(
            packageName = "in.amazon.mShop.android.shopping",
            title = "Amazon Pay UPI",
            text = "Paid ₹649.00 using Amazon Pay UPI"
        )
        assertNotNull(amazon)
        assertEquals("Amazon Pay", amazon!!.appOption.name)
        assertEquals(649.0, amazon.amount, 0.001)
    }

    @Test
    fun `parser detects WhatsApp Pay payments while ignoring regular WhatsApp chats`() {
        val chatMsg = UpiNotificationParser.parse(
            packageName = "com.whatsapp",
            title = "Rahul",
            text = "Hey I paid ₹500 for dinner yesterday"
        )
        assertNull(chatMsg)

        val waPay = UpiNotificationParser.parse(
            packageName = "com.whatsapp",
            title = "Payments",
            text = "You sent ₹500.00 to Rahul"
        )
        assertNotNull(waPay)
        assertEquals("WhatsApp Pay", waPay!!.appOption.name)
        assertEquals(500.0, waPay.amount, 0.001)
        assertEquals(TransactionType.DEBIT, waPay.type)
        assertEquals("Rahul", waPay.payeeOrSender)
    }

    @Test
    fun `parser rejects failed pending collect requests promos OTPs and unsupported apps`() {
        // Failed payment
        assertNull(
            UpiNotificationParser.parse(
                packageName = "com.google.android.apps.nbu.paisa.user",
                title = "Payment failed",
                text = "Your payment of ₹500 to Swiggy failed"
            )
        )
        // Collect request
        assertNull(
            UpiNotificationParser.parse(
                packageName = "com.phonepe.app",
                title = "Collect Request",
                text = "Amit has requested ₹400 from you. Pay now"
            )
        )
        // Promotional cashback offer
        assertNull(
            UpiNotificationParser.parse(
                packageName = "net.one97.paytm",
                title = "Win up to ₹1000 cashback!",
                text = "Pay ₹199 to unlock your scratch card"
            )
        )
        // Ongoing / group summary
        assertNull(
            UpiNotificationParser.parse(
                packageName = "com.google.android.apps.nbu.paisa.user",
                title = "Paid ₹100",
                text = "Paid ₹100 to Cafe",
                isOngoing = true
            )
        )
        // Unsupported app
        assertNull(
            UpiNotificationParser.parse(
                packageName = "com.unknown.chat.app",
                title = "Paid ₹100",
                text = "Paid ₹100"
            )
        )
    }

    @Test
    fun `upi tracking preferences persists master toggle default account and disabled packages`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = UpiTrackingPreferences(context)

        prefs.isUpiAutoTrackEnabled = false
        assertFalse(prefs.isUpiAutoTrackEnabled)
        prefs.isUpiAutoTrackEnabled = true
        assertTrue(prefs.isUpiAutoTrackEnabled)

        prefs.defaultUpiAccountId = 42L
        assertEquals(42L, prefs.defaultUpiAccountId)

        assertTrue(prefs.isPackageEnabled("com.phonepe.app"))
        prefs.setPackageEnabled("com.phonepe.app", false)
        assertFalse(prefs.isPackageEnabled("com.phonepe.app"))
        prefs.setPackageEnabled("com.phonepe.app", true)
        assertTrue(prefs.isPackageEnabled("com.phonepe.app"))
    }

    @Test
    fun `upi transaction records immediately posts reason notification and handles deferred or inline reason`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val db = AppDatabase.getDatabase(app, CoroutineScope(Dispatchers.IO))
        val repo = ExpenseRepository(db.accountDao(), db.transactionDao())
        repo.clearAllData()

        val hdfcId = repo.insertAccount(
            Account(
                name = "HDFC Bank (XX4321)",
                type = AccountType.BANK,
                initialBalance = 10000.0
            )
        )

        val ts = 1786963200000L
        val parsed = UpiNotificationParser.parse(
            packageName = "com.google.android.apps.nbu.paisa.user",
            title = "Paid ₹350.00 to Starbucks",
            text = "Paid using HDFC Bank ••••4321",
            timestamp = ts
        )!!

        val txnId = UpiNotificationListenerService.recordAndPromptUpiTransaction(app, parsed)
        assertTrue(txnId > 0L)

        // 1. Immediately recorded in DB with date/time, amount, UPI app, and needsReason = true
        val recorded = repo.getTransactionById(txnId)
        assertNotNull(recorded)
        assertEquals(hdfcId, recorded!!.accountId)
        assertEquals(350.0, recorded.amount, 0.001)
        assertEquals(ts, recorded.timestamp)
        assertEquals("Google Pay", recorded.paymentApp)
        assertEquals("", recorded.note)
        assertTrue(recorded.needsReason)

        // 2. Duplicate notification within 90s does not create a second transaction
        val dupId = UpiNotificationListenerService.recordAndPromptUpiTransaction(app, parsed)
        assertEquals(txnId, dupId)
        assertEquals(1, repo.allTransactionsOnce().size)

        // 3. Interactive notification with RemoteInput ("Enter Reason") was posted
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        val notifId = UpiNotificationHelper.notificationIdForTransaction(txnId)
        val postedNotif = shadowNm.getNotification(notifId)
        assertNotNull(postedNotif)
        val actions = NotificationCompat.getActionCount(postedNotif!!)
        assertEquals(1, actions)
        val replyAction = NotificationCompat.getAction(postedNotif, 0)
        assertEquals("Enter Reason", replyAction?.title.toString())
        assertTrue((replyAction?.remoteInputs?.size ?: 0) > 0)

        // 4. Simulate user entering reason from the notification RemoteInput
        val replyIntent = Intent(app, UpiReasonReplyReceiver::class.java).apply {
            action = UpiNotificationHelper.ACTION_SUBMIT_REASON
            putExtra(UpiNotificationHelper.EXTRA_TRANSACTION_ID, txnId)
            putExtra(UpiNotificationHelper.EXTRA_NOTIFICATION_ID, notifId)
        }
        val remoteInput = RemoteInput.Builder(UpiNotificationHelper.KEY_TEXT_REASON).build()
        val resultsBundle = Bundle().apply {
            putCharSequence(UpiNotificationHelper.KEY_TEXT_REASON, "Coffee and lunch")
        }
        RemoteInput.addResultsToIntent(arrayOf(remoteInput), replyIntent, resultsBundle)

        val receiver = UpiReasonReplyReceiver()
        receiver.onReceive(app, replyIntent)

        // Wait briefly for goAsync IO coroutine to commit
        var updated: Transaction? = null
        repeat(20) {
            val candidate = repo.getTransactionById(txnId)
            if (candidate != null && !candidate.needsReason) {
                updated = candidate
                return@repeat
            }
            kotlinx.coroutines.delay(50)
        }

        assertNotNull(updated)
        assertEquals("Coffee and lunch", updated!!.note)
        assertEquals("Food & Dining", updated!!.category)
        assertFalse(updated!!.needsReason)
    }

    @Test
    fun `deferred reason workflow preserves pending transaction and updates later in app`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val db = AppDatabase.getDatabase(app, CoroutineScope(Dispatchers.IO))
        val repo = ExpenseRepository(db.accountDao(), db.transactionDao())
        repo.clearAllData()

        val ts = 1786970000000L
        val parsed = UpiNotificationParser.parse(
            packageName = "com.phonepe.app",
            title = "Payment Successful",
            text = "Paid ₹285.00 to Uber India",
            timestamp = ts
        )!!

        // User ignores notification; transaction is still recorded in Room with needsReason = true
        val txnId = UpiNotificationListenerService.recordAndPromptUpiTransaction(app, parsed)
        val pendingTxn = repo.getTransactionById(txnId)
        assertNotNull(pendingTxn)
        assertTrue(pendingTxn!!.needsReason)
        assertEquals("PhonePe", pendingTxn.paymentApp)
        assertEquals(285.0, pendingTxn.amount, 0.001)
        assertEquals(ts, pendingTxn.timestamp)

        // User opens app later and enters the reason
        repo.updateTransactionReason(
            transactionId = txnId,
            reason = "Cab ride to airport",
            category = "Transport & Fuel"
        )

        val completed = repo.getTransactionById(txnId)
        assertNotNull(completed)
        assertFalse(completed!!.needsReason)
        assertEquals("Cab ride to airport", completed.note)
        assertEquals("Transport & Fuel", completed.category)
    }

    @Test
    fun `local backup preserves needsReason flag across export and restore`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = ExpenseRepository(db.accountDao(), db.transactionDao())
            val acc = Account(id = 1L, name = "SBI", type = AccountType.BANK, initialBalance = 5000.0)
            val txn = Transaction(
                id = 10L,
                accountId = 1L,
                amount = 420.0,
                type = TransactionType.DEBIT,
                category = "Other Expense",
                note = "",
                timestamp = 1786963200000L,
                paymentApp = "Google Pay",
                needsReason = true
            )
            val json = LocalBackupManager.buildBackupJsonPayload(listOf(acc), listOf(txn))
            val result = LocalBackupManager.restoreFromJsonString(json, repo)
            assertTrue(result.success)
            val restored = repo.allTransactionsOnce().first()
            assertEquals("Google Pay", restored.paymentApp)
            assertTrue(restored.needsReason)
        } finally {
            db.close()
        }
    }
}
