package com.example.remotestatusapp

import com.example.remotestatusapp.config.RemoteConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteConfigTest {

    @Test
    fun parse_validFullConfig_returnsConfig() {
        val json = """
            {
              "config_version": 2,
              "enabled": true,
              "min_supported_version_code": 3,
              "maintenance": { "title": "Maint", "message": "Down for now" },
              "app": {
                "welcome_title": "Hi",
                "welcome_message": "Welcome!",
                "announcement": "New stuff",
                "about_description": "About text",
                "home_menu_label": "Home",
                "about_menu_label": "About",
                "settings_menu_label": "Settings",
                "about_menu_description": "About desc",
                "settings_menu_description": "Settings desc"
              },
              "features": { "home": true, "about": false, "settings": true },
              "last_updated": "2026-01-01T00:00:00Z"
            }
        """.trimIndent()

        val config = RemoteConfig.parseOrNull(json)
        assertNotNull(config)
        config!!
        assertEquals(2, config.configVersion)
        assertTrue(config.enabled)
        assertEquals(3, config.minSupportedVersionCode)
        assertEquals("Maint", config.maintenanceTitle)
        assertEquals("Down for now", config.maintenanceMessage)
        assertEquals("Hi", config.welcomeTitle)
        assertEquals("Welcome!", config.welcomeMessage)
        assertEquals("New stuff", config.announcement)
        assertEquals("About text", config.aboutDescription)
        assertEquals("Home", config.homeMenuLabel)
        assertEquals("About", config.aboutMenuLabel)
        assertEquals("Settings", config.settingsMenuLabel)
        assertFalse(config.featureAbout)
        assertTrue(config.featureHome)
        assertTrue(config.featureSettings)
        assertEquals("2026-01-01T00:00:00Z", config.lastUpdated)
    }

    @Test
    fun parse_legacyConfig_supportsMessageAndEnabledOnly() {
        val json = """{"enabled": false, "message": "MAINTENANCE"}"""
        val config = RemoteConfig.parseOrNull(json)
        assertNotNull(config)
        config!!
        assertFalse(config.enabled)
        assertEquals("MAINTENANCE", config.maintenanceMessage)
        // defaults applied
        assertEquals(RemoteConfig.DEFAULT_WELCOME_TITLE, config.welcomeTitle)
        assertTrue(config.featureHome)
    }

    @Test
    fun parse_missingEnabled_returnsNull() {
        val json = """{"message": "hi"}"""
        assertNull(RemoteConfig.parseOrNull(json))
    }

    @Test
    fun parse_invalidJson_returnsNull() {
        assertNull(RemoteConfig.parseOrNull("{not json"))
        assertNull(RemoteConfig.parseOrNull(""))
        assertNull(RemoteConfig.parseOrNull(null))
    }

    @Test
    fun parse_missingOptionalFields_useDefaults() {
        val json = """{"enabled": true}"""
        val config = RemoteConfig.parseOrNull(json)
        assertNotNull(config)
        config!!
        assertTrue(config.enabled)
        assertEquals(1, config.configVersion)
        assertEquals(1, config.minSupportedVersionCode)
        assertEquals(RemoteConfig.DEFAULT_MAINTENANCE_TITLE, config.maintenanceTitle)
        assertEquals(RemoteConfig.DEFAULT_MAINTENANCE_MESSAGE, config.maintenanceMessage)
        assertEquals(RemoteConfig.DEFAULT_WELCOME_MESSAGE, config.welcomeMessage)
        assertEquals("", config.announcement)
        assertTrue(config.featureHome)
        assertTrue(config.featureAbout)
        assertTrue(config.featureSettings)
    }

    @Test
    fun parse_disabledState_readsMaintenance() {
        val json = """
            {"enabled": false, "maintenance": {"title": "Off", "message": "Come back later"}}
        """.trimIndent()
        val config = RemoteConfig.parseOrNull(json)
        assertNotNull(config)
        config!!
        assertFalse(config.enabled)
        assertEquals("Off", config.maintenanceTitle)
        assertEquals("Come back later", config.maintenanceMessage)
    }

    @Test
    fun parse_blankStrings_fallBackToDefaults() {
        val json = """
            {
              "enabled": true,
              "maintenance": {"title": "  ", "message": ""},
              "app": {"welcome_title": "", "welcome_message": "  "}
            }
        """.trimIndent()
        val config = RemoteConfig.parseOrNull(json)
        assertNotNull(config)
        config!!
        assertEquals(RemoteConfig.DEFAULT_MAINTENANCE_TITLE, config.maintenanceTitle)
        assertEquals(RemoteConfig.DEFAULT_MAINTENANCE_MESSAGE, config.maintenanceMessage)
        assertEquals(RemoteConfig.DEFAULT_WELCOME_TITLE, config.welcomeTitle)
        assertEquals(RemoteConfig.DEFAULT_WELCOME_MESSAGE, config.welcomeMessage)
    }

    @Test
    fun parse_minSupportedVersionCode_coercesInvalid() {
        val json = """{"enabled": true, "min_supported_version_code": -5}"""
        val config = RemoteConfig.parseOrNull(json)
        assertNotNull(config)
        assertEquals(1, config!!.minSupportedVersionCode)
    }

    @Test
    fun parse_featureVisibility_respected() {
        val json = """{"enabled": true, "features": {"home": false, "about": true, "settings": false}}"""
        val config = RemoteConfig.parseOrNull(json)
        assertNotNull(config)
        config!!
        assertFalse(config.featureHome)
        assertTrue(config.featureAbout)
        assertFalse(config.featureSettings)
    }

    @Test
    fun defaults_areSafe() {
        val d = RemoteConfig.defaults()
        assertTrue(d.enabled)
        assertEquals(1, d.minSupportedVersionCode)
        assertTrue(d.maintenanceMessage.isNotBlank())
    }
}
