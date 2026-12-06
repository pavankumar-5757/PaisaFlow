package com.example.util

import android.content.Context
import android.content.SharedPreferences

class DashboardPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("expense_tracker_dashboard_prefs", Context.MODE_PRIVATE)

    /**
     * Persisted set of bank account IDs selected for the Dashboard Total Balance card.
     * An empty set represents "All bank accounts".
     */
    var selectedBalanceAccountIds: Set<Long>
        get() {
            val raw = prefs.getStringSet(KEY_SELECTED_BALANCE_ACCOUNT_IDS, emptySet()) ?: emptySet()
            return raw.mapNotNull { it.toLongOrNull() }.toSet()
        }
        set(value) {
            if (value.isEmpty()) {
                prefs.edit().remove(KEY_SELECTED_BALANCE_ACCOUNT_IDS).apply()
            } else {
                prefs.edit()
                    .putStringSet(KEY_SELECTED_BALANCE_ACCOUNT_IDS, value.map { it.toString() }.toSet())
                    .apply()
            }
        }

    companion object {
        private const val KEY_SELECTED_BALANCE_ACCOUNT_IDS = "key_selected_balance_account_ids"
    }
}
