package com.macpanic.companion

import android.content.Context
import android.content.SharedPreferences

data class ComboOption(val code: String, val label: String)

object PanicConfig {
    const val PREFS_NAME = "macpanic_prefs"
    const val KEY_SERVER_URL = "server_url"
    const val KEY_AUTH_TOKEN = "auth_token"
    const val KEY_KILL_COMBO = "kill_combo"
    const val KEY_HIDE_COMBO = "hide_combo"
    const val KEY_ENABLED = "enabled"
    const val KEY_CONSUME_KEYS = "consume_keys"
    const val KEY_HAPTIC = "haptic"
    const val KEY_LAST_STATUS = "last_status"

    const val COMBO_BOTH = "BOTH"

    val COMBO_OPTIONS = listOf(
        ComboOption("UUD", "Vol Up → Vol Up → Vol Down"),
        ComboOption("UDU", "Vol Up → Vol Down → Vol Up"),
        ComboOption("DDD", "Vol Down × 3"),
        ComboOption("UUU", "Vol Up × 3"),
        ComboOption("DUD", "Vol Down → Vol Up → Vol Down"),
        ComboOption(COMBO_BOTH, "Vol Up + Vol Down (Simultaneous)")
    )

    fun prefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getServerUrl(context: Context): String =
        prefs(context).getString(KEY_SERVER_URL, "") ?: ""

    fun getAuthToken(context: Context): String =
        prefs(context).getString(KEY_AUTH_TOKEN, "") ?: ""

    fun getKillCombo(context: Context): String =
        prefs(context).getString(KEY_KILL_COMBO, "UUD") ?: "UUD"

    fun getHideCombo(context: Context): String =
        prefs(context).getString(KEY_HIDE_COMBO, "DDD") ?: "DDD"

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    fun shouldConsumeKeys(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CONSUME_KEYS, false)

    fun isHapticEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HAPTIC, true)

    fun getLastStatus(context: Context): String =
        prefs(context).getString(KEY_LAST_STATUS, "Status: Waiting for trigger.")
            ?: "Status: Waiting for trigger."

    fun setLastStatus(context: Context, status: String) {
        prefs(context).edit().putString(KEY_LAST_STATUS, status).apply()
    }
}
