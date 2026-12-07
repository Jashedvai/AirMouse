package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.airMouseDataStore: DataStore<Preferences> by preferencesDataStore(name = "airmouse_prefs")

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    BENGALI("bn", "বাংলা"),
    HINDI("hi", "हिन्दी"),
    ARABIC("ar", "العربية"),
    SPANISH("es", "Español"),
    FRENCH("fr", "Français"),
    GERMAN("de", "Deutsch"),
    PORTUGUESE("pt", "Português"),
    JAPANESE("ja", "日本語"),
    KOREAN("ko", "한국어"),
    CHINESE("zh", "中文"),
    RUSSIAN("ru", "Русский"),
    TURKISH("tr", "Türkçe")
}

data class AirMouseSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val pointerSpeed: Float = 1.0f,
    val pointerAcceleration: Boolean = true,
    val scrollSensitivity: Float = 1.0f,
    val naturalScrolling: Boolean = false,
    val tapToClick: Boolean = true,
    val twoFingerRightClick: Boolean = true,
    val leftHandedMode: Boolean = false,
    val hapticFeedback: Boolean = true,
    val trackpadHeightDp: Int = 280,
    val autoReleaseModifiers: Boolean = true,
    val gyroSensitivity: Float = 1.0f,
    val gyroDeadZone: Float = 0.04f,
    val gyroSmoothing: Float = 0.45f,
    val gyroInvertX: Boolean = false,
    val gyroInvertY: Boolean = false,
    val gyroHoldToMove: Boolean = true,
    val presentationMinutes: Int = 15,
    val keepScreenAwakePresentation: Boolean = true,
    val presentationProfile: String = "PowerPoint",
    val lowLatencyMode: Boolean = true,
    val batterySaverMode: Boolean = false,
    val reducedMotion: Boolean = false
)

class AirMousePreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val POINTER_SPEED = floatPreferencesKey("pointer_speed")
        val POINTER_ACCEL = booleanPreferencesKey("pointer_accel")
        val SCROLL_SENSITIVITY = floatPreferencesKey("scroll_sensitivity")
        val NATURAL_SCROLL = booleanPreferencesKey("natural_scroll")
        val TAP_TO_CLICK = booleanPreferencesKey("tap_to_click")
        val TWO_FINGER_RIGHT_CLICK = booleanPreferencesKey("two_finger_right_click")
        val LEFT_HANDED = booleanPreferencesKey("left_handed")
        val HAPTIC = booleanPreferencesKey("haptic")
        val TRACKPAD_HEIGHT = intPreferencesKey("trackpad_height")
        val AUTO_RELEASE_MODS = booleanPreferencesKey("auto_release_modifiers")
        val GYRO_SENSITIVITY = floatPreferencesKey("gyro_sensitivity")
        val GYRO_DEAD_ZONE = floatPreferencesKey("gyro_dead_zone")
        val GYRO_SMOOTHING = floatPreferencesKey("gyro_smoothing")
        val GYRO_INVERT_X = booleanPreferencesKey("gyro_invert_x")
        val GYRO_INVERT_Y = booleanPreferencesKey("gyro_invert_y")
        val GYRO_HOLD_TO_MOVE = booleanPreferencesKey("gyro_hold_to_move")
        val PRESENTATION_MINUTES = intPreferencesKey("presentation_minutes")
        val KEEP_AWAKE = booleanPreferencesKey("keep_awake_presentation")
        val PRESENTATION_PROFILE = stringPreferencesKey("presentation_profile")
        val LOW_LATENCY = booleanPreferencesKey("low_latency")
        val BATTERY_SAVER = booleanPreferencesKey("battery_saver")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
    }

    val settingsFlow: Flow<AirMouseSettings> = context.airMouseDataStore.data.map { p ->
        fromPreferences(p)
    }

    suspend fun updateSettings(transform: (AirMouseSettings) -> AirMouseSettings) {
        context.airMouseDataStore.edit { p ->
            val current = fromPreferences(p)
            val next = transform(current)
            p[Keys.THEME_MODE] = next.themeMode.name
            p[Keys.LANGUAGE] = next.language.code
            p[Keys.POINTER_SPEED] = next.pointerSpeed.coerceIn(0.4f, 2.5f)
            p[Keys.POINTER_ACCEL] = next.pointerAcceleration
            p[Keys.SCROLL_SENSITIVITY] = next.scrollSensitivity.coerceIn(0.4f, 2.5f)
            p[Keys.NATURAL_SCROLL] = next.naturalScrolling
            p[Keys.TAP_TO_CLICK] = next.tapToClick
            p[Keys.TWO_FINGER_RIGHT_CLICK] = next.twoFingerRightClick
            p[Keys.LEFT_HANDED] = next.leftHandedMode
            p[Keys.HAPTIC] = next.hapticFeedback
            p[Keys.TRACKPAD_HEIGHT] = next.trackpadHeightDp.coerceIn(200, 420)
            p[Keys.AUTO_RELEASE_MODS] = next.autoReleaseModifiers
            p[Keys.GYRO_SENSITIVITY] = next.gyroSensitivity.coerceIn(0.4f, 2.5f)
            p[Keys.GYRO_DEAD_ZONE] = next.gyroDeadZone.coerceIn(0.01f, 0.20f)
            p[Keys.GYRO_SMOOTHING] = next.gyroSmoothing.coerceIn(0.20f, 0.85f)
            p[Keys.GYRO_INVERT_X] = next.gyroInvertX
            p[Keys.GYRO_INVERT_Y] = next.gyroInvertY
            p[Keys.GYRO_HOLD_TO_MOVE] = next.gyroHoldToMove
            p[Keys.PRESENTATION_MINUTES] = next.presentationMinutes.coerceIn(1, 180)
            p[Keys.KEEP_AWAKE] = next.keepScreenAwakePresentation
            p[Keys.PRESENTATION_PROFILE] = next.presentationProfile
            p[Keys.LOW_LATENCY] = next.lowLatencyMode
            p[Keys.BATTERY_SAVER] = next.batterySaverMode
            p[Keys.REDUCED_MOTION] = next.reducedMotion
        }
    }

    suspend fun resetToDefaults() {
        context.airMouseDataStore.edit { it.clear() }
    }

    private fun fromPreferences(p: Preferences): AirMouseSettings {
        return AirMouseSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(p[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            language = AppLanguage.entries.firstOrNull { it.code == p[Keys.LANGUAGE] }
                ?: AppLanguage.ENGLISH,
            pointerSpeed = (p[Keys.POINTER_SPEED] ?: 1.0f).coerceIn(0.4f, 2.5f),
            pointerAcceleration = p[Keys.POINTER_ACCEL] ?: true,
            scrollSensitivity = (p[Keys.SCROLL_SENSITIVITY] ?: 1.0f).coerceIn(0.4f, 2.5f),
            naturalScrolling = p[Keys.NATURAL_SCROLL] ?: false,
            tapToClick = p[Keys.TAP_TO_CLICK] ?: true,
            twoFingerRightClick = p[Keys.TWO_FINGER_RIGHT_CLICK] ?: true,
            leftHandedMode = p[Keys.LEFT_HANDED] ?: false,
            hapticFeedback = p[Keys.HAPTIC] ?: true,
            trackpadHeightDp = (p[Keys.TRACKPAD_HEIGHT] ?: 280).coerceIn(200, 420),
            autoReleaseModifiers = p[Keys.AUTO_RELEASE_MODS] ?: true,
            gyroSensitivity = (p[Keys.GYRO_SENSITIVITY] ?: 1.0f).coerceIn(0.4f, 2.5f),
            gyroDeadZone = (p[Keys.GYRO_DEAD_ZONE] ?: 0.04f).coerceIn(0.01f, 0.20f),
            gyroSmoothing = (p[Keys.GYRO_SMOOTHING] ?: 0.45f).coerceIn(0.20f, 0.85f),
            gyroInvertX = p[Keys.GYRO_INVERT_X] ?: false,
            gyroInvertY = p[Keys.GYRO_INVERT_Y] ?: false,
            gyroHoldToMove = p[Keys.GYRO_HOLD_TO_MOVE] ?: true,
            presentationMinutes = (p[Keys.PRESENTATION_MINUTES] ?: 15).coerceIn(1, 180),
            keepScreenAwakePresentation = p[Keys.KEEP_AWAKE] ?: true,
            presentationProfile = p[Keys.PRESENTATION_PROFILE] ?: "PowerPoint",
            lowLatencyMode = p[Keys.LOW_LATENCY] ?: true,
            batterySaverMode = p[Keys.BATTERY_SAVER] ?: false,
            reducedMotion = p[Keys.REDUCED_MOTION] ?: false
        )
    }
}
