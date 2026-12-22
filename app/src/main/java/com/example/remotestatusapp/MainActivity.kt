package com.example.remotestatusapp

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.remotestatusapp.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    // Ganti URL ini ke GitHub Raw URL repository Anda.
    // Contoh: https://raw.githubusercontent.com/USERNAME/REPO/main/status.json
    private val statusUrl =
        "https://raw.githubusercontent.com/ochirame/remote-status-app/main/status.json"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupNavigation()

        binding.btnRetry.setOnClickListener { fetchStatus() }
        binding.btnExit.setOnClickListener { finishAffinity() }

        fetchStatus()
    }

    private fun setupNavigation() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    showPage(Page.HOME)
                    true
                }
                R.id.nav_about -> {
                    showPage(Page.ABOUT)
                    true
                }
                R.id.nav_settings -> {
                    showPage(Page.SETTINGS)
                    true
                }
                else -> false
            }
        }

        binding.cardGoAbout.setOnClickListener {
            binding.bottomNav.selectedItemId = R.id.nav_about
        }
        binding.cardGoSettings.setOnClickListener {
            binding.bottomNav.selectedItemId = R.id.nav_settings
        }
    }

    private fun showPage(page: Page) {
        binding.pageHome.visibility = if (page == Page.HOME) View.VISIBLE else View.GONE
        binding.pageAbout.visibility = if (page == Page.ABOUT) View.VISIBLE else View.GONE
        binding.pageSettings.visibility = if (page == Page.SETTINGS) View.VISIBLE else View.GONE

        binding.toolbar.title = when (page) {
            Page.HOME -> getString(R.string.home_title)
            Page.ABOUT -> getString(R.string.about_title)
            Page.SETTINGS -> getString(R.string.settings_title)
        }
    }

    private fun fetchStatus() {
        showLoading()
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { loadStatus() }
            when (result) {
                is StatusResult.Enabled -> showApp()
                is StatusResult.Disabled -> showBlocked(
                    title = getString(R.string.offline_title),
                    message = getString(R.string.offline_message),
                    showRetry = false
                )
                is StatusResult.Error -> showBlocked(
                    title = "Koneksi Gagal",
                    message = result.message,
                    showRetry = true
                )
            }
        }
    }

    private fun loadStatus(): StatusResult {
        return try {
            val url = URL(withCacheBuster(statusUrl))
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
                setRequestProperty("Expires", "0")
            }
            try {
                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    return StatusResult.Error("Tidak dapat memverifikasi status. Periksa koneksi internet Anda.")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                if (!json.has("enabled")) {
                    return StatusResult.Error("Tidak dapat memverifikasi status. Silakan coba lagi.")
                }
                val enabled = json.getBoolean("enabled")
                if (enabled) StatusResult.Enabled else StatusResult.Disabled
            } finally {
                connection.disconnect()
            }
        } catch (e: Exception) {
            StatusResult.Error("Gagal terhubung. Periksa koneksi internet Anda.")
        }
    }

    private fun withCacheBuster(url: String): String {
        val separator = if (url.contains("?")) "&" else "?"
        return "$url${separator}t=${System.currentTimeMillis()}"
    }

    private fun showLoading() {
        binding.layoutLoading.visibility = View.VISIBLE
        binding.layoutBlocked.visibility = View.GONE
        binding.layoutApp.visibility = View.GONE
    }

    private fun showApp() {
        binding.layoutLoading.visibility = View.GONE
        binding.layoutBlocked.visibility = View.GONE
        binding.layoutApp.visibility = View.VISIBLE
        binding.bottomNav.selectedItemId = R.id.nav_home
        showPage(Page.HOME)
    }

    private fun showBlocked(title: String, message: String, showRetry: Boolean) {
        binding.layoutLoading.visibility = View.GONE
        binding.layoutApp.visibility = View.GONE
        binding.layoutBlocked.visibility = View.VISIBLE
        binding.tvBlockedTitle.text = title
        binding.tvBlockedMessage.text = message
        binding.btnRetry.visibility = if (showRetry) View.VISIBLE else View.GONE
        binding.btnExit.visibility = View.VISIBLE
    }

    private enum class Page {
        HOME, ABOUT, SETTINGS
    }

    private sealed class StatusResult {
        data object Enabled : StatusResult()
        data object Disabled : StatusResult()
        data class Error(val message: String) : StatusResult()
    }
}