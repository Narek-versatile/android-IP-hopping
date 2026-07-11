package com.iphopping

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iphopping.ui.LogsScreen
import com.iphopping.ui.MainScreen
import com.iphopping.ui.theme.IPHopperTheme
import rikka.shizuku.Shizuku

private enum class Screen { HOME, LOGS }

class MainActivity : ComponentActivity() {

    private val vm: RotationViewModel by viewModels()

    private val onBinderReceived = Shizuku.OnBinderReceivedListener { vm.refreshShizuku() }
    private val onBinderDead = Shizuku.OnBinderDeadListener { vm.refreshShizuku() }
    private val onPermissionResult =
        Shizuku.OnRequestPermissionResultListener { _, _ -> vm.refreshShizuku() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Shizuku.addBinderReceivedListenerSticky(onBinderReceived)
        Shizuku.addBinderDeadListener(onBinderDead)
        Shizuku.addRequestPermissionResultListener(onPermissionResult)

        setContent {
            IPHopperTheme {
                var screen by remember { mutableStateOf(Screen.HOME) }
                val state by vm.state.collectAsStateWithLifecycle()
                val logs by vm.logs.collectAsStateWithLifecycle()

                when (screen) {
                    Screen.HOME -> MainScreen(
                        state = state,
                        onRotate = vm::rotate,
                        onGrant = vm::requestPermission,
                        onResetCounter = vm::resetCounter,
                        onRefreshIp = vm::refreshCurrentIp,
                        onOpenLogs = { screen = Screen.LOGS },
                    )

                    Screen.LOGS -> {
                        BackHandler { screen = Screen.HOME }
                        LogsScreen(
                            logs = logs,
                            onBack = { screen = Screen.HOME },
                            onClear = vm::clearLogs,
                        )
                    }
                }
            }
        }

        vm.refreshShizuku()
    }

    override fun onResume() {
        super.onResume()
        // Catches the case where the user starts Shizuku or grants permission
        // in another app and then returns here.
        vm.refreshShizuku()
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(onBinderReceived)
        Shizuku.removeBinderDeadListener(onBinderDead)
        Shizuku.removeRequestPermissionResultListener(onPermissionResult)
        super.onDestroy()
    }
}
