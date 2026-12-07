package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.HidKeyCodes
import com.example.data.prefs.AirMouseSettings
import com.example.gyroscope.GyroState
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleCard
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.MonoFontFamily
import java.util.Locale
import kotlin.math.abs

@Composable
fun TrackpadScreen(
    settings: AirMouseSettings,
    gyroAvailable: Boolean,
    onMovePointer: (Float, Float) -> Unit,
    onScroll: (Float, Float) -> Unit,
    onClickMouse: (Int) -> Unit,
    onDoubleClickLeft: () -> Unit,
    onSetMouseButton: (Int, Boolean) -> Unit,
    onPointerSpeedChange: (Float) -> Unit,
    onScrollSensitivityChange: (Float) -> Unit,
    onNaturalScrollChange: (Boolean) -> Unit,
    onTapToClickChange: (Boolean) -> Unit,
    onOpenAirMouse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    var dragLockActive by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (dragLockActive) {
                onSetMouseButton(HidKeyCodes.MOUSE_LEFT, false)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Multi-touch precision trackpad surface with user-configurable height
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(settings.trackpadHeightDp.dp)
                    .testTag("trackpad_surface"),
                shape = RoundedCornerShape(16.dp),
                color = ext.surfaceRecessed,
                border = BorderStroke(1.dp, ext.borderStrong)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(
                            settings.tapToClick,
                            settings.twoFingerRightClick,
                            settings.leftHandedMode
                        ) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                val startTime = System.currentTimeMillis()
                                var totalTravel = 0f
                                var maxPointers = 1
                                var previousPositions = mapOf(down.id to down.position)
                                val edgeRailThreshold = size.width * 0.88f
                                val startedOnEdgeRail = down.position.x >= edgeRailThreshold

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressedPointers = event.changes.filter { it.pressed }
                                    maxPointers = maxOf(maxPointers, pressedPointers.size)

                                    if (event.type == PointerEventType.Move && pressedPointers.isNotEmpty()) {
                                        pressedPointers.forEach { it.consume() }
                                        if (pressedPointers.size >= 2) {
                                            val first = pressedPointers[0]
                                            val prev = previousPositions[first.id] ?: first.position
                                            val dx = first.position.x - prev.x
                                            val dy = first.position.y - prev.y
                                            totalTravel += abs(dx) + abs(dy)
                                            onScroll(dx, dy)
                                        } else {
                                            val p = pressedPointers[0]
                                            val prev = previousPositions[p.id] ?: p.position
                                            val dx = p.position.x - prev.x
                                            val dy = p.position.y - prev.y
                                            totalTravel += abs(dx) + abs(dy)
                                            if (startedOnEdgeRail) {
                                                onScroll(0f, dy)
                                            } else {
                                                onMovePointer(dx, dy)
                                            }
                                        }
                                        previousPositions = pressedPointers.associate { it.id to it.position }
                                    }

                                    if (pressedPointers.isEmpty()) {
                                        val duration = System.currentTimeMillis() - startTime
                                        if (totalTravel < 18f && duration < 260L) {
                                            val primaryMask = if (settings.leftHandedMode) {
                                                HidKeyCodes.MOUSE_RIGHT
                                            } else {
                                                HidKeyCodes.MOUSE_LEFT
                                            }
                                            val secondaryMask = if (settings.leftHandedMode) {
                                                HidKeyCodes.MOUSE_LEFT
                                            } else {
                                                HidKeyCodes.MOUSE_RIGHT
                                            }
                                            if (maxPointers >= 2 && settings.twoFingerRightClick) {
                                                onClickMouse(secondaryMask)
                                            } else if (settings.tapToClick) {
                                                onClickMouse(primaryMask)
                                            }
                                        }
                                        break
                                    }
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val railX = size.width * 0.88f
                        drawLine(
                            color = ext.border,
                            start = Offset(railX, 16.dp.toPx()),
                            end = Offset(railX, size.height - 16.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Centered crisp cursor indicator without glow
                    Surface(
                        modifier = Modifier
                            .size(56.dp)
                            .align(Alignment.Center),
                        shape = RoundedCornerShape(12.dp),
                        color = ext.card,
                        border = BorderStroke(1.dp, ext.borderStrong)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.NearMe,
                                contentDescription = "Trackpad cursor area",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Text(
                        text = if (settings.tapToClick) "Tap · Click · Scroll" else "Move · Click · Scroll",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                    )

                    if (dragLockActive) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = ext.accentSoft,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Text(
                                text = "Drag lock active",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Large L / Left Click and R / Right Click tactile buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val leftPrimary = !settings.leftHandedMode
                val leftMask = if (leftPrimary) HidKeyCodes.MOUSE_LEFT else HidKeyCodes.MOUSE_RIGHT
                val rightMask = if (leftPrimary) HidKeyCodes.MOUSE_RIGHT else HidKeyCodes.MOUSE_LEFT

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(72.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("mouse_left_button")
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onClickMouse(leftMask) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (leftPrimary) "L" else "R",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = if (leftPrimary) "Left click" else "Right click",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(72.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("mouse_right_button")
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onClickMouse(rightMask) },
                    shape = RoundedCornerShape(12.dp),
                    color = ext.card,
                    border = BorderStroke(1.dp, ext.borderStrong)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (leftPrimary) "R" else "L",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (leftPrimary) "Right click" else "Left click",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Dedicated interactive Scroll strip
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("trackpad_scroll_strip")
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            var prevPos = down.position
                            while (true) {
                                val event = awaitPointerEvent()
                                val p = event.changes.firstOrNull { it.pressed } ?: break
                                p.consume()
                                val dx = p.position.x - prevPos.x
                                val dy = p.position.y - prevPos.y
                                prevPos = p.position
                                onScroll(dx, dy)
                            }
                        }
                    },
                shape = RoundedCornerShape(12.dp),
                color = ext.card,
                border = BorderStroke(1.dp, ext.borderStrong)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UnfoldMore,
                        contentDescription = "Drag to scroll",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Scroll",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Compact secondary mouse controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConsoleButton(
                    label = "Middle",
                    onClick = { onClickMouse(HidKeyCodes.MOUSE_MIDDLE) },
                    modifier = Modifier.weight(1f),
                    testTag = "mouse_middle_button"
                )
                ConsoleButton(
                    label = "Drag",
                    icon = Icons.Rounded.DragIndicator,
                    primary = dragLockActive,
                    onClick = {
                        val next = !dragLockActive
                        dragLockActive = next
                        onSetMouseButton(HidKeyCodes.MOUSE_LEFT, next)
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "mouse_drag_toggle"
                )
                ConsoleButton(
                    label = "2x",
                    onClick = onDoubleClickLeft,
                    modifier = Modifier.weight(0.75f)
                )
                ConsoleButton(
                    label = "Back",
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onClick = { onClickMouse(HidKeyCodes.MOUSE_BACK) },
                    modifier = Modifier.weight(0.9f)
                )
                ConsoleButton(
                    label = "Fwd",
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    onClick = { onClickMouse(HidKeyCodes.MOUSE_FORWARD) },
                    modifier = Modifier.weight(0.9f)
                )
            }
        }

        // Pointer & scroll customization
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                val delta = settings.pointerSpeed - 1.0f
                val deltaStr = String.format(
                    Locale.US,
                    "%.1fx (%+.1fx vs 1.0x default)",
                    settings.pointerSpeed,
                    delta
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pointer speed",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = deltaStr,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = settings.pointerSpeed,
                    onValueChange = onPointerSpeedChange,
                    valueRange = 0.4f..2.5f
                )

                val scrollDelta = settings.scrollSensitivity - 1.0f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Scroll speed",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.1fx (%+.1fx vs 1.0x default)",
                            settings.scrollSensitivity,
                            scrollDelta
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Slider(
                    value = settings.scrollSensitivity,
                    onValueChange = onScrollSensitivityChange,
                    valueRange = 0.4f..2.5f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tap to click", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = settings.tapToClick, onCheckedChange = onTapToClickChange)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Natural scroll",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = settings.naturalScrolling,
                            onCheckedChange = onNaturalScrollChange
                        )
                    }
                    if (gyroAvailable) {
                        ConsoleButton(
                            label = "Air Mouse",
                            icon = Icons.Rounded.Sensors,
                            onClick = onOpenAirMouse,
                            height = 48.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AirMouseScreen(
    settings: AirMouseSettings,
    gyroState: GyroState,
    onStartGyro: () -> Unit,
    onStopGyro: () -> Unit,
    onCalibrate: () -> Unit,
    onRecenter: () -> Unit,
    onClickMouse: (Int) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onDeadZoneChange: (Float) -> Unit,
    onSmoothingChange: (Float) -> Unit,
    onInvertXChange: (Boolean) -> Unit,
    onInvertYChange: (Boolean) -> Unit,
    onHoldModeChange: (Boolean) -> Unit,
    onFallbackTrackpad: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current

    DisposableEffect(Unit) {
        onDispose {
            onStopGyro()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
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
                    Column {
                        Text(
                            text = if (gyroState.isHardwareAvailable) {
                                "Gyroscope sensor ready"
                            } else {
                                "Gyroscope unavailable on this device"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        val rateLabel = when {
                            settings.batterySaverMode -> "Battery saver rate"
                            settings.lowLatencyMode -> "Fastest rate"
                            else -> "Balanced rate"
                        }
                        Text(
                            text = when {
                                !gyroState.isHardwareAvailable -> "Use standard trackpad fallback for pointer control"
                                gyroState.isCalibrating -> "Sampling stationary baseline to cancel drift"
                                gyroState.isSuspendedForIdle -> "Suspended due to inactivity"
                                gyroState.isActive -> String.format(
                                    Locale.US,
                                    "Rate X %+.2f · Y %+.2f rad/s · %s",
                                    gyroState.rateXRadSec,
                                    gyroState.rateYRadSec,
                                    rateLabel
                                )
                                else -> "Motion tracking paused · $rateLabel"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Sensors,
                        contentDescription = null,
                        tint = if (gyroState.isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            ext.textMuted
                        },
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                if (!gyroState.isHardwareAvailable) {
                    ConsoleButton(
                        label = "Open Trackpad fallback",
                        icon = Icons.Rounded.TouchApp,
                        primary = true,
                        onClick = onFallbackTrackpad,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    if (settings.gyroHoldToMove) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .testTag("gyro_hold_pad")
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        down.consume()
                                        onStartGyro()
                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                event.changes.forEach { it.consume() }
                                                if (event.changes.none { it.pressed }) {
                                                    break
                                                }
                                            }
                                        } finally {
                                            onStopGyro()
                                        }
                                    }
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (gyroState.isActive) ext.accentSoft else ext.surfaceRecessed,
                            border = BorderStroke(
                                1.dp,
                                if (gyroState.isActive) MaterialTheme.colorScheme.primary else ext.borderStrong
                            )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PanTool,
                                    contentDescription = null,
                                    tint = if (gyroState.isActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (gyroState.isActive) "Tracking air motion" else "Hold here to move cursor",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    } else {
                        ConsoleButton(
                            label = if (gyroState.isActive) "Pause tracking" else "Start tracking",
                            icon = Icons.Rounded.Sensors,
                            primary = !gyroState.isActive,
                            onClick = { if (gyroState.isActive) onStopGyro() else onStartGyro() },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "gyro_toggle_button"
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConsoleButton(
                            label = "Left click",
                            primary = true,
                            onClick = { onClickMouse(HidKeyCodes.MOUSE_LEFT) },
                            modifier = Modifier.weight(1.2f)
                        )
                        ConsoleButton(
                            label = "Right click",
                            onClick = { onClickMouse(HidKeyCodes.MOUSE_RIGHT) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConsoleButton(
                            label = "Calibrate",
                            icon = Icons.Rounded.Tune,
                            onClick = onCalibrate,
                            modifier = Modifier.weight(1f),
                            testTag = "gyro_calibrate_button"
                        )
                        ConsoleButton(
                            label = "Recenter",
                            icon = Icons.Rounded.CenterFocusStrong,
                            onClick = onRecenter,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                val sensDelta = settings.gyroSensitivity - 1.0f
                Text(
                    text = String.format(
                        Locale.US,
                        "Sensitivity %.1fx (%+.1fx vs 1.0x default)",
                        settings.gyroSensitivity,
                        sensDelta
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Slider(
                    value = settings.gyroSensitivity,
                    onValueChange = onSensitivityChange,
                    valueRange = 0.4f..2.5f
                )

                val dzDelta = settings.gyroDeadZone - 0.04f
                Text(
                    text = String.format(
                        Locale.US,
                        "Dead zone %.2f rad/s (%+.2f vs 0.04 default)",
                        settings.gyroDeadZone,
                        dzDelta
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Slider(
                    value = settings.gyroDeadZone,
                    onValueChange = onDeadZoneChange,
                    valueRange = 0.01f..0.20f
                )

                val smoothDelta = settings.gyroSmoothing - 0.45f
                Text(
                    text = String.format(
                        Locale.US,
                        "Response factor %.2f (%+.2f vs 0.45 default)",
                        settings.gyroSmoothing,
                        smoothDelta
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Slider(
                    value = settings.gyroSmoothing,
                    onValueChange = onSmoothingChange,
                    valueRange = 0.20f..0.85f
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hold-to-move mode", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = settings.gyroHoldToMove, onCheckedChange = onHoldModeChange)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Invert X axis", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = settings.gyroInvertX, onCheckedChange = onInvertXChange)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Invert Y axis", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = settings.gyroInvertY, onCheckedChange = onInvertYChange)
                }
            }
        }
    }
}
