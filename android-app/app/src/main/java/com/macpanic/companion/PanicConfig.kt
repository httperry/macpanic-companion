package com.macpanic.companion

import android.content.Context
import android.content.SharedPreferences

object PanicConfig {
    const val PREFS_NAME = "macpanic_prefs"
    const val KEY_SERVER_URL = "server_url"
    const val KEY_AUTH_TOKEN = "auth_token"
    const val KEY_ENABLED = "enabled"
    const val KEY_CONSUME_KEYS = "consume_keys"
    const val KEY_HAPTIC = "haptic"
    const val KEY_SCREEN_OFF_ENABLED = "screen_off_enabled"
    const val KEY_RELAY_ENABLED = "relay_enabled"
    const val KEY_LAST_GESTURE = "last_gesture"
    const val KEY_LAST_RAW = "last_raw"
    const val KEY_SINGLE_COUNT = "single_count"
    const val KEY_DOUBLE_COUNT = "double_count"
    const val KEY_LAST_STATUS = "last_status"

    fun prefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getServerUrl(context: Context): String =
        prefs(context).getString(KEY_SERVER_URL, "") ?: ""

    fun getAuthToken(context: Context): String =
        prefs(context).getString(KEY_AUTH_TOKEN, "") ?: ""

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    fun shouldConsumeKeys(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CONSUME_KEYS, false)

    fun isHapticEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HAPTIC, true)

    fun isScreenOffEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SCREEN_OFF_ENABLED, true)

    fun isRelayEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_RELAY_ENABLED, false)

    fun getLastGesture(context: Context): String =
        prefs(context).getString(KEY_LAST_GESTURE, "Last Detected: None yet")
            ?: "Last Detected: None yet"

    fun getLastRaw(context: Context): String =
        prefs(context).getString(KEY_LAST_RAW, "Last raw input: -")
            ?: "Last raw input: -"

    fun getSingleCount(context: Context): Int =
        prefs(context).getInt(KEY_SINGLE_COUNT, 0)

    fun getDoubleCount(context: Context): Int =
        prefs(context).getInt(KEY_DOUBLE_COUNT, 0)

    fun getLastStatus(context: Context): String =
        prefs(context).getString(KEY_LAST_STATUS, "Relay: Disabled (local detection mode)")
            ?: "Relay: Disabled (local detection mode)"

    fun setLastStatus(context: Context, status: String) {
        prefs(context).edit().putString(KEY_LAST_STATUS, status).apply()
    }

    fun setLastRaw(context: Context, raw: String) {
        prefs(context).edit().putString(KEY_LAST_RAW, raw).apply()
    }

    fun recordDetection(context: Context, isDouble: Boolean, source: String) {
        val p = prefs(context)
        val single = p.getInt(KEY_SINGLE_COUNT, 0) + if (isDouble) 0 else 1
        val dbl = p.getInt(KEY_DOUBLE_COUNT, 0) + if (isDouble) 1 else 0
        val label = if (isDouble) {
            "Last Detected: DOUBLE both-press ($source) -> Hide + Force Quit"
        } else {
            "Last Detected: SINGLE both-press ($source) -> Hide"
        }
        p.edit()
            .putString(KEY_LAST_GESTURE, label)
            .putInt(KEY_SINGLE_COUNT, single)
            .putInt(KEY_DOUBLE_COUNT, dbl)
            .apply()
    }
}
