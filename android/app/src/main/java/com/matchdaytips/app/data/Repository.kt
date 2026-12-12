package com.matchdaytips.app.data

import android.content.Context
import com.matchdaytips.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Downloads tips.json and config.json (published daily by the tips job) and
 * keeps the last good copy so the app still shows something offline.
 */
class Repository(context: Context) {
    private val prefs = context.getSharedPreferences("cache", Context.MODE_PRIVATE)

    fun cachedTips(): Tips? = prefs.getString("tips", null)?.let { runCatching { parseTips(it) }.getOrNull() }
    fun cachedConfig(): AppConfig? = prefs.getString("config", null)?.let { runCatching { parseConfig(it) }.getOrNull() }

    suspend fun fetchTips(): Tips = withContext(Dispatchers.IO) {
        val body = download("tips.json")
        parseTips(body).also { prefs.edit().putString("tips", body).apply() }
    }

    suspend fun fetchConfig(): AppConfig = withContext(Dispatchers.IO) {
        val body = download("config.json")
        parseConfig(body).also { prefs.edit().putString("config", body).apply() }
    }

    private fun download(file: String): String {
        // The timestamp stops phone and CDN caches from serving yesterday's file.
        val url = URL("${BuildConfig.DATA_URL}$file?t=${System.currentTimeMillis() / 60_000}")
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("Cache-Control", "no-cache")
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
