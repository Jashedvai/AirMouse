package com.example.ui.screens

import android.provider.OpenableColumns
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ConnectionStatus
import com.example.core.HidKeyCodes
import com.example.data.local.CustomShortcutEntity
import com.example.network.DesktopTelemetry
import com.example.network.PowerAction
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleCard
import com.example.ui.components.Keycap
import com.example.ui.components.KeycapSequence
import com.example.ui.theme.LocalExtendedColors

@Composable
fun ShortcutsScreen(
    shortcuts: List<CustomShortcutEntity>,
    isMacroRunning: Boolean,
    onRunShortcut: (CustomShortcutEntity) -> Unit,
    onCancelMacro: () -> Unit,
    onAddShortcut: (title: String, category: String, label: String, modMask: Int, codesCsv: String, delayMs: Int) -> Unit,
    onDeleteShortcut: (CustomShortcutEntity) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    var selectedCategory by remember { mutableStateOf("All") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(onExportJson().toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    onImportJson(input.readBytes().toString(Charsets.UTF_8))
                }
            }
        }
    }

    val categories = listOf("All", "PC", "Presentation", "TV", "Macro")
    val filtered = remember(shortcuts, selectedCategory) {
        if (selectedCategory == "All") shortcuts
        else shortcuts.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConsoleButton(
                    label = "New shortcut",
                    icon = Icons.Rounded.Add,
                    primary = true,
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.weight(1.3f),
                    testTag = "add_shortcut_button"
                )
                ConsoleButton(
                    label = "Export",
                    icon = Icons.Rounded.Upload,
                    onClick = { exportLauncher.launch("airmouse-shortcuts.json") },
                    modifier = Modifier.weight(0.9f)
                )
                ConsoleButton(
                    label = "Import",
                    icon = Icons.Rounded.Download,
                    onClick = { importLauncher.launch(arrayOf("application/json")) },
                    modifier = Modifier.weight(0.9f)
                )
            }
        }

        if (isMacroRunning) {
            item {
                ConsoleButton(
                    label = "Cancel active macro",
                    icon = Icons.Rounded.Cancel,
                    danger = true,
                    onClick = onCancelMacro,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    val selected = selectedCategory == cat
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedCategory = cat },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) ext.accentSoft else ext.card,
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
                                text = cat,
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

        items(filtered, key = { it.id }) { shortcut ->
            ConsoleCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shortcut_card_${shortcut.id}"),
                onClick = { onRunShortcut(shortcut) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = shortcut.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            KeycapSequence(combo = shortcut.keycapsLabel)
                        }
                    }
                    if (!shortcut.isBuiltIn) {
                        IconButton(onClick = { onDeleteShortcut(shortcut) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete ${shortcut.title}"
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateShortcutDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, cat, label, modMask, csv, delay ->
                onAddShortcut(title, cat, label, modMask, csv, delay)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun CreateShortcutDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int, String, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("PC") }
    var useCtrl by remember { mutableStateOf(true) }
    var useShift by remember { mutableStateOf(false) }
    var useAlt by remember { mutableStateOf(false) }
    var useWin by remember { mutableStateOf(false) }
    var selectedKeyUsage by remember { mutableIntStateOf(HidKeyCodes.KEY_C) }
    var delayMs by remember { mutableStateOf("40") }

    val availableKeys = listOf(
        "A" to HidKeyCodes.KEY_A, "C" to HidKeyCodes.KEY_C, "V" to HidKeyCodes.KEY_V,
        "X" to HidKeyCodes.KEY_X, "Z" to HidKeyCodes.KEY_Z, "S" to HidKeyCodes.KEY_S,
        "Tab" to HidKeyCodes.KEY_TAB, "Esc" to HidKeyCodes.KEY_ESC,
        "F5" to HidKeyCodes.KEY_F5, "F11" to HidKeyCodes.KEY_F11,
        "Enter" to HidKeyCodes.KEY_ENTER, "Space" to HidKeyCodes.KEY_SPACE
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create shortcut") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Shortcut name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Keycap("Ctrl", active = useCtrl, onClick = { useCtrl = !useCtrl })
                    Keycap("Shift", active = useShift, onClick = { useShift = !useShift })
                    Keycap("Alt", active = useAlt, onClick = { useAlt = !useAlt })
                    Keycap("Win", active = useWin, onClick = { useWin = !useWin })
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(availableKeys) { (label, code) ->
                        Keycap(
                            label = label,
                            active = selectedKeyUsage == code,
                            onClick = { selectedKeyUsage = code }
                        )
                    }
                }
                OutlinedTextField(
                    value = delayMs,
                    onValueChange = { delayMs = it.filter { c -> c.isDigit() } },
                    placeholder = { Text("Delay ms") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val mod = (if (useCtrl) HidKeyCodes.MOD_LEFT_CTRL else 0) or
                        (if (useShift) HidKeyCodes.MOD_LEFT_SHIFT else 0) or
                        (if (useAlt) HidKeyCodes.MOD_LEFT_ALT else 0) or
                        (if (useWin) HidKeyCodes.MOD_LEFT_GUI else 0)
                    val parts = buildList {
                        if (useCtrl) add("Ctrl")
                        if (useShift) add("Shift")
                        if (useAlt) add("Alt")
                        if (useWin) add("Win")
                        add(HidKeyCodes.labelForUsage(selectedKeyUsage))
                    }
                    onSave(
                        title.ifBlank { parts.joinToString("+") },
                        category,
                        parts.joinToString("+"),
                        mod,
                        selectedKeyUsage.toString(),
                        delayMs.toIntOrNull() ?: 40
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PcRemoteScreen(
    connectionStatus: ConnectionStatus,
    telemetry: DesktopTelemetry,
    onPowerAction: (PowerAction) -> Unit,
    onSyncClipboard: (String) -> Unit,
    onLaunchApp: (String) -> Unit,
    onPrepareFileTransfer: (String, Long, String) -> Unit,
    onOpenDevices: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var clipboardText by remember { mutableStateOf("") }
    var pendingPowerAction by remember { mutableStateOf<PowerAction?>(null) }
    var lastSelectedFile by remember { mutableStateOf<String?>(null) }

    val supportsDesktop = connectionStatus is ConnectionStatus.Connected &&
        connectionStatus.supportsDesktopFeatures

    // Zero-permission SAF document picker
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                var name = "file"
                var size = 0L
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (c.moveToFirst()) {
                        if (nameIdx >= 0) name = c.getString(nameIdx) ?: name
                        if (sizeIdx >= 0) size = c.getLong(sizeIdx)
                    }
                }
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                lastSelectedFile = "$name (${size / 1024} KB)"
                onPrepareFileTransfer(name, size, mime)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!supportsDesktop) {
            item {
                ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Wi-Fi desktop receiver required",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Bluetooth HID handles mouse, keyboard, media, and slides without PC software. System telemetry, file transfer, power actions, and clipboard sync require the portable Rust receiver on LAN.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    ConsoleButton(
                        label = "Pair Wi-Fi receiver",
                        primary = true,
                        onClick = onOpenDevices,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // System telemetry card
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Text("Host telemetry", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryStat(
                        label = "OS",
                        value = telemetry.osName.ifEmpty { "Unavailable" },
                        icon = Icons.Rounded.Computer,
                        modifier = Modifier.weight(1.2f)
                    )
                    TelemetryStat(
                        label = "CPU",
                        value = telemetry.cpuLoadPercent?.let { "$it%" } ?: "--",
                        icon = Icons.Rounded.Memory,
                        modifier = Modifier.weight(0.9f)
                    )
                    TelemetryStat(
                        label = "Battery",
                        value = telemetry.batteryPercent?.let { "$it%" } ?: "--",
                        icon = Icons.Rounded.BatteryStd,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                if (telemetry.resolution.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DesktopWindows, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${telemetry.monitorCount ?: 1} display · ${telemetry.resolution}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        // Power controls (confirmation required for sleep/restart/shutdown)
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Text("Power controls", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Lock",
                        icon = Icons.Rounded.Lock,
                        enabled = supportsDesktop,
                        onClick = { onPowerAction(PowerAction.LOCK) },
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = "Sleep",
                        icon = Icons.Rounded.Nightlight,
                        enabled = supportsDesktop,
                        onClick = { pendingPowerAction = PowerAction.SLEEP },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Restart",
                        icon = Icons.Rounded.RestartAlt,
                        enabled = supportsDesktop,
                        onClick = { pendingPowerAction = PowerAction.RESTART },
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = "Shut down",
                        icon = Icons.Rounded.PowerSettingsNew,
                        danger = supportsDesktop,
                        enabled = supportsDesktop,
                        onClick = { pendingPowerAction = PowerAction.SHUTDOWN },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Clipboard sync & Allowlisted app launcher
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Text("Clipboard sync", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = clipboardText,
                    onValueChange = { clipboardText = it },
                    placeholder = { Text("Text for host clipboard") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                ConsoleButton(
                    label = "Sync clipboard",
                    icon = Icons.Rounded.ContentPaste,
                    enabled = supportsDesktop && clipboardText.isNotBlank(),
                    onClick = {
                        onSyncClipboard(clipboardText)
                        clipboardText = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))
                Text("Allowlisted apps", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Browser",
                        icon = Icons.Rounded.Launch,
                        enabled = supportsDesktop,
                        onClick = { onLaunchApp("browser") },
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = "Files",
                        icon = Icons.Rounded.FolderOpen,
                        enabled = supportsDesktop,
                        onClick = { onLaunchApp("files") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Secure file transfer via zero-permission SAF picker
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Text("File transfer", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = lastSelectedFile ?: "Select a file up to 50 MB via system document picker",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                ConsoleButton(
                    label = "Choose file to send",
                    icon = Icons.Rounded.UploadFile,
                    enabled = supportsDesktop,
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    pendingPowerAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingPowerAction = null },
            title = { Text("Confirm ${action.wireName}") },
            text = { Text("Send ${action.wireName} command to the connected desktop receiver?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onPowerAction(action)
                        pendingPowerAction = null
                    }
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPowerAction = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun TelemetryStat(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = ext.surfaceRecessed,
        border = BorderStroke(1.dp, ext.border)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
