package com.iphopping

import android.app.Application
import android.content.Context
import android.telephony.TelephonyManager
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.iphopping.data.LogEntry
import com.iphopping.data.LogStore
import com.iphopping.net.IpFetcher
import com.iphopping.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class Phase { IDLE, RUNNING, ERROR }

data class UiState(
    val phase: Phase = Phase.IDLE,
    val statusText: String = "Ready to rotate",
    val countdown: Int? = null,
    val rotationCount: Int = 0,
    val currentIp: String? = null,
    val ipLoading: Boolean = false,
    val shizukuAvailable: Boolean = false,
    val shizukuPermission: Boolean = false,
) {
    val ready: Boolean get() = shizukuAvailable && shizukuPermission
    val running: Boolean get() = phase == Phase.RUNNING
}

/**
 * Orchestrates one IP-rotation cycle:
 *   WiFi off -> airplane ON -> wait 10s -> airplane OFF -> mobile data ON.
 * Every toggle is a shell command executed through Shizuku. The public IP is
 * captured before and after so each attempt becomes a log entry.
 */
class RotationViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences(PREFS, 0)
    private val logStore = LogStore(app)

    private val _state = MutableStateFlow(
        UiState(rotationCount = prefs.getInt(KEY_COUNT, 0))
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _logs = MutableStateFlow(logStore.load())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    fun refreshShizuku() {
        val available = ShizukuManager.isAvailable()
        val granted = available && ShizukuManager.hasPermission()
        _state.value = _state.value.copy(
            shizukuAvailable = available,
            shizukuPermission = granted,
        )
    }

    fun requestPermission() = ShizukuManager.requestPermission()

    /** Fetches the current public IP for display on the home screen. */
    fun refreshCurrentIp() {
        if (_state.value.ipLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(ipLoading = true)
            val ip = IpFetcher.fetch()
            _state.value = _state.value.copy(currentIp = ip, ipLoading = false)
        }
    }

    fun rotate() {
        val current = _state.value
        if (current.running || !current.ready) return

        viewModelScope.launch(Dispatchers.IO) {
            val startedAt = System.currentTimeMillis()
            var oldIp: String? = current.currentIp
            try {
                set(phase = Phase.RUNNING, status = "Turning WiFi off…", countdown = null)
                run("svc wifi disable")
                delay(1500) // let cellular become the active network

                set(status = "Reading current IP…")
                oldIp = IpFetcher.fetch() ?: oldIp
                set(currentIp = oldIp)

                set(status = "Enabling airplane mode…")
                enableAirplane()

                for (s in AIRPLANE_WAIT_SECONDS downTo 1) {
                    set(status = "Airplane mode ON — reconnecting", countdown = s)
                    delay(1000)
                }

                set(status = "Disabling airplane mode…", countdown = null)
                disableAirplane()

                set(status = "Turning mobile data on…")
                run("svc data enable")
                // Keep WiFi off so the phone comes back on cellular, not WiFi.
                run("svc wifi disable")

                set(status = "Waiting for new IP…")
                val newIp = IpFetcher.fetchWithRetry()

                val newCount = _state.value.rotationCount + 1
                prefs.edit().putInt(KEY_COUNT, newCount).apply()

                val message = when {
                    newIp == null -> "Rotated, but couldn't read new IP"
                    oldIp == null -> "Rotated (no baseline IP)"
                    newIp != oldIp -> "IP changed"
                    else -> "IP unchanged — try again"
                }
                addLog(startedAt, oldIp, newIp, success = true, message = message)

                set(
                    phase = Phase.IDLE,
                    status = if (newIp != null && newIp != oldIp) "Done — IP rotated ✓" else message,
                    count = newCount,
                    currentIp = newIp ?: oldIp,
                )
            } catch (t: Throwable) {
                Log.e(TAG, "rotation failed", t)
                addLog(startedAt, oldIp, null, success = false, message = t.message ?: "Rotation failed")
                set(
                    phase = Phase.ERROR,
                    status = "Error: ${t.message ?: "unknown"}",
                    countdown = null,
                )
            }
        }
    }

    fun resetCounter() {
        prefs.edit().putInt(KEY_COUNT, 0).apply()
        _state.value = _state.value.copy(rotationCount = 0)
    }

    fun clearLogs() {
        logStore.clear()
        _logs.value = emptyList()
    }

    private fun addLog(
        startedAt: Long,
        oldIp: String?,
        newIp: String?,
        success: Boolean,
        message: String,
    ) {
        val entry = LogEntry(
            timestamp = startedAt,
            oldIp = oldIp,
            newIp = newIp,
            operator = operatorName(),
            success = success,
            message = message,
            durationMs = System.currentTimeMillis() - startedAt,
        )
        _logs.value = logStore.add(entry)
    }

    private fun operatorName(): String? = try {
        val tm = getApplication<Application>()
            .getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        tm?.networkOperatorName?.takeIf { it.isNotBlank() }
    } catch (t: Throwable) {
        null
    }

    private suspend fun enableAirplane() {
        if (!run("cmd connectivity airplane-mode enable")) {
            run("settings put global airplane_mode_on 1")
            run("am broadcast -a android.intent.action.AIRPLANE_MODE --ez state true")
        }
    }

    private suspend fun disableAirplane() {
        if (!run("cmd connectivity airplane-mode disable")) {
            run("settings put global airplane_mode_on 0")
            run("am broadcast -a android.intent.action.AIRPLANE_MODE --ez state false")
        }
    }

    /** Runs one command via Shizuku; returns true on exit code 0. */
    private suspend fun run(cmd: String): Boolean {
        val out = try {
            ShizukuManager.exec(cmd)
        } catch (t: Throwable) {
            Log.e(TAG, "exec threw for '$cmd'", t)
            return false
        }
        val code = out.lineSequence().firstOrNull()
            ?.substringAfter("exit=", "")
            ?.trim()
            ?.toIntOrNull() ?: -1
        if (code != 0) Log.w(TAG, "cmd '$cmd' -> $out")
        return code == 0
    }

    private fun set(
        phase: Phase? = null,
        status: String? = null,
        countdown: Int? = _state.value.countdown,
        count: Int? = null,
        currentIp: String? = _state.value.currentIp,
    ) {
        val cur = _state.value
        _state.value = cur.copy(
            phase = phase ?: cur.phase,
            statusText = status ?: cur.statusText,
            countdown = countdown,
            rotationCount = count ?: cur.rotationCount,
            currentIp = currentIp,
        )
    }

    companion object {
        private const val TAG = "IPHopper"
        private const val PREFS = "ip_hopper"
        private const val KEY_COUNT = "rotation_count"
        const val AIRPLANE_WAIT_SECONDS = 10
    }
}
