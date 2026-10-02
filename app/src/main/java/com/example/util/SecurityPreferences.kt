package com.example.util

import android.content.Context
import android.content.SharedPreferences

class SecurityPreferences(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("expense_tracker_security", Context.MODE_PRIVATE)

    var isAppLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_APP_LOCK_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, value).apply()

    var lockTimeoutMinutes: Int
        get() = prefs.getInt(KEY_LOCK_TIMEOUT_MINUTES, 0)
        set(value) = prefs.edit().putInt(KEY_LOCK_TIMEOUT_MINUTES, value).apply()

    var lastActiveTimestamp: Long
        get() = prefs.getLong(KEY_LAST_ACTIVE_TIMESTAMP, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_ACTIVE_TIMESTAMP, value).apply()

    fun shouldLockNow(): Boolean {
        if (!isAppLockEnabled) return false
        if (lockTimeoutMinutes == 0) return true
        val elapsedMillis = System.currentTimeMillis() - lastActiveTimestamp
        val timeoutMillis = lockTimeoutMinutes * 60 * 1000L
        return elapsedMillis >= timeoutMillis
    }

    fun recordActivity() {
        lastActiveTimestamp = System.currentTimeMillis()
    }

    companion object {
        private const val KEY_APP_LOCK_ENABLED = "key_app_lock_enabled"
        private const val KEY_LOCK_TIMEOUT_MINUTES = "key_lock_timeout_minutes"
        private const val KEY_LAST_ACTIVE_TIMESTAMP = "key_last_active_timestamp"
    }
}
