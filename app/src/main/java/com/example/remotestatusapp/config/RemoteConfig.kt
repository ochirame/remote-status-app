package com.example.remotestatusapp.config

import org.json.JSONObject

data class RemoteConfig(
    val configVersion: Int = 1,
    val enabled: Boolean = true,
    val minSupportedVersionCode: Int = 1,
    val maintenanceTitle: String = DEFAULT_MAINTENANCE_TITLE,
    val maintenanceMessage: String = DEFAULT_MAINTENANCE_MESSAGE,
    val welcomeTitle: String = DEFAULT_WELCOME_TITLE,
    val welcomeMessage: String = DEFAULT_WELCOME_MESSAGE,
    val announcement: String = "",
    val aboutDescription: String = DEFAULT_ABOUT_DESCRIPTION,
    val homeMenuLabel: String = DEFAULT_HOME_LABEL,
    val aboutMenuLabel: String = DEFAULT_ABOUT_LABEL,
    val settingsMenuLabel: String = DEFAULT_SETTINGS_LABEL,
    val aboutMenuDescription: String = DEFAULT_ABOUT_DESC,
    val settingsMenuDescription: String = DEFAULT_SETTINGS_DESC,
    val featureHome: Boolean = true,
    val featureAbout: Boolean = true,
    val featureSettings: Boolean = true,
    val lastUpdated: String = ""
) {
    companion object {
        const val DEFAULT_MAINTENANCE_TITLE = "Aplikasi Dinonaktifkan"
        const val DEFAULT_MAINTENANCE_MESSAGE = "Aplikasi sedang dinonaktifkan oleh administrator."
        const val DEFAULT_WELCOME_TITLE = "Selamat Datang"
        const val DEFAULT_WELCOME_MESSAGE = "Aplikasi siap digunakan. Silakan pilih menu yang tersedia."
        const val DEFAULT_ABOUT_DESCRIPTION = "Remote Status App adalah aplikasi Android sederhana yang menampilkan informasi dan pengaturan dasar dengan tampilan yang bersih dan mudah digunakan."
        const val DEFAULT_HOME_LABEL = "Beranda"
        const val DEFAULT_ABOUT_LABEL = "Tentang"
        const val DEFAULT_SETTINGS_LABEL = "Pengaturan"
        const val DEFAULT_ABOUT_DESC = "Informasi tentang aplikasi"
        const val DEFAULT_SETTINGS_DESC = "Atur preferensi aplikasi"

        fun defaults(): RemoteConfig = RemoteConfig()

        /**
         * Parse JSON into a RemoteConfig. Returns null only if the JSON is fundamentally
         * unusable (not a JSON object or missing the required 'enabled' field).
         * All other fields fall back to defaults for backward compatibility / safety.
         */
        fun parseOrNull(raw: String?): RemoteConfig? {
            if (raw.isNullOrBlank()) return null
            val json = try {
                JSONObject(raw)
            } catch (_: Exception) {
                return null
            }
            if (!json.has("enabled")) return null
            val enabled = json.optBoolean("enabled", true)

            val configVersion = json.optInt("config_version", 1).coerceAtLeast(1)
            val minSupported = json.optInt("min_supported_version_code", 1).coerceAtLeast(1)

            val maintenance = json.optJSONObject("maintenance")
            val legacyMessage = json.optString("message", "")
            val maintenanceTitle = maintenance?.optString("title", DEFAULT_MAINTENANCE_TITLE)
                .orDefault(DEFAULT_MAINTENANCE_TITLE)
            val maintenanceMessage = when {
                maintenance != null && maintenance.has("message") ->
                    maintenance.optString("message", DEFAULT_MAINTENANCE_MESSAGE).orDefault(DEFAULT_MAINTENANCE_MESSAGE)
                legacyMessage.isNotBlank() -> legacyMessage
                else -> DEFAULT_MAINTENANCE_MESSAGE
            }

            val app = json.optJSONObject("app")
            val welcomeTitle = app?.optString("welcome_title", DEFAULT_WELCOME_TITLE).orDefault(DEFAULT_WELCOME_TITLE)
            val welcomeMessage = app?.optString("welcome_message", DEFAULT_WELCOME_MESSAGE).orDefault(DEFAULT_WELCOME_MESSAGE)
            val announcement = app?.optString("announcement", "") ?: ""
            val aboutDescription = app?.optString("about_description", DEFAULT_ABOUT_DESCRIPTION).orDefault(DEFAULT_ABOUT_DESCRIPTION)
            val homeLabel = app?.optString("home_menu_label", DEFAULT_HOME_LABEL).orDefault(DEFAULT_HOME_LABEL)
            val aboutLabel = app?.optString("about_menu_label", DEFAULT_ABOUT_LABEL).orDefault(DEFAULT_ABOUT_LABEL)
            val settingsLabel = app?.optString("settings_menu_label", DEFAULT_SETTINGS_LABEL).orDefault(DEFAULT_SETTINGS_LABEL)
            val aboutDesc = app?.optString("about_menu_description", DEFAULT_ABOUT_DESC).orDefault(DEFAULT_ABOUT_DESC)
            val settingsDesc = app?.optString("settings_menu_description", DEFAULT_SETTINGS_DESC).orDefault(DEFAULT_SETTINGS_DESC)

            val features = json.optJSONObject("features")
            val featureHome = features?.optBoolean("home", true) ?: true
            val featureAbout = features?.optBoolean("about", true) ?: true
            val featureSettings = features?.optBoolean("settings", true) ?: true

            val lastUpdated = json.optString("last_updated", "")

            return RemoteConfig(
                configVersion = configVersion,
                enabled = enabled,
                minSupportedVersionCode = minSupported,
                maintenanceTitle = maintenanceTitle,
                maintenanceMessage = maintenanceMessage,
                welcomeTitle = welcomeTitle,
                welcomeMessage = welcomeMessage,
                announcement = announcement,
                aboutDescription = aboutDescription,
                homeMenuLabel = homeLabel,
                aboutMenuLabel = aboutLabel,
                settingsMenuLabel = settingsLabel,
                aboutMenuDescription = aboutDesc,
                settingsMenuDescription = settingsDesc,
                featureHome = featureHome,
                featureAbout = featureAbout,
                featureSettings = featureSettings,
                lastUpdated = lastUpdated
            )
        }

        private fun String?.orDefault(default: String): String {
            return if (this.isNullOrBlank()) default else this
        }
    }
}

sealed class ConfigLoadResult {
    data class Success(val config: RemoteConfig, val rawJson: String, val fromCache: Boolean) : ConfigLoadResult()
    data class Error(val message: String, val cachedConfig: RemoteConfig?) : ConfigLoadResult()
}
