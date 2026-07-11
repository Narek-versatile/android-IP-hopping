package com.iphopping.data

import android.content.Context
import org.json.JSONArray

/**
 * Persists rotation logs as a JSON array in SharedPreferences.
 * Newest entry first; capped so the file can't grow forever.
 */
class LogStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): List<LogEntry> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { LogEntry.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    /** Prepends [entry], trims to [MAX], persists, and returns the new list. */
    fun add(entry: LogEntry): List<LogEntry> {
        val updated = (listOf(entry) + load()).take(MAX)
        save(updated)
        return updated
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }

    private fun save(entries: List<LogEntry>) {
        val arr = JSONArray()
        entries.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    companion object {
        private const val PREFS = "ip_hopper_logs"
        private const val KEY = "entries"
        private const val MAX = 200
    }
}
