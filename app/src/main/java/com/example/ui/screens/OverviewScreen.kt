package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ConnectionStatus
import com.example.core.TransportDiagnostics
import com.example.data.local.PairedDeviceEntity
import com.example.data.local.TransportKind
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleCard
import com.example.ui.components.KeycapSequence
import com.example.ui.components.TelemetrySpotlightChart
import com.example.ui.theme.LocalExtendedColors

@Composable
fun OverviewScreen(
    connectionStatus: ConnectionStatus,
    selectedTransport: TransportKind,
    diagnostics: TransportDiagnostics,
    pairedDevices: List<PairedDeviceEntity>,
    onSelectTransport: (TransportKind) -> Unit,
    onNavigateRoute: (String) -> Unit,
    onConnectDevice: (PairedDeviceEntity) -> Unit,
    onEmergencyDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("overview_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Centered hardware identity & host connection card (modeled on reference Screen 1)
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier.size(56.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.NearMe,
                                contentDescription = "AirMouse controller",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    val isConnected = connectionStatus is ConnectionStatus.Connected
                    val badgeBg = if (isConnected) ext.accentSoft else ext.surfaceRecessed
                    val badgeFg = if (isConnected) ext.connected else ext.textMuted
                    val badgeLabel = when (connectionStatus) {
                        is ConnectionStatus.Connected -> "Connected"
                        is ConnectionStatus.Connecting -> "Connecting"
                        is ConnectionStatus.Error -> "Error"
                        ConnectionStatus.Offline -> "Offline"
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeBg,
                        border = BorderStroke(1.dp, ext.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isConnected) Icons.Rounded.CheckCircle else Icons.Rounded.LinkOff,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Host status row with chevron to Devices
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onNavigateRoute("devices") },
                        shape = RoundedCornerShape(12.dp),
                        color = ext.surfaceRecessed,
                        border = BorderStroke(1.dp, ext.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when (connectionStatus) {
                                        is ConnectionStatus.Connected ->
                                            if (connectionStatus.transport == TransportKind.BLUETOOTH_HID) {
                                                Icons.Rounded.Bluetooth
                                            } else {
                                                Icons.Rounded.Wifi
                                            }
                                        else -> Icons.Rounded.Computer
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = when (connectionStatus) {
                                            is ConnectionStatus.Connected -> "Connected to ${connectionStatus.hostName}"
                                            is ConnectionStatus.Connecting -> "Connecting to ${connectionStatus.hostName}"
                                            is ConnectionStatus.Error -> connectionStatus.message
                                            ConnectionStatus.Offline -> "No host connected"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when (connectionStatus) {
                                            is ConnectionStatus.Connected -> connectionStatus.address
                                            else -> "Tap to manage Bluetooth HID or Wi-Fi hosts"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Open devices",
                                tint = ext.textMuted
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Transport selection pair
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TransportModeTile(
                            title = "Bluetooth HID",
                            subtitle = "No PC app",
                            icon = Icons.Rounded.Bluetooth,
                            selected = selectedTransport == TransportKind.BLUETOOTH_HID,
                            onClick = { onSelectTransport(TransportKind.BLUETOOTH_HID) },
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("mode_bluetooth_tile")
                        )
                        TransportModeTile(
                            title = "Wi-Fi Remote",
                            subtitle = "Desktop receiver",
                            icon = Icons.Rounded.Wifi,
                            selected = selectedTransport == TransportKind.WIFI_SECURE,
                            onClick = { onSelectTransport(TransportKind.WIFI_SECURE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_wifi_tile")
                        )
                    }

                    if (connectionStatus is ConnectionStatus.Connected) {
                        Spacer(Modifier.height(12.dp))
                        ConsoleButton(
                            label = "Disconnect host",
                            danger = true,
                            onClick = onEmergencyDisconnect,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "overview_disconnect_button"
                        )
                    }
                }
            }
        }

        // 2-column remote deck matching reference Screen 1 with varied card widths
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Remote modes",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickSurfaceCard(
                        title = "Mouse Mode",
                        subtitle = "Gyroscope air pointer",
                        icon = Icons.Rounded.Sensors,
                        shortcutHint = null,
                        featured = true,
                        onClick = { onNavigateRoute("airmouse") },
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("quick_airmouse_card")
                    )
                    QuickSurfaceCard(
                        title = "Keyboard",
                        subtitle = "QWERTY & numpad",
                        icon = Icons.Rounded.Keyboard,
                        shortcutHint = "Ctrl+C",
                        featured = false,
                        onClick = { onNavigateRoute("keyboard") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_keyboard_card")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickSurfaceCard(
                        title = "Trackpad",
                        subtitle = "Touch & scroll",
                        icon = Icons.Rounded.TouchApp,
                        shortcutHint = null,
                        featured = false,
                        onClick = { onNavigateRoute("trackpad") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_trackpad_card")
                    )
                    QuickSurfaceCard(
                        title = "Presentation",
                        subtitle = "Slide clicker & timer",
                        icon = Icons.Rounded.Slideshow,
                        shortcutHint = "F5",
                        featured = false,
                        onClick = { onNavigateRoute("present") },
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("quick_present_card")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickSurfaceCard(
                        title = "TV Remote",
                        subtitle = "D-pad & media",
                        icon = Icons.Rounded.Tv,
                        shortcutHint = null,
                        featured = false,
                        onClick = { onNavigateRoute("tv") },
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("quick_tv_card")
                    )
                    QuickSurfaceCard(
                        title = "Shortcuts",
                        subtitle = "Macros",
                        icon = Icons.Rounded.Bolt,
                        shortcutHint = null,
                        featured = false,
                        onClick = { onNavigateRoute("shortcuts") },
                        modifier = Modifier
                            .weight(0.95f)
                            .testTag("quick_shortcuts_card")
                    )
                    QuickSurfaceCard(
                        title = "PC Remote",
                        subtitle = "Wi-Fi",
                        icon = Icons.Rounded.Computer,
                        shortcutHint = null,
                        featured = false,
                        onClick = { onNavigateRoute("pcremote") },
                        modifier = Modifier
                            .weight(0.95f)
                            .testTag("quick_pcremote_card")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickSurfaceCard(
                        title = "TV Apps",
                        subtitle = "Channels & shortcuts",
                        icon = Icons.Rounded.Apps,
                        shortcutHint = null,
                        featured = false,
                        onClick = { onNavigateRoute("tv_apps") },
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("quick_tv_apps_card")
                    )
                    QuickSurfaceCard(
                        title = "Media Cast",
                        subtitle = "Photos, video, web",
                        icon = Icons.Rounded.Cast,
                        shortcutHint = null,
                        featured = false,
                        onClick = { onNavigateRoute("cast") },
                        modifier = Modifier
                            .weight(1.15f)
                            .testTag("quick_cast_card")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickSurfaceCard(
                        title = "Mirroring",
                        subtitle = "Display & System Cast",
                        icon = Icons.Rounded.ScreenShare,
                        shortcutHint = null,
                        featured = false,
                        onClick = { onNavigateRoute("mirroring") },
                        modifier = Modifier
                            .weight(1.15f)
                            .testTag("quick_mirroring_card")
                    )
                    QuickSurfaceCard(
                        title = "Diagnostics",
                        subtitle = "Network & BT health",
                        icon = Icons.Rounded.HealthAndSafety,
                        shortcutHint = null,
                        featured = false,
                        onClick = { onNavigateRoute("diagnostics") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_diagnostics_card")
                    )
                }
            }
        }

        // Single spotlight chart (one cobalt highlight color, zero rainbow bars)
        item {
            TelemetrySpotlightChart(diagnostics = diagnostics)
        }

        // Saved hosts
        if (pairedDevices.isNotEmpty()) {
            item {
                ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent hosts",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${pairedDevices.size} saved",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pairedDevices.take(3).forEach { device ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onConnectDevice(device) },
                                shape = RoundedCornerShape(8.dp),
                                color = ext.surfaceRecessed,
                                border = BorderStroke(1.dp, ext.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (device.transport == TransportKind.BLUETOOTH_HID) {
                                                Icons.Rounded.Bluetooth
                                            } else {
                                                Icons.Rounded.Wifi
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(device.name, style = MaterialTheme.typography.bodyLarge)
                                            Text(
                                                device.addressOrHost,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Connect",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Platform capability summary & copyright
        item {
            Text(
                text = "Windows · macOS · Linux · Smart TV · © 2026 Jashed",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun TransportModeTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val bg = if (selected) ext.accentSoft else ext.surfaceRecessed
    val border = if (selected) MaterialTheme.colorScheme.primary else ext.border
    val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickSurfaceCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    shortcutHint: String?,
    featured: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val bg = if (featured) MaterialTheme.colorScheme.primary else ext.card
    val fg = if (featured) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val subFg = if (featured) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
    val border = if (featured) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, ext.border)

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = border
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(22.dp)
                )
                if (shortcutHint != null) {
                    KeycapSequence(combo = shortcutHint)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
