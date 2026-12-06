package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.util.SecurityPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Paisa Flow", appName)
  }

  @Test
  fun `security preferences toggle and timeout logic`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = SecurityPreferences(context)

    prefs.isAppLockEnabled = false
    assertFalse(prefs.shouldLockNow())

    prefs.isAppLockEnabled = true
    prefs.lockTimeoutMinutes = 0
    assertTrue(prefs.shouldLockNow())

    prefs.lockTimeoutMinutes = 5
    prefs.recordActivity()
    assertFalse(prefs.shouldLockNow())
  }

  @Test
  fun `date utils formats global date and time without relative strings`() {
    val timestamp = 1786963200000L // 2026-08-17
    val formatted = com.example.util.DateUtils.formatDateTime(timestamp)
    assertFalse(formatted.contains("Today"))
    assertFalse(formatted.contains("Yesterday"))
    assertTrue(formatted.contains("2026"))
  }

  @Test
  fun `predefined Indian banks list is populated with famous Indian banks`() {
    val banks = com.example.data.model.PredefinedBanks.list
    assertTrue(banks.isNotEmpty())
    assertTrue(banks.size >= 15)
    assertTrue(banks.any { it.name.contains("State Bank of India") })
    assertTrue(banks.any { it.name.contains("HDFC") })
    assertTrue(banks.any { it.name.contains("ICICI") })
    assertTrue(banks.any { it.name.contains("Axis") })
    assertTrue(banks.any { it.name.contains("Kotak") })
    assertTrue(banks.any { it.name.contains("Punjab National Bank") })
  }

  @Test
  fun `cloud sync manager initial state and auto sync preference`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val syncManager = com.example.util.CloudSyncManager(context)
    assertTrue(syncManager.isAutoSyncEnabled.value)
    syncManager.setAutoSyncEnabled(false)
    assertFalse(syncManager.isAutoSyncEnabled.value)
    syncManager.setAutoSyncEnabled(true)
    assertTrue(syncManager.isAutoSyncEnabled.value)
    assertFalse(syncManager.hasConfiguredWebClientId("PLACEHOLDER_WEB_CLIENT_ID.apps.googleusercontent.com"))
    assertTrue(syncManager.hasConfiguredWebClientId("123456-abc.apps.googleusercontent.com"))
  }

  @Test
  fun `mnemonic generator extracts two-letter uppercase abbreviations`() {
    assertEquals("PW", com.example.ui.components.generateAccountMnemonic("Paytm Wallet"))
    assertEquals("CH", com.example.ui.components.generateAccountMnemonic("Cash in Hand"))
    assertEquals("CB", com.example.ui.components.generateAccountMnemonic("Citi Bank"))
    assertEquals("MS", com.example.ui.components.generateAccountMnemonic("My Savings"))
    assertEquals("CH", com.example.ui.components.generateAccountMnemonic("Chase"))
    assertEquals("ZE", com.example.ui.components.generateAccountMnemonic("Zerodha"))
  }

  @Test
  fun `predefined bank finder distinguishes official banks from custom accounts`() {
    val sbi = com.example.data.model.PredefinedBanks.findByName("State Bank of India (SBI)")
    org.junit.Assert.assertNotNull(sbi)
    assertEquals("SBI", sbi?.shortCode)

    val hdfc = com.example.data.model.PredefinedBanks.findByName("HDFC Bank")
    org.junit.Assert.assertNotNull(hdfc)
    assertEquals("HDFC", hdfc?.shortCode)

    val custom = com.example.data.model.PredefinedBanks.findByName("My Vacation Savings")
    org.junit.Assert.assertNull(custom)
  }

  @Test
  fun `local backup manager formats file sizes accurately`() {
    assertEquals("500 B", com.example.util.LocalBackupManager.formatFileSize(500))
    assertEquals("1.5 KB", com.example.util.LocalBackupManager.formatFileSize(1536))
    assertEquals("2.0 MB", com.example.util.LocalBackupManager.formatFileSize(2 * 1024 * 1024))
  }

  @Test
  fun `local backup creation exports accounts and transactions with absolute path`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val testAccount = com.example.data.model.Account(
      id = 101L,
      name = "HDFC Bank",
      type = com.example.data.model.AccountType.BANK,
      initialBalance = 15000.0,
      colorHex = "#004C8F"
    )
    val testTxn = com.example.data.model.Transaction(
      id = 501L,
      accountId = 101L,
      amount = 750.0,
      type = com.example.data.model.TransactionType.DEBIT,
      category = "Groceries",
      note = "Supermarket shopping",
      timestamp = System.currentTimeMillis()
    )

    val result = com.example.util.LocalBackupManager.createLocalBackup(
      context = context,
      accounts = listOf(testAccount),
      transactions = listOf(testTxn)
    )

    assertTrue(result.success)
    assertEquals(1, result.accountsCount)
    assertEquals(1, result.transactionsCount)
    assertTrue(result.absolutePath.isNotBlank())
    assertTrue(result.absolutePath.endsWith(".json"))
    org.junit.Assert.assertNotNull(result.file)
    assertTrue(result.file!!.exists())
    assertTrue(result.file!!.length() > 0)
  }

  @Test
  fun `dashboard preferences persists and clears selected bank account ids`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = com.example.util.DashboardPreferences(context)

    prefs.selectedBalanceAccountIds = emptySet()
    assertTrue(prefs.selectedBalanceAccountIds.isEmpty())

    prefs.selectedBalanceAccountIds = setOf(1L, 3L, 5L)
    assertEquals(setOf(1L, 3L, 5L), prefs.selectedBalanceAccountIds)

    prefs.selectedBalanceAccountIds = emptySet()
    assertTrue(prefs.selectedBalanceAccountIds.isEmpty())
  }

  @Test
  fun `transaction draft preferences keeps entry on hold across app switches`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val draftPrefs = com.example.util.TransactionDraftPreferences(context)
    draftPrefs.clearDraft()
    org.junit.Assert.assertNull(draftPrefs.loadDraft())

    val heldDraft = com.example.util.TransactionDraft(
      isSheetOpen = true,
      isOnHold = true,
      editingTransactionId = null,
      formMode = "DEBIT",
      amountText = "1250.50",
      selectedAccountId = 2L,
      selectedToAccountId = 3L,
      selectedCategory = "Food & Dining",
      selectedPaymentApp = "Google Pay",
      noteText = "Dinner at restaurant",
      timestamp = 1786963200000L,
      receiptImageUri = "content://receipt/123",
      receiverContact = "9876543210",
      userOverrodeCategory = true
    )

    draftPrefs.saveDraft(heldDraft)
    val loaded = draftPrefs.loadDraft()
    org.junit.Assert.assertNotNull(loaded)
    assertTrue(loaded!!.isSheetOpen)
    assertTrue(loaded.isOnHold)
    assertEquals("1250.50", loaded.amountText)
    assertEquals(2L, loaded.selectedAccountId)
    assertEquals("Food & Dining", loaded.selectedCategory)
    assertEquals("Google Pay", loaded.selectedPaymentApp)
    assertEquals("Dinner at restaurant", loaded.noteText)
    assertEquals("9876543210", loaded.receiverContact)

    draftPrefs.clearDraft()
    org.junit.Assert.assertNull(draftPrefs.loadDraft())
  }
}
