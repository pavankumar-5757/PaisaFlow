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
    assertEquals("RupeeVault", appName)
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
}
