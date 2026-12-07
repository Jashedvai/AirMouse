package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.bluetooth.BluetoothCapability
import com.example.bluetooth.BondedBluetoothHost
import com.example.data.local.PairedDeviceEntity
import com.example.data.local.SecurityEventEntity
import com.example.data.local.TransportKind
import com.example.data.prefs.AirMouseSettings
import com.example.data.prefs.AppLanguage
import com.example.network.DiscoveredReceiver
import com.example.network.NetworkHealthSnapshot
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleCard
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.ThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DevicesScreen(
    btCapability: BluetoothCapability,
    requiredBtPermissions: Array<String>,
    bondedHosts: List<BondedBluetoothHost>,
    discoveredReceivers: List<DiscoveredReceiver>,
    isWifiScanning: Boolean,
    wifiDiscoveryError: String?,
    wifiNetworkAvailable: Boolean,
    networkHealth: NetworkHealthSnapshot,
    pairedDevices: List<PairedDeviceEntity>,
    onPermissionsUpdated: () -> Unit,
    onRegisterHid: () -> Unit,
    onConnectBtHost: (BondedBluetoothHost) -> Unit,
    onStartWifiDiscovery: () -> Unit,
    onStopWifiDiscovery: () -> Unit,
    onConnectWifi: (host: String, port: Int, name: String, fp: String, pin: String) -> Unit,
    onPairQrString: (String) -> Unit,
    onConnectSaved: (PairedDeviceEntity) -> Unit,
    onRenameSaved: (PairedDeviceEntity, String) -> Unit,
    onRemoveSaved: (PairedDeviceEntity) -> Unit,
    onRunConnectionCheck: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    var manualHost by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf("8443") }
    var pairingPin by remember { mutableStateOf("") }
    var qrInput by remember { mutableStateOf("") }
    var showHelpDialog by remember { mutableStateOf(false) }
    var renamingDevice by remember { mutableStateOf<PairedDeviceEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onPermissionsUpdated()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("devices_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Live Network & Connectivity Health + Help / Refresh
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NetworkHealthSummaryBanner(
                    networkHealth = networkHealth,
                    btCapability = btCapability,
                    onOpenDiagnostics = onOpenDiagnostics
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Refresh status",
                        icon = Icons.Rounded.Refresh,
                        onClick = onRunConnectionCheck,
                        modifier = Modifier.weight(1f),
                        testTag = "devices_refresh_button"
                    )
                    ConsoleButton(
                        label = "Setup help",
                        icon = Icons.Rounded.HelpOutline,
                        onClick = { showHelpDialog = true },
                        modifier = Modifier.weight(1f),
                        testTag = "devices_help_button"
                    )
                }
            }
        }
        // Bluetooth HID Capability & Bonded Hosts
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bluetooth HID", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = btCapability.statusDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (btCapability.isHidProfileRegistered) {
                            Icons.Rounded.CheckCircleOutline
                        } else {
                            Icons.Rounded.Bluetooth
                        },
                        contentDescription = null,
                        tint = if (btCapability.isHidProfileRegistered) ext.connected else ext.textMuted
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!btCapability.hasPermissions) {
                        ConsoleButton(
                            label = "Grant Bluetooth",
                            icon = Icons.Rounded.Bluetooth,
                            primary = true,
                            onClick = { btPermLauncher.launch(requiredBtPermissions) },
                            modifier = Modifier.weight(1.2f),
                            testTag = "grant_bt_permission_button"
                        )
                    } else {
                        ConsoleButton(
                            label = if (btCapability.isHidProfileRegistered) "Refresh HID" else "Enable HID profile",
                            icon = Icons.Rounded.Bluetooth,
                            primary = !btCapability.isHidProfileRegistered,
                            onClick = onRegisterHid,
                            modifier = Modifier.weight(1.2f),
                            testTag = "register_hid_button"
                        )
                    }
                    ConsoleButton(
                        label = "System BT",
                        icon = Icons.Rounded.SettingsBluetooth,
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(AndroidSettings.ACTION_BLUETOOTH_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (bondedHosts.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Bonded hosts", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        bondedHosts.forEach { host ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onConnectBtHost(host) },
                                shape = RoundedCornerShape(8.dp),
                                color = ext.surfaceRecessed,
                                border = BorderStroke(1.dp, ext.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(host.name, style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            host.address,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "Connect",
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

        // Wi-Fi Receiver Discovery + QR / Manual IP
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Wi-Fi desktop receiver", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = when {
                                !wifiNetworkAvailable -> "Wi-Fi / LAN disconnected"
                                wifiDiscoveryError != null -> wifiDiscoveryError
                                isWifiScanning -> "Scanning local network"
                                else -> "mDNS discovery and manual TLS"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (wifiDiscoveryError != null || !wifiNetworkAvailable) {
                                ext.danger
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    ConsoleButton(
                        label = if (isWifiScanning) "Stop scan" else "Discover",
                        icon = Icons.Rounded.Radar,
                        primary = !isWifiScanning,
                        onClick = { if (isWifiScanning) onStopWifiDiscovery() else onStartWifiDiscovery() },
                        testTag = "wifi_discover_button"
                    )
                }

                if (discoveredReceivers.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        discoveredReceivers.forEach { rx ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (rx.supportsDirectAirMouse) {
                                            onConnectWifi(rx.hostAddress, rx.port, rx.serviceName, "", "")
                                        } else {
                                            onShowFeedback("${rx.protocolLabel} uses Android System Cast or Bluetooth HID")
                                            runCatching {
                                                context.startActivity(
                                                    Intent(AndroidSettings.ACTION_CAST_SETTINGS)
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        }
                                    },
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
                                        Text(rx.serviceName, style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            "${rx.protocolLabel} · ${rx.hostAddress}:${rx.port}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = if (rx.supportsDirectAirMouse) "Pair" else "Cast",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = qrInput,
                    onValueChange = { qrInput = it },
                    placeholder = { Text("Paste pairing link") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                ConsoleButton(
                    label = "Pair with link",
                    icon = Icons.Rounded.Link,
                    enabled = qrInput.isNotBlank(),
                    onClick = {
                        onPairQrString(qrInput)
                        qrInput = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))
                Text("Manual IPv4 / IPv6", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualHost,
                        onValueChange = { manualHost = it },
                        placeholder = { Text("192.168.1.42") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.7f)
                            .testTag("manual_ip_input")
                    )
                    OutlinedTextField(
                        value = manualPort,
                        onValueChange = { manualPort = it.filter { c -> c.isDigit() }.take(5) },
                        placeholder = { Text("8443") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_port_input")
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pairingPin,
                    onValueChange = { pairingPin = it.take(12) },
                    placeholder = { Text("Pairing PIN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                ConsoleButton(
                    label = "Connect via TLS",
                    icon = Icons.Rounded.Wifi,
                    primary = true,
                    enabled = manualHost.isNotBlank(),
                    onClick = {
                        val port = manualPort.toIntOrNull() ?: 8443
                        onConnectWifi(manualHost, port, manualHost, "", pairingPin)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "manual_wifi_connect_button"
                )
            }
        }

        // Saved devices list
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Text("Saved devices", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                if (pairedDevices.isEmpty()) {
                    Text(
                        text = "No saved devices. Paired hosts appear here after confirmation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pairedDevices.forEach { device ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                color = ext.surfaceRecessed,
                                border = BorderStroke(1.dp, ext.border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onConnectSaved(device) }
                                    ) {
                                        Text(device.name, style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            "${device.transport.name} · ${device.addressOrHost}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                renamingDevice = device
                                                renameText = device.name
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Rename ${device.name}"
                                            )
                                        }
                                        IconButton(onClick = { onRemoveSaved(device) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Revoke ${device.name}"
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
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("Device pairing guide", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "Bluetooth HID pairs directly with Windows, macOS, Linux, and Bluetooth-enabled Smart TVs with no extra software. For Wi-Fi control, telemetry, clipboard sync, and power actions, run AirMouseReceiver.exe on Windows (included under desktop/windows) on the same Wi-Fi network.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    renamingDevice?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingDevice = null },
            title = { Text("Rename device", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(48) },
                    singleLine = true,
                    placeholder = { Text("Device name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameText.isNotBlank(),
                    onClick = {
                        onRenameSaved(target, renameText)
                        renamingDevice = null
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingDevice = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun SettingsScreen(
    settings: AirMouseSettings,
    securityEvents: List<SecurityEventEntity>,
    savedDeviceCount: Int,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onPointerSpeedChange: (Float) -> Unit,
    onPointerAccelChange: (Boolean) -> Unit,
    onScrollSensitivityChange: (Float) -> Unit,
    onNaturalScrollChange: (Boolean) -> Unit,
    onTapToClickChange: (Boolean) -> Unit,
    onTwoFingerRightClickChange: (Boolean) -> Unit,
    onTrackpadHeightChange: (Int) -> Unit,
    onAutoReleaseModifiersChange: (Boolean) -> Unit,
    onGyroSmoothingChange: (Float) -> Unit,
    onLeftHandedChange: (Boolean) -> Unit,
    onHapticChange: (Boolean) -> Unit,
    onPresentationMinutesChange: (Int) -> Unit,
    onBatterySaverChange: (Boolean) -> Unit,
    onLowLatencyChange: (Boolean) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onResetDefaults: () -> Unit,
    onClearLogs: () -> Unit,
    onClearAllDevices: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val dateFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    var showClearDevicesConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Appearance & Theme
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = settings.themeMode == mode
                        val label = when (mode) {
                            ThemeMode.SYSTEM -> "System"
                            ThemeMode.LIGHT -> "Light"
                            ThemeMode.DARK -> "Dark"
                            ThemeMode.AMOLED -> "AMOLED"
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("theme_${mode.name.lowercase()}")
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onThemeChange(mode) },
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
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Language selector (13 languages)
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Text("Language", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppLanguage.entries) { lang ->
                        val selected = settings.language == lang
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onLanguageChange(lang) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) ext.accentSoft else ext.surfaceRecessed,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else ext.border
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lang.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Input, Trackpad, Keyboard & Ergonomics
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Text("Input and ergonomics", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))

                val speedDelta = settings.pointerSpeed - 1.0f
                Text(
                    text = String.format(
                        Locale.US,
                        "Pointer speed %.1fx (%+.1fx vs 1.0x default)",
                        settings.pointerSpeed,
                        speedDelta
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = settings.pointerSpeed,
                    onValueChange = onPointerSpeedChange,
                    valueRange = 0.4f..2.5f
                )

                val scrollDelta = settings.scrollSensitivity - 1.0f
                Text(
                    text = String.format(
                        Locale.US,
                        "Scroll speed %.1fx (%+.1fx vs 1.0x default)",
                        settings.scrollSensitivity,
                        scrollDelta
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = settings.scrollSensitivity,
                    onValueChange = onScrollSensitivityChange,
                    valueRange = 0.4f..2.5f
                )

                val heightDelta = settings.trackpadHeightDp - 280
                Text(
                    text = String.format(
                        Locale.US,
                        "Trackpad height %d dp (%+d dp vs 280 default)",
                        settings.trackpadHeightDp,
                        heightDelta
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = settings.trackpadHeightDp.toFloat(),
                    onValueChange = { onTrackpadHeightChange(it.toInt()) },
                    valueRange = 200f..420f
                )

                val smoothDelta = settings.gyroSmoothing - 0.45f
                Text(
                    text = String.format(
                        Locale.US,
                        "Gyro response factor %.2f (%+.2f vs 0.45 default)",
                        settings.gyroSmoothing,
                        smoothDelta
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = settings.gyroSmoothing,
                    onValueChange = onGyroSmoothingChange,
                    valueRange = 0.20f..0.85f
                )

                val presDelta = settings.presentationMinutes - 15
                Text(
                    text = String.format(
                        Locale.US,
                        "Presentation target %d min (%+d min vs 15 min default)",
                        settings.presentationMinutes,
                        presDelta
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = settings.presentationMinutes.toFloat(),
                    onValueChange = { onPresentationMinutesChange(it.toInt()) },
                    valueRange = 1f..90f
                )

                SettingToggleRow("Pointer acceleration", settings.pointerAcceleration, onPointerAccelChange)
                SettingToggleRow("Tap to click", settings.tapToClick, onTapToClickChange)
                SettingToggleRow("Two-finger right click", settings.twoFingerRightClick, onTwoFingerRightClickChange)
                SettingToggleRow("Natural scrolling", settings.naturalScrolling, onNaturalScrollChange)
                SettingToggleRow("Auto-release sticky modifiers", settings.autoReleaseModifiers, onAutoReleaseModifiersChange)
                SettingToggleRow("Left-handed layout", settings.leftHandedMode, onLeftHandedChange)
                SettingToggleRow("Haptic feedback", settings.hapticFeedback, onHapticChange)
                SettingToggleRow("Low-latency mode", settings.lowLatencyMode, onLowLatencyChange)
                SettingToggleRow("Battery saver suspension", settings.batterySaverMode, onBatterySaverChange)
                SettingToggleRow("Reduced motion", settings.reducedMotion, onReducedMotionChange)

                Spacer(Modifier.height(12.dp))
                ConsoleButton(
                    label = "Restore default settings",
                    onClick = onResetDefaults,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "reset_settings_button"
                )
            }
        }

        // Privacy & Security Event Log
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Privacy and security log", style = MaterialTheme.typography.titleMedium)
                    }
                    if (securityEvents.isNotEmpty()) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onClearLogs)
                                .padding(8.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "No cloud account, no telemetry, and no typed text stored. Pairing keys remain local.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (securityEvents.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        securityEvents.take(8).forEach { ev ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${ev.eventType} · ${ev.deviceName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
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

        // Diagnostics & Saved Device Management
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Text("Devices and diagnostics", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Inspect Wi-Fi, Bluetooth HID, and packet health or clear paired profiles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Diagnostics",
                        icon = Icons.Rounded.HealthAndSafety,
                        primary = true,
                        onClick = onOpenDiagnostics,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_diagnostics_button"
                    )
                    ConsoleButton(
                        label = "Clear devices ($savedDeviceCount)",
                        danger = savedDeviceCount > 0,
                        enabled = savedDeviceCount > 0,
                        onClick = { showClearDevicesConfirm = true },
                        modifier = Modifier.weight(1f),
                        testTag = "settings_clear_devices_button"
                    )
                }
            }
        }

        // Copyright footer
        item {
            Text(
                text = "AirMouse · All features unlocked · © 2026 Jashed",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )
        }
    }

    if (showClearDevicesConfirm) {
        AlertDialog(
            onDismissRequest = { showClearDevicesConfirm = false },
            title = { Text("Clear all saved devices", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = "Disconnects the active session and removes all saved Bluetooth and Wi-Fi host profiles.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllDevices()
                        showClearDevicesConfirm = false
                    }
                ) {
                    Text("Clear all")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDevicesConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
