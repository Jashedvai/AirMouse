package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.bluetooth.BluetoothCapability
import com.example.core.ConnectionStatus
import com.example.core.TransportDiagnostics
import com.example.data.local.SecurityEventEntity
import com.example.network.DiscoveredReceiver
import com.example.network.LanConnectivityState
import com.example.network.NetworkHealthSnapshot
import com.example.ui.MirrorSessionState
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleCard
import com.example.ui.theme.LocalExtendedColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MirroringScreen(
    mirrorState: MirrorSessionState,
    networkHealth: NetworkHealthSnapshot,
    discoveredReceivers: List<DiscoveredReceiver>,
    isScanning: Boolean,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onSelectReceiver: (String) -> Unit,
    onSelectQuality: (String) -> Unit,
    onToggleAudio: (Boolean) -> Unit,
    onProjectionApproved: () -> Unit,
    onProjectionDenied: () -> Unit,
    onTogglePause: () -> Unit,
    onStopMirroring: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current

    val projectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            onProjectionApproved()
        } else {
            onProjectionDenied()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("mirroring_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenShare,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Screen Mirroring", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = when {
                                    mirrorState.isMirroring && mirrorState.isPaused -> "Paused"
                                    mirrorState.isMirroring -> "Capture permission active"
                                    !networkHealth.wifiLanConnected -> "Connect Wi-Fi on the same network as TV"
                                    else -> "Select target display and grant capture consent"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    ConsoleButton(
                        label = if (isScanning) "Stop" else "Scan",
                        icon = Icons.Rounded.Radar,
                        onClick = { if (isScanning) onStopDiscovery() else onStartDiscovery() },
                        testTag = "mirror_scan_button"
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (discoveredReceivers.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        discoveredReceivers.forEach { rx ->
                            val selected = mirrorState.selectedHost == rx.hostAddress
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectReceiver(rx.hostAddress) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) ext.accentSoft else ext.surfaceRecessed,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else ext.border
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(rx.serviceName, style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            "${rx.protocolLabel} · ${rx.hostAddress}:${rx.port}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = if (selected) "Selected" else "Select",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                Text("Stream quality", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("720p", "1080p").forEach { q ->
                        val selected = mirrorState.quality == q
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectQuality(q) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) ext.accentSoft else ext.surfaceRecessed,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else ext.border
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = q,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include device audio", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = mirrorState.audioEnabled, onCheckedChange = onToggleAudio)
                }

                Spacer(Modifier.height(12.dp))

                if (!mirrorState.isMirroring) {
                    ConsoleButton(
                        label = "Start Mirroring",
                        icon = Icons.Rounded.PlayArrow,
                        primary = true,
                        onClick = {
                            val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
                            if (mgr != null) {
                                runCatching {
                                    projectionLauncher.launch(mgr.createScreenCaptureIntent())
                                }.onFailure {
                                    onProjectionDenied()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "start_mirroring_button"
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConsoleButton(
                            label = if (mirrorState.isPaused) "Resume" else "Pause",
                            icon = if (mirrorState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            onClick = onTogglePause,
                            modifier = Modifier.weight(1f)
                        )
                        ConsoleButton(
                            label = "Stop Mirroring",
                            icon = Icons.Rounded.Stop,
                            danger = true,
                            onClick = onStopMirroring,
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }
        }

        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth(), recessed = true) {
                Text("Wireless display compatibility", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Bluetooth HID carries pointer and keyboard input only. For native Miracast or Chromecast TV displays, launch Android System Cast below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                ConsoleButton(
                    label = "Open System Cast",
                    icon = Icons.Rounded.Cast,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(AndroidSettings.ACTION_CAST_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "mirror_system_cast_button"
                )
            }
        }
    }
}

@Composable
fun DiagnosticsScreen(
    connectionStatus: ConnectionStatus,
    diagnostics: TransportDiagnostics,
    networkHealth: NetworkHealthSnapshot,
    btCapability: BluetoothCapability,
    isWifiScanning: Boolean,
    discoveredCount: Int,
    savedCount: Int,
    securityEvents: List<SecurityEventEntity>,
    onRunConnectionCheck: () -> Unit,
    onBuildReport: () -> String,
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    val dateFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    val exportReportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(onBuildReport().toByteArray(Charsets.UTF_8))
                }
                onShowFeedback("Diagnostics report exported")
            }.onFailure {
                onShowFeedback("Unable to export diagnostics report")
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("diagnostics_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Network and device health", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = when (networkHealth.overallState) {
                                LanConnectivityState.ONLINE -> "Wi-Fi LAN and internet reachable"
                                LanConnectivityState.LOCAL_ONLY -> "Connected to local Wi-Fi without internet"
                                LanConnectivityState.WIFI_DISABLED -> "Wi-Fi radio is turned off"
                                LanConnectivityState.OFFLINE -> "No active Wi-Fi or LAN connection"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ConsoleButton(
                        label = "Check",
                        icon = Icons.Rounded.Refresh,
                        primary = true,
                        onClick = onRunConnectionCheck,
                        testTag = "diagnostics_refresh_button"
                    )
                }

                Spacer(Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HealthStatusRow(
                        label = "Internet access",
                        value = if (networkHealth.internetAvailable) "Online" else "Offline",
                        healthy = networkHealth.internetAvailable
                    )
                    HealthStatusRow(
                        label = "Wi-Fi LAN",
                        value = when {
                            networkHealth.wifiLanConnected -> "Connected"
                            networkHealth.wifiRadioEnabled -> "Enabled, not joined"
                            else -> "Disabled"
                        },
                        healthy = networkHealth.wifiLanConnected
                    )
                    HealthStatusRow(
                        label = "Bluetooth HID",
                        value = when {
                            !btCapability.isApiSupported || !btCapability.hasBluetoothAdapter -> "Unsupported hardware"
                            !btCapability.hasPermissions -> "Nearby Devices permission needed"
                            !btCapability.isBluetoothEnabled -> "Bluetooth turned off"
                            btCapability.isHidProfileRegistered -> "Ready (${btCapability.statusDetail})"
                            else -> btCapability.statusDetail
                        },
                        healthy = btCapability.hasPermissions && btCapability.isBluetoothEnabled
                    )
                    HealthStatusRow(
                        label = "Local discovery",
                        value = when {
                            isWifiScanning -> "Scanning ($discoveredCount found)"
                            networkHealth.localDiscoveryAvailable -> "Ready ($discoveredCount cached)"
                            else -> "Requires Wi-Fi LAN"
                        },
                        healthy = networkHealth.localDiscoveryAvailable
                    )
                    HealthStatusRow(
                        label = "Active host",
                        value = when (connectionStatus) {
                            is ConnectionStatus.Connected -> "${connectionStatus.hostName} (${connectionStatus.address})"
                            is ConnectionStatus.Connecting -> "Connecting to ${connectionStatus.hostName}"
                            is ConnectionStatus.Error -> connectionStatus.message
                            ConnectionStatus.Offline -> "Disconnected ($savedCount saved hosts)"
                        },
                        healthy = connectionStatus is ConnectionStatus.Connected
                    )
                    HealthStatusRow(
                        label = "Packet telemetry",
                        value = "${diagnostics.totalEventsSent} sent · ${diagnostics.currentRatePerSec}/s · ${diagnostics.lastLatencyMs ?: 0} ms",
                        healthy = true
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Copy report",
                        icon = Icons.Rounded.ContentCopy,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("AirMouse Diagnostics", onBuildReport()))
                            onShowFeedback("Copied diagnostics report")
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "copy_diagnostics_button"
                    )
                    ConsoleButton(
                        label = "Export file",
                        icon = Icons.Rounded.Download,
                        onClick = {
                            exportReportLauncher.launch("airmouse_diagnostics.txt")
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "export_diagnostics_button"
                    )
                }
            }
        }

        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Text("Recent connection events", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                if (securityEvents.isEmpty()) {
                    Text(
                        text = "No connection or security events recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        securityEvents.take(15).forEach { ev ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                color = ext.surfaceRecessed,
                                border = BorderStroke(1.dp, ext.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${ev.eventType} · ${ev.deviceName}", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            ev.detail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = dateFormat.format(Date(ev.timestamp)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthStatusRow(
    label: String,
    value: String,
    healthy: Boolean
) {
    val ext = LocalExtendedColors.current
    val tint: Color = if (healthy) ext.connected else ext.textMuted
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = ext.surfaceRecessed,
        border = BorderStroke(1.dp, ext.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (healthy) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(label, style = MaterialTheme.typography.labelLarge)
                    Text(
                        value,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun NetworkHealthSummaryBanner(
    networkHealth: NetworkHealthSnapshot,
    btCapability: BluetoothCapability,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val title = when (networkHealth.overallState) {
        LanConnectivityState.ONLINE -> "Wi-Fi online · Bluetooth ${if (btCapability.isBluetoothEnabled) "on" else "off"}"
        LanConnectivityState.LOCAL_ONLY -> "Local Wi-Fi only · No internet"
        LanConnectivityState.WIFI_DISABLED -> "Wi-Fi disabled"
        LanConnectivityState.OFFLINE -> "No Wi-Fi LAN · Use Bluetooth HID"
    }
    val icon = if (networkHealth.wifiLanConnected) Icons.Rounded.Wifi else Icons.Rounded.Bluetooth
    val accent = if (networkHealth.wifiLanConnected) ext.connected else ext.warning

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenDiagnostics),
        shape = RoundedCornerShape(12.dp),
        color = ext.surfaceRecessed,
        border = BorderStroke(1.dp, ext.border)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.bodySmall)
            }
            Text(
                text = "Diagnostics",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
