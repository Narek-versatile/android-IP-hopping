package com.iphopping.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Fetches the device's current public IP over whatever network is active. */
object IpFetcher {

    private val ENDPOINTS = listOf(
        "https://api.ipify.org",
        "https://ifconfig.me/ip",
        "https://icanhazip.com",
    )

    /** One attempt across the endpoint list. Returns null if all fail. */
    suspend fun fetch(): String? = withContext(Dispatchers.IO) {
        for (endpoint in ENDPOINTS) {
            val ip = tryEndpoint(endpoint)
            if (ip != null) return@withContext ip
        }
        null
    }

    /** Retries [attempts] times with [gapMs] pauses — used while cellular reconnects. */
    suspend fun fetchWithRetry(attempts: Int = 5, gapMs: Long = 2000): String? {
        repeat(attempts) { i ->
            fetch()?.let { return it }
            if (i < attempts - 1) delay(gapMs)
        }
        return null
    }

    private fun tryEndpoint(endpoint: String): String? = try {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "curl/8.0")
        }
        try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
                    .trim()
                    .takeIf { it.isNotEmpty() && it.length <= 45 }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    } catch (t: Throwable) {
        null
    }
}
