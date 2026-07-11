package com.iphopping.shizuku

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import com.iphopping.BuildConfig
import com.iphopping.IUserService
import com.iphopping.UserService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku

/**
 * Thin wrapper around Shizuku: availability/permission checks plus binding to
 * our [UserService] and forwarding shell commands to it.
 */
object ShizukuManager {

    private const val TAG = "IPHopper/Shizuku"
    const val PERMISSION_REQUEST_CODE = 4711
    private const val BIND_TIMEOUT_MS = 15_000L

    @Volatile
    private var userService: IUserService? = null
    private var pending: CompletableDeferred<IUserService>? = null

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, UserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("ipservice")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder == null || !binder.pingBinder()) {
                pending?.completeExceptionally(IllegalStateException("Shizuku returned a dead binder"))
                return
            }
            val service = IUserService.Stub.asInterface(binder)
            userService = service
            pending?.complete(service)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
            pending = null
        }
    }

    /** Is the Shizuku service running and reachable right now? */
    fun isAvailable(): Boolean = try {
        Shizuku.pingBinder()
    } catch (t: Throwable) {
        false
    }

    fun hasPermission(): Boolean = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (t: Throwable) {
        false
    }

    fun requestPermission() {
        try {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        } catch (t: Throwable) {
            Log.e(TAG, "requestPermission failed", t)
        }
    }

    /** Binds the user service on first use and reuses it afterwards. */
    private suspend fun service(): IUserService {
        userService?.let { return it }

        val deferred = pending ?: CompletableDeferred<IUserService>().also { d ->
            pending = d
            try {
                Shizuku.bindUserService(userServiceArgs, connection)
            } catch (t: Throwable) {
                pending = null
                d.completeExceptionally(t)
            }
        }

        return try {
            withTimeout(BIND_TIMEOUT_MS) { deferred.await() }
        } catch (t: Throwable) {
            // Let the next call retry from scratch instead of awaiting a
            // deferred that will never complete.
            pending = null
            throw t
        }
    }

    suspend fun exec(command: String): String = service().exec(command)

    fun unbind() {
        try {
            Shizuku.unbindUserService(userServiceArgs, connection, true)
        } catch (t: Throwable) {
            Log.w(TAG, "unbind failed", t)
        }
        userService = null
        pending = null
    }
}
