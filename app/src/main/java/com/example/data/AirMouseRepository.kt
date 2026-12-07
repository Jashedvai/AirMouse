package com.example.data

import com.example.bluetooth.BluetoothCapability
import com.example.core.ConnectionStatus
import com.example.core.HidKeyCodes
import com.example.core.TransportDiagnostics
import com.example.data.local.CustomShortcutDao
import com.example.data.local.CustomShortcutEntity
import com.example.data.local.PairedDeviceDao
import com.example.data.local.PairedDeviceEntity
import com.example.data.local.SecurityEventDao
import com.example.data.local.SecurityEventEntity
import com.example.data.local.TvAppDao
import com.example.data.local.TvAppEntity
import com.example.network.NetworkHealthSnapshot
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AirMouseRepository(
    private val deviceDao: PairedDeviceDao,
    private val shortcutDao: CustomShortcutDao,
    private val securityEventDao: SecurityEventDao,
    private val tvAppDao: TvAppDao
) {
    val pairedDevices: Flow<List<PairedDeviceEntity>> = deviceDao.observeDevices()
    val shortcuts: Flow<List<CustomShortcutEntity>> = shortcutDao.observeShortcuts()
    val securityEvents: Flow<List<SecurityEventEntity>> = securityEventDao.observeRecentEvents()
    val tvApps: Flow<List<TvAppEntity>> = tvAppDao.observeApps()

    suspend fun ensureDefaultShortcuts() {
        if (shortcutDao.count() > 0) return
        val defaults = listOf(
            CustomShortcutEntity(
                title = "Copy",
                category = "PC",
                iconName = "content_copy",
                keycapsLabel = "Ctrl+C",
                modifierMask = HidKeyCodes.MOD_LEFT_CTRL,
                keyCodesCsv = HidKeyCodes.KEY_C.toString(),
                sortOrder = 1,
                isBuiltIn = true
            ),
            CustomShortcutEntity(
                title = "Paste",
                category = "PC",
                iconName = "content_paste",
                keycapsLabel = "Ctrl+V",
                modifierMask = HidKeyCodes.MOD_LEFT_CTRL,
                keyCodesCsv = HidKeyCodes.KEY_V.toString(),
                sortOrder = 2,
                isBuiltIn = true
            ),
            CustomShortcutEntity(
                title = "Undo",
                category = "PC",
                iconName = "undo",
                keycapsLabel = "Ctrl+Z",
                modifierMask = HidKeyCodes.MOD_LEFT_CTRL,
                keyCodesCsv = HidKeyCodes.KEY_Z.toString(),
                sortOrder = 3,
                isBuiltIn = true
            ),
            CustomShortcutEntity(
                title = "Switch window",
                category = "PC",
                iconName = "tab",
                keycapsLabel = "Alt+Tab",
                modifierMask = HidKeyCodes.MOD_LEFT_ALT,
                keyCodesCsv = HidKeyCodes.KEY_TAB.toString(),
                sortOrder = 4,
                isBuiltIn = true
            ),
            CustomShortcutEntity(
                title = "Close window",
                category = "PC",
                iconName = "close",
                keycapsLabel = "Alt+F4",
                modifierMask = HidKeyCodes.MOD_LEFT_ALT,
                keyCodesCsv = HidKeyCodes.KEY_F4.toString(),
                sortOrder = 5,
                isBuiltIn = true
            ),
            CustomShortcutEntity(
                title = "Show desktop",
                category = "PC",
                iconName = "desktop",
                keycapsLabel = "Win+D",
                modifierMask = HidKeyCodes.MOD_LEFT_GUI,
                keyCodesCsv = HidKeyCodes.KEY_D.toString(),
                sortOrder = 6,
                isBuiltIn = true
            ),
            CustomShortcutEntity(
                title = "Lock screen",
                category = "PC",
                iconName = "lock",
                keycapsLabel = "Win+L",
                modifierMask = HidKeyCodes.MOD_LEFT_GUI,
                keyCodesCsv = HidKeyCodes.KEY_L.toString(),
                sortOrder = 7,
                isBuiltIn = true
            ),
            CustomShortcutEntity(
                title = "Task manager",
                category = "PC",
                iconName = "tune",
                keycapsLabel = "Ctrl+Shift+Esc",
                modifierMask = HidKeyCodes.MOD_LEFT_CTRL or HidKeyCodes.MOD_LEFT_SHIFT,
                keyCodesCsv = HidKeyCodes.KEY_ESC.toString(),
                sortOrder = 8,
                isBuiltIn = true
            ),
            CustomShortcutEntity(
                title = "Full screen",
                category = "Presentation",
                iconName = "fullscreen",
                keycapsLabel = "F11",
                modifierMask = 0,
                keyCodesCsv = HidKeyCodes.KEY_F11.toString(),
                sortOrder = 9,
                isBuiltIn = true
            )
        )
        shortcutDao.insertAll(defaults)
    }

    suspend fun saveDevice(device: PairedDeviceEntity): Long {
        val existing = deviceDao.findByAddress(device.addressOrHost)
        val merged = if (existing != null) {
            device.copy(id = existing.id)
        } else {
            device
        }
        return deviceDao.upsert(merged)
    }

    suspend fun renameDevice(id: Long, newName: String) {
        val cleaned = newName.trim().take(48)
        if (cleaned.isNotEmpty()) {
            deviceDao.renameById(id, cleaned)
        }
    }

    suspend fun deleteDevice(id: Long) = deviceDao.deleteById(id)

    suspend fun clearAllDevices() = deviceDao.clearAll()

    suspend fun saveTvApp(app: TvAppEntity): Long {
        val existing = tvAppDao.findByAppId(app.appId)
        val merged = if (existing != null) {
            app.copy(id = existing.id)
        } else {
            app
        }
        return tvAppDao.upsert(merged)
    }

    suspend fun toggleTvAppFavorite(id: Long, favorite: Boolean) = tvAppDao.setFavorite(id, favorite)

    suspend fun deleteTvApp(id: Long) = tvAppDao.deleteById(id)

    suspend fun saveShortcut(shortcut: CustomShortcutEntity): Long = shortcutDao.insert(shortcut)

    suspend fun deleteShortcut(id: Long) = shortcutDao.deleteById(id)

    suspend fun logSecurityEvent(eventType: String, deviceName: String, detail: String) {
        // Never persist typed text or sensitive secrets in security event log
        securityEventDao.insert(
            SecurityEventEntity(
                eventType = eventType,
                deviceName = deviceName,
                detail = detail
            )
        )
    }

    suspend fun clearSecurityEvents() = securityEventDao.clearAll()

    fun exportShortcutsJson(items: List<CustomShortcutEntity>): String {
        val root = JSONObject()
        root.put("format", "airmouse-shortcuts-v1")
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("title", item.title)
                    put("category", item.category)
                    put("iconName", item.iconName)
                    put("keycapsLabel", item.keycapsLabel)
                    put("modifierMask", item.modifierMask)
                    put("keyCodesCsv", item.keyCodesCsv)
                    put("stepDelayMs", item.stepDelayMs)
                }
            )
        }
        root.put("shortcuts", arr)
        return root.toString(2)
    }

    suspend fun importShortcutsJson(jsonString: String): Int {
        val root = JSONObject(jsonString)
        val arr = root.optJSONArray("shortcuts") ?: return 0
        var imported = 0
        for (i in 0 until minOf(arr.length(), 100)) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = obj.optString("title").trim().take(40)
            val keycaps = obj.optString("keycapsLabel").trim().take(40)
            val codes = obj.optString("keyCodesCsv").trim()
            if (title.isEmpty() || codes.isEmpty()) continue
            val parsedCodes = codes.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..255 }
                .take(16)
            if (parsedCodes.isEmpty()) continue
            shortcutDao.insert(
                CustomShortcutEntity(
                    title = title,
                    category = obj.optString("category", "PC").take(20),
                    iconName = obj.optString("iconName", "bolt").take(30),
                    keycapsLabel = keycaps.ifEmpty { "Macro" },
                    modifierMask = obj.optInt("modifierMask", 0) and 0xFF,
                    keyCodesCsv = parsedCodes.joinToString(","),
                    stepDelayMs = obj.optInt("stepDelayMs", 40).coerceIn(10, 1000),
                    isBuiltIn = false
                )
            )
            imported++
        }
        return imported
    }

    fun buildDiagnosticsReport(
        connectionStatus: ConnectionStatus,
        diagnostics: TransportDiagnostics,
        networkHealth: NetworkHealthSnapshot,
        btCapability: BluetoothCapability,
        recentEvents: List<SecurityEventEntity>,
        discoveredCount: Int,
        savedCount: Int
    ): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return buildString {
            appendLine("AirMouse Diagnostics Report")
            appendLine("Copyright 2026 Jashed")
            appendLine("Generated: ${fmt.format(Date())}")
            appendLine("---")
            appendLine("Network State: ${networkHealth.overallState.name}")
            appendLine("Wi-Fi Radio Enabled: ${networkHealth.wifiRadioEnabled}")
            appendLine("Wi-Fi LAN Connected: ${networkHealth.wifiLanConnected}")
            appendLine("Internet Validated: ${networkHealth.internetAvailable}")
            appendLine("Local mDNS Available: ${networkHealth.localDiscoveryAvailable}")
            appendLine("Discovered Local Receivers: $discoveredCount")
            appendLine("Saved Paired Devices: $savedCount")
            appendLine("---")
            appendLine("Bluetooth Supported: ${btCapability.isApiSupported && btCapability.hasBluetoothAdapter}")
            appendLine("Bluetooth Enabled: ${btCapability.isBluetoothEnabled}")
            appendLine("Bluetooth Permissions Granted: ${btCapability.hasPermissions}")
            appendLine("Bluetooth HID Profile Registered: ${btCapability.isHidProfileRegistered}")
            appendLine("Bluetooth Detail: ${btCapability.statusDetail}")
            appendLine("---")
            appendLine("Active Connection: $connectionStatus")
            appendLine("Total Input Events Sent: ${diagnostics.totalEventsSent}")
            appendLine("Current Rate: ${diagnostics.currentRatePerSec} events/s")
            appendLine("Last RTT Latency: ${diagnostics.lastLatencyMs ?: -1} ms")
            appendLine("---")
            appendLine("Recent Security and Transport Events (max 15):")
            if (recentEvents.isEmpty()) {
                appendLine("  (none)")
            } else {
                recentEvents.take(15).forEach { ev ->
                    appendLine("  [${fmt.format(Date(ev.timestamp))}] ${ev.eventType} | ${ev.deviceName} | ${ev.detail}")
                }
            }
        }
    }
}
