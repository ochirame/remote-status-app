package com.example.remotestatusapp.config

import android.content.Context

class ConfigRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveConfig(rawJson: String) {
        prefs.edit()
            .putString(KEY_CONFIG_JSON, rawJson)
            .putLong(KEY_LAST_SUCCESS_MS, System.currentTimeMillis())
            .apply()
    }

    fun loadCachedConfig(): RemoteConfig? {
        val raw = prefs.getString(KEY_CONFIG_JSON, null) ?: return null
        return RemoteConfig.parseOrNull(raw)
    }

    fun getLastSuccessMillis(): Long = prefs.getLong(KEY_LAST_SUCCESS_MS, 0L)

    fun getCachedRaw(): String? = prefs.getString(KEY_CONFIG_JSON, null)

    companion object {
        private const val PREFS_NAME = "remote_config_store"
        private const val KEY_CONFIG_JSON = "config_json"
        private const val KEY_LAST_SUCCESS_MS = "last_success_ms"
    }
}
