package com.example.util

import android.content.Context
import android.content.SharedPreferences

class ThemePreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("expense_tracker_theme_prefs", Context.MODE_PRIVATE)

    var themeId: String
        get() = prefs.getString(KEY_THEME_ID, "default") ?: "default"
        set(value) = prefs.edit().putString(KEY_THEME_ID, value).apply()

    var isDarkTheme: Boolean?
        get() {
            if (!prefs.contains(KEY_IS_DARK)) return null
            return prefs.getBoolean(KEY_IS_DARK, false)
        }
        set(value) {
            if (value == null) {
                prefs.edit().remove(KEY_IS_DARK).apply()
            } else {
                prefs.edit().putBoolean(KEY_IS_DARK, value).apply()
            }
        }

    companion object {
        private const val KEY_THEME_ID = "key_app_theme_id"
        private const val KEY_IS_DARK = "key_app_is_dark"
    }
}
