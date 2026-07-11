package com.iphopping.data

import org.json.JSONObject

/** One rotation attempt, as shown on the Logs page. */
data class LogEntry(
    val timestamp: Long,
    val oldIp: String?,
    val newIp: String?,
    val operator: String?,
    val success: Boolean,
    val message: String,
    val durationMs: Long,
) {
    /** True when we actually observed the public IP change. */
    val ipChanged: Boolean
        get() = success && oldIp != null && newIp != null && oldIp != newIp

    fun toJson(): JSONObject = JSONObject().apply {
        put("ts", timestamp)
        put("old", oldIp ?: JSONObject.NULL)
        put("new", newIp ?: JSONObject.NULL)
        put("op", operator ?: JSONObject.NULL)
        put("ok", success)
        put("msg", message)
        put("dur", durationMs)
    }

    companion object {
        fun fromJson(o: JSONObject) = LogEntry(
            timestamp = o.optLong("ts"),
            oldIp = o.optStringOrNull("old"),
            newIp = o.optStringOrNull("new"),
            operator = o.optStringOrNull("op"),
            success = o.optBoolean("ok"),
            message = o.optString("msg", ""),
            durationMs = o.optLong("dur"),
        )

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (isNull(key)) null else optString(key, null)
    }
}
