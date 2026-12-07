package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TransportKind {
    BLUETOOTH_HID,
    WIFI_SECURE
}

enum class DeviceCategory {
    WINDOWS_PC,
    MAC_OS,
    LINUX_PC,
    SMART_TV
}

@Entity(tableName = "paired_devices")
data class PairedDeviceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val addressOrHost: String,
    val port: Int = 8443,
    val transport: TransportKind,
    val category: DeviceCategory = DeviceCategory.WINDOWS_PC,
    val fingerprint: String = "",
    val lastConnectedAt: Long = 0L,
    val isPinned: Boolean = false
)

@Entity(tableName = "custom_shortcuts")
data class CustomShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val category: String, // "PC", "Presentation", "TV", "Macro"
    val iconName: String,
    val keycapsLabel: String, // e.g. "Ctrl+C"
    val modifierMask: Int,
    val keyCodesCsv: String, // comma-separated HID usage IDs
    val stepDelayMs: Int = 40,
    val sortOrder: Int = 0,
    val isBuiltIn: Boolean = false
)

@Entity(tableName = "security_events")
data class SecurityEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val eventType: String,
    val deviceName: String,
    val detail: String
)

@Entity(tableName = "tv_apps")
data class TvAppEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val appId: String,
    val title: String,
    val category: String = "Media",
    val isFavorite: Boolean = false,
    val protocolHint: String = "receiver",
    val sortOrder: Int = 0
)
