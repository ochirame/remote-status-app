package com.example.remotestatusapp

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.remotestatusapp.config.ConfigFetcher
import com.example.remotestatusapp.config.ConfigRepository
import com.example.remotestatusapp.config.FetchResult
import com.example.remotestatusapp.config.RemoteConfig
import com.example.remotestatusapp.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repo: ConfigRepository

    // URL konfigurasi remote (dapat dioverride via BuildConfig).
    private val statusUrl = BuildConfig.STATUS_URL

    private val refreshHandler = Handler(Looper.getMainLooper())
    private val periodicRefreshRunnable = object : Runnable {
        override fun run() {
            fetchStatus(showLoading = false, force = false)
            refreshHandler.postDelayed(this, REFRESH_INTERVAL_MS)
        }
    }

    @Volatile
    private var isFetching: Boolean = false
    private var lastAppliedConfig: RemoteConfig? = null
    private var lastFetchAtMs: Long = 0L
    private var currentPage: Page = Page.HOME

    override fun onCreate(savedInstanceState: Bundle?) {
        repo = ConfigRepository(this)
        applyStoredTheme()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupNavigation()
        setupSettingsControls()

        binding.btnRetry.setOnClickListener { fetchStatus(showLoading = true, force = true) }
        binding.btnExit.setOnClickListener { finishAffinity() }
        binding.btnRefresh.setOnClickListener { fetchStatus(showLoading = true, force = true) }

        // Apply cached config immediately for faster startup, then refresh from network.
        val cached = repo.loadCachedConfig()
        if (cached != null) {
            lastAppliedConfig = cached
            applyConfig(cached, fromCache = true)
        } else {
            showLoading(getString(R.string.checking_status))
        }

        fetchStatus(showLoading = cached == null, force = true)
    }

    override fun onStart() {
        super.onStart()
        refreshHandler.removeCallbacks(periodicRefreshRunnable)
        refreshHandler.postDelayed(periodicRefreshRunnable, REFRESH_INTERVAL_MS)
    }

    override fun onStop() {
        super.onStop()
        refreshHandler.removeCallbacks(periodicRefreshRunnable)
    }

    override fun onResume() {
        super.onResume()
        // Refresh when returning to foreground, but avoid spamming.
        val now = System.currentTimeMillis()
        if (now - lastFetchAtMs > RESUME_REFRESH_MIN_MS) {
            fetchStatus(showLoading = false, force = false)
        }
    }

    private fun setupNavigation() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    showPage(Page.HOME); true
                }
                R.id.nav_about -> {
                    showPage(Page.ABOUT); true
                }
                R.id.nav_settings -> {
                    showPage(Page.SETTINGS); true
                }
                else -> false
            }
        }

        binding.cardGoAbout.setOnClickListener {
            if (navAboutIsVisible()) binding.bottomNav.selectedItemId = R.id.nav_about
        }
        binding.cardGoSettings.setOnClickListener {
            if (navSettingsIsVisible()) binding.bottomNav.selectedItemId = R.id.nav_settings
        }
    }

    private fun setupSettingsControls() {
        val prefs = getSharedPreferences(PREFS_UI, MODE_PRIVATE)
        val notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
        binding.switchNotifications.isChecked = notificationsEnabled
        binding.switchNotifications.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, isChecked).apply()
            val msg = if (isChecked) getString(R.string.settings_notifications_on) else getString(R.string.settings_notifications_off)
            android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
        }

        val darkMode = prefs.getBoolean(KEY_DARK_MODE, false)
        binding.switchDarkMode.isChecked = darkMode
        binding.switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_DARK_MODE, isChecked).apply()
            AppCompatDelegate.setDefaultNightMode(
                if (isChecked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }
    }

    private fun applyStoredTheme() {
        val prefs = getSharedPreferences(PREFS_UI, MODE_PRIVATE)
        val darkMode = prefs.getBoolean(KEY_DARK_MODE, false)
        AppCompatDelegate.setDefaultNightMode(
            if (isCheckedSafe(darkMode)) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
    }

    // small helper to avoid any lint weirdness; keeps logic explicit
    private fun isCheckedSafe(value: Boolean): Boolean = value

    private fun showPage(page: Page) {
        val config = lastAppliedConfig ?: RemoteConfig.defaults()
        val target = when (page) {
            Page.ABOUT -> if (config.featureAbout) Page.ABOUT else Page.HOME
            Page.SETTINGS -> if (config.featureSettings) Page.SETTINGS else Page.HOME
            Page.HOME -> if (config.featureHome) Page.HOME else firstEnabledPage(config)
        }
        currentPage = target
        binding.pageHome.visibility = if (target == Page.HOME) View.VISIBLE else View.GONE
        binding.pageAbout.visibility = if (target == Page.ABOUT) View.VISIBLE else View.GONE
        binding.pageSettings.visibility = if (target == Page.SETTINGS) View.VISIBLE else View.GONE

        binding.toolbar.title = when (target) {
            Page.HOME -> config.homeMenuLabel
            Page.ABOUT -> config.aboutMenuLabel
            Page.SETTINGS -> config.settingsMenuLabel
        }
        syncBottomNavSelection(target)
    }

    private fun firstEnabledPage(config: RemoteConfig): Page {
        return when {
            config.featureHome -> Page.HOME
            config.featureAbout -> Page.ABOUT
            config.featureSettings -> Page.SETTINGS
            else -> Page.HOME
        }
    }

    private fun syncBottomNavSelection(page: Page) {
        val desiredId = when (page) {
            Page.HOME -> R.id.nav_home
            Page.ABOUT -> R.id.nav_about
            Page.SETTINGS -> R.id.nav_settings
        }
        if (binding.bottomNav.selectedItemId != desiredId && binding.bottomNav.menu.findItem(desiredId)?.isVisible == true) {
            binding.bottomNav.selectedItemId = desiredId
        }
    }

    private fun fetchStatus(showLoading: Boolean, force: Boolean) {
        if (isFetching) return
        val now = System.currentTimeMillis()
        if (!force && now - lastFetchAtMs < MIN_FETCH_INTERVAL_MS) return
        isFetching = true
        lastFetchAtMs = now
        if (showLoading) showLoading(getString(R.string.checking_status))

        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { ConfigFetcher.fetch(statusUrl) }
            isFetching = false
            when (result) {
                is FetchResult.Success -> {
                    repo.saveConfig(result.rawJson)
                    lastAppliedConfig = result.config
                    applyConfig(result.config, fromCache = false)
                }
                is FetchResult.HttpError -> handleFetchFailure(
                    getString(R.string.error_http_status, result.code)
                )
                is FetchResult.NetworkError -> handleFetchFailure(result.message)
                is FetchResult.Invalid -> handleFetchFailure(result.message)
            }
        }
    }

    private fun handleFetchFailure(message: String) {
        val cached = lastAppliedConfig ?: repo.loadCachedConfig()
        if (cached != null) {
            // Apply cached config but show a non-blocking warning.
            lastAppliedConfig = cached
            applyConfig(cached, fromCache = true)
            binding.tvStatusNote.isVisible = true
            binding.tvStatusNote.text = getString(R.string.using_cached_config, message)
        } else {
            showBlocked(
                title = getString(R.string.connection_error_title),
                message = message,
                showRetry = true
            )
        }
        updateLastUpdatedLabel(fromCache = cached != null)
    }

    private fun applyConfig(config: RemoteConfig, fromCache: Boolean) {
        // Enforce minimum supported version (treat as maintenance/upgrade required).
        val currentVersionCode = BuildConfig.VERSION_CODE
        if (config.minSupportedVersionCode > currentVersionCode) {
            showBlocked(
                title = getString(R.string.update_required_title),
                message = getString(R.string.update_required_message),
                showRetry = true
            )
            updateLastUpdatedLabel(fromCache)
            return
        }

        if (!config.enabled) {
            showBlocked(
                title = config.maintenanceTitle,
                message = config.maintenanceMessage,
                showRetry = true
            )
            updateLastUpdatedLabel(fromCache)
            return
        }

        showApp(config)
        updateLastUpdatedLabel(fromCache)
    }

    private fun showLoading(message: String) {
        binding.layoutLoading.visibility = View.VISIBLE
        binding.layoutBlocked.visibility = View.GONE
        binding.layoutApp.visibility = View.GONE
        binding.tvLoadingMessage.text = message
    }

    private fun showApp(config: RemoteConfig) {
        binding.layoutLoading.visibility = View.GONE
        binding.layoutBlocked.visibility = View.GONE
        binding.layoutApp.visibility = View.VISIBLE
        binding.tvStatusNote.isVisible = false

        // Dynamic content
        binding.tvWelcomeTitle.text = config.welcomeTitle
        binding.tvWelcomeMessage.text = config.welcomeMessage
        binding.tvAboutDescription.text = config.aboutDescription
        binding.tvAnnouncement.text = config.announcement
        binding.cardAnnouncement.isVisible = config.announcement.isNotBlank()
        binding.tvVersionValue.text = BuildConfig.VERSION_NAME

        // Menu labels/descriptions
        binding.tvAboutMenuTitle.text = config.aboutMenuLabel
        binding.tvSettingsMenuTitle.text = config.settingsMenuLabel
        binding.tvAboutMenuDesc.text = config.aboutMenuDescription
        binding.tvSettingsMenuDesc.text = config.settingsMenuDescription

        // Bottom nav labels & visibility
        val menu = binding.bottomNav.menu
        menu.findItem(R.id.nav_home).title = config.homeMenuLabel
        menu.findItem(R.id.nav_about).title = config.aboutMenuLabel
        menu.findItem(R.id.nav_settings).title = config.settingsMenuLabel

        menu.findItem(R.id.nav_home).isVisible = config.featureHome
        menu.findItem(R.id.nav_about).isVisible = config.featureAbout
        menu.findItem(R.id.nav_settings).isVisible = config.featureSettings

        // Feature cards visibility
        binding.cardGoAbout.isVisible = config.featureAbout
        binding.cardGoSettings.isVisible = config.featureSettings

        // Ensure current page is valid
        val safePage = when (currentPage) {
            Page.HOME -> if (config.featureHome) Page.HOME else firstEnabledPage(config)
            Page.ABOUT -> if (config.featureAbout) Page.ABOUT else firstEnabledPage(config)
            Page.SETTINGS -> if (config.featureSettings) Page.SETTINGS else firstEnabledPage(config)
        }
        showPage(safePage)
    }

    private fun showBlocked(title: String, message: String, showRetry: Boolean) {
        binding.layoutLoading.visibility = View.GONE
        binding.layoutApp.visibility = View.GONE
        binding.layoutBlocked.visibility = View.VISIBLE
        binding.tvBlockedTitle.text = title
        binding.tvBlockedMessage.text = message
        binding.btnRetry.visibility = if (showRetry) View.VISIBLE else View.GONE
        binding.btnExit.visibility = View.VISIBLE
        binding.tvStatusNote.isVisible = false
    }

    private fun updateLastUpdatedLabel(fromCache: Boolean) {
        val ts = repo.getLastSuccessMillis()
        val text = if (ts > 0L) {
            val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault())
            val formatted = fmt.format(Date(ts))
            if (fromCache) getString(R.string.last_updated_cache_format, formatted)
            else getString(R.string.last_updated_format, formatted)
        } else {
            getString(R.string.last_updated_never)
        }
        binding.tvLastUpdated.text = text
        binding.tvLastUpdatedBlocked.text = text
    }

    private fun navAboutIsVisible(): Boolean = binding.bottomNav.menu.findItem(R.id.nav_about)?.isVisible == true
    private fun navSettingsIsVisible(): Boolean = binding.bottomNav.menu.findItem(R.id.nav_settings)?.isVisible == true

    @Deprecated("Use OnBackPressedDispatcher")
    override fun onBackPressed() {
        val config = lastAppliedConfig ?: RemoteConfig.defaults()
        val isAppVisible = binding.layoutApp.isVisible
        if (isAppVisible && currentPage != firstEnabledPage(config)) {
            showPage(firstEnabledPage(config))
            return
        }
        super.onBackPressed()
    }

    private enum class Page {
        HOME, ABOUT, SETTINGS
    }

    companion object {
        private const val REFRESH_INTERVAL_MS = 60_000L
        private const val MIN_FETCH_INTERVAL_MS = 5_000L
        private const val RESUME_REFRESH_MIN_MS = 15_000L
        private const val PREFS_UI = "ui_prefs"
        private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        private const val KEY_DARK_MODE = "dark_mode"
    }
}


