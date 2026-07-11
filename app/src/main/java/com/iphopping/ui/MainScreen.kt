package com.iphopping.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iphopping.Phase
import com.iphopping.UiState

@Composable
fun MainScreen(
    state: UiState,
    onRotate: () -> Unit,
    onGrant: () -> Unit,
    onResetCounter: () -> Unit,
    onRefreshIp: () -> Unit,
    onOpenLogs: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "IP Hopper",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Rotate your cellular IP with one tap",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onOpenLogs) {
                    Icon(Icons.Rounded.History, contentDescription = "Logs")
                }
            }

            Spacer(Modifier.height(16.dp))
            ShizukuStatusCard(state = state, onGrant = onGrant)

            Spacer(Modifier.height(12.dp))
            CurrentIpCard(state = state, onRefreshIp = onRefreshIp)

            Spacer(Modifier.weight(1f))
            RotateButton(state = state, onRotate = onRotate)
            Spacer(Modifier.height(24.dp))
            StatusLine(state = state)
            Spacer(Modifier.weight(1f))

            CounterRow(count = state.rotationCount, onReset = onResetCounter)
        }
    }
}

@Composable
private fun CurrentIpCard(state: UiState, onRefreshIp: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Current public IP",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = state.currentIp ?: "Tap refresh to load",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (state.ipLoading) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp).padding(end = 8.dp),
                )
            } else {
                IconButton(onClick = onRefreshIp) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh IP")
                }
            }
        }
    }
}

@Composable
private fun RotateButton(state: UiState, onRotate: () -> Unit) {
    val enabled = state.ready && !state.running
    val scheme = MaterialTheme.colorScheme

    val fill: Brush = when {
        state.running -> Brush.linearGradient(listOf(scheme.primary, scheme.secondary))
        enabled -> Brush.linearGradient(
            listOf(scheme.primary, scheme.primary.copy(alpha = 0.65f))
        )
        else -> SolidColor(scheme.surfaceVariant)
    }
    val contentColor = if (enabled || state.running) Color.White else scheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .size(230.dp)
            .clip(CircleShape)
            .background(fill)
            .clickable(enabled = enabled, onClick = onRotate),
        contentAlignment = Alignment.Center,
    ) {
        when {
            state.running && state.countdown != null -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = state.countdown.toString(),
                        fontSize = 72.sp,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                    )
                    Text("seconds", color = contentColor.copy(alpha = 0.8f))
                }
            }

            state.running -> {
                CircularProgressIndicator(
                    color = contentColor,
                    strokeWidth = 4.dp,
                    modifier = Modifier.size(56.dp),
                )
            }

            else -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Autorenew,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(60.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "TAP TO ROTATE",
                        color = contentColor,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusLine(state: UiState) {
    val color = when (state.phase) {
        Phase.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onBackground
    }
    Text(
        text = state.statusText,
        style = MaterialTheme.typography.titleMedium,
        color = color,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ShizukuStatusCard(state: UiState, onGrant: () -> Unit) {
    data class Info(val icon: ImageVector, val tint: Color, val msg: String, val showGrant: Boolean)

    val scheme = MaterialTheme.colorScheme
    val info = when {
        !state.shizukuAvailable -> Info(
            Icons.Rounded.Error,
            scheme.error,
            "Shizuku isn't running. Install the Shizuku app and start it (wireless debugging or ADB), then reopen this screen.",
            false,
        )

        !state.shizukuPermission -> Info(
            Icons.Rounded.Info,
            scheme.secondary,
            "Shizuku detected. Grant permission so IP Hopper can toggle airplane mode and WiFi.",
            true,
        )

        else -> Info(
            Icons.Rounded.CheckCircle,
            scheme.secondary,
            "Shizuku connected — ready to rotate.",
            false,
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(info.icon, contentDescription = null, tint = info.tint)
                Spacer(Modifier.size(12.dp))
                Text(
                    text = info.msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                )
            }
            if (info.showGrant) {
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onGrant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Grant Shizuku permission")
                }
            }
        }
    }
}

@Composable
private fun CounterRow(count: Int, onReset: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = "Rotations this session",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        TextButton(onClick = onReset, enabled = count > 0) {
            Text("Reset")
        }
    }
}
