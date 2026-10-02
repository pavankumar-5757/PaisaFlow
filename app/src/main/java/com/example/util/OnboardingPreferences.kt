package com.example.util

import android.content.Context
import android.content.SharedPreferences

class OnboardingPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("expense_tracker_onboarding_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_COMPLETED_LOGIN_PROMPT = "has_completed_initial_login_prompt_v2"
        private const val KEY_CLEAN_SLATE_INITIALIZED = "has_clean_slate_initialized_v2"
    }

    var hasCompletedInitialLoginPrompt: Boolean
        get() = prefs.getBoolean(KEY_COMPLETED_LOGIN_PROMPT, false)
        set(value) = prefs.edit().putBoolean(KEY_COMPLETED_LOGIN_PROMPT, value).apply()

    var hasCleanSlateInitialized: Boolean
        get() = prefs.getBoolean(KEY_CLEAN_SLATE_INITIALIZED, false)
        set(value) = prefs.edit().putBoolean(KEY_CLEAN_SLATE_INITIALIZED, value).apply()

    fun resetForTesting() {
        prefs.edit().clear().apply()
    }
}
