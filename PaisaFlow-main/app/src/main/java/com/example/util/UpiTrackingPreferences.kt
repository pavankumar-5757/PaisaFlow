package com.example.util

import android.content.Context
import android.content.SharedPreferences

/**
 * Persists user preferences for real-time UPI app notification integration.
 */
class UpiTrackingPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Master switch for automatic UPI transaction capture.
     * Defaults to true so once Notification Access is granted, tracking works automatically.
     */
    var isUpiAutoTrackEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_TRACK_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_TRACK_ENABLED, value).apply()

    /**
     * Default account ID to assign to auto-captured UPI transactions when no bank snippet matches.
     * -1L means automatically pick the first bank account (or first account).
     */
    var defaultUpiAccountId: Long
        get() = prefs.getLong(KEY_DEFAULT_ACCOUNT_ID, -1L)
        set(value) = prefs.edit().putLong(KEY_DEFAULT_ACCOUNT_ID, value).apply()

    /**
     * Set of supported UPI app package names explicitly disabled by the user.
     * All supported UPI apps are enabled unless present here.
     */
    var disabledPackages: Set<String>
        get() = prefs.getStringSet(KEY_DISABLED_PACKAGES, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_DISABLED_PACKAGES, value.toSet()).apply()

    fun isPackageEnabled(packageName: String): Boolean {
        return packageName !in disabledPackages
    }

    fun setPackageEnabled(packageName: String, enabled: Boolean) {
        val current = disabledPackages.toMutableSet()
        if (enabled) {
            current.remove(packageName)
        } else {
            current.add(packageName)
        }
        disabledPackages = current
    }

    companion object {
        private const val PREFS_NAME = "expense_tracker_upi_tracking_prefs"
        private const val KEY_AUTO_TRACK_ENABLED = "upi_auto_track_enabled"
        private const val KEY_DEFAULT_ACCOUNT_ID = "upi_default_account_id"
        private const val KEY_DISABLED_PACKAGES = "upi_disabled_packages"
    }
}
