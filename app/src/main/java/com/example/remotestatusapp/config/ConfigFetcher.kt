package com.example.remotestatusapp.config

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

object ConfigFetcher {

    fun fetch(urlString: String): FetchResult {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(withCacheBuster(urlString))
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
                useCaches = false
                instanceFollowRedirects = true
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
                setRequestProperty("Expires", "0")
                setRequestProperty("Accept", "application/json")
            }
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                FetchResult.HttpError(code)
            } else {
                val body = BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
                if (body.isBlank()) {
                    FetchResult.Invalid("Empty response")
                } else {
                    val config = RemoteConfig.parseOrNull(body)
                    if (config == null) {
                        FetchResult.Invalid("Invalid or unsupported configuration")
                    } else {
                        FetchResult.Success(config, body)
                    }
                }
            }
        } catch (_: java.net.SocketTimeoutException) {
            FetchResult.NetworkError("Koneksi timeout. Periksa internet Anda.")
        } catch (_: java.net.UnknownHostException) {
            FetchResult.NetworkError("Tidak dapat terhubung ke server. Periksa internet Anda.")
        } catch (_: java.io.IOException) {
            FetchResult.NetworkError("Gagal terhubung. Periksa koneksi internet Anda.")
        } catch (_: Exception) {
            FetchResult.Invalid("Tidak dapat memverifikasi status. Silakan coba lagi.")
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun withCacheBuster(url: String): String {
        val separator = if (url.contains("?")) "&" else "?"
        return "$url${separator}t=${System.currentTimeMillis()}"
    }
}

sealed class FetchResult {
    data class Success(val config: RemoteConfig, val rawJson: String) : FetchResult()
    data class HttpError(val code: Int) : FetchResult()
    data class NetworkError(val message: String) : FetchResult()
    data class Invalid(val message: String) : FetchResult()
}
