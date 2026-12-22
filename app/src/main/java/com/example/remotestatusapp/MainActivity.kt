package com.example.remotestatusapp

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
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
    // Contoh: https://raw.githubusercontent.com/ochirame/remote-status-app/main/status.json
    private val statusUrl =
        "https://raw.githubusercontent.com/ochirame/remote-status-app/main/status.json"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnRetry.setOnClickListener { fetchStatus() }
        fetchStatus()
    }

    private fun fetchStatus() {
        showLoading()
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { loadStatus() }
            when (result) {
                is StatusResult.Success -> showStatus(result.enabled, result.message)
                is StatusResult.Error -> showError(result.message)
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
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Pragma", "no-cache")
            }
            try {
                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    return StatusResult.Error("Gagal mengambil status (HTTP $code).")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                if (!json.has("enabled")) {
                    return StatusResult.Error("Format status tidak valid.")
                }
                val enabled = json.getBoolean("enabled")
                val message = json.optString("message", "")
                StatusResult.Success(enabled, message)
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
        binding.progressBar.visibility = View.VISIBLE
        binding.cardStatus.visibility = View.GONE
        binding.layoutError.visibility = View.GONE
        binding.tvSubtitle.text = "Memeriksa status dari server..."
    }

    private fun showStatus(enabled: Boolean, message: String) {
        binding.progressBar.visibility = View.GONE
        binding.layoutError.visibility = View.GONE
        binding.cardStatus.visibility = View.VISIBLE

        if (enabled) {
            binding.tvStatusBadge.text = "ONLINE"
            binding.tvTitle.text = "Aplikasi Aktif"
            binding.tvMessage.text = message.ifBlank { "Aplikasi sedang aktif." }
            val color = ContextCompat.getColor(this, R.color.status_online)
            binding.tvStatusBadge.setBackgroundColor(color)
            binding.viewIndicator.setBackgroundColor(color)
            binding.tvSubtitle.text = "Status berhasil diverifikasi."
        } else {
            binding.tvStatusBadge.text = "OFFLINE"
            binding.tvTitle.text = "Aplikasi Dinonaktifkan"
            binding.tvMessage.text = "Aplikasi sedang dinonaktifkan oleh administrator."
            val color = ContextCompat.getColor(this, R.color.status_offline)
            binding.tvStatusBadge.setBackgroundColor(color)
            binding.viewIndicator.setBackgroundColor(color)
            binding.tvSubtitle.text = "Akses dibatasi oleh administrator."
        }
    }

    private fun showError(message: String) {
        binding.progressBar.visibility = View.GONE
        binding.cardStatus.visibility = View.GONE
        binding.layoutError.visibility = View.VISIBLE
        binding.tvError.text = message
        binding.tvSubtitle.text = "Tidak dapat memverifikasi status."
    }

    private sealed class StatusResult {
        data class Success(val enabled: Boolean, val message: String) : StatusResult()
        data class Error(val message: String) : StatusResult()
    }
}

