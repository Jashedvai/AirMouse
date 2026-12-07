package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Sync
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.ConnectionStatus
import com.example.core.TransportDiagnostics
import com.example.data.local.TransportKind
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.MonoFontFamily
import java.util.Locale

/**
 * Standard neutral card on the 4dp grid with equal 16.dp padding and crisp 1.dp hairline border.
 * Outer radius 16.dp pairs concentrically with inner 8.dp elements at 8.dp gaps.
 */
@Composable
fun ConsoleCard(
    modifier: Modifier = Modifier,
    recessed: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalExtendedColors.current
    val bgColor = if (recessed) ext.surfaceRecessed else ext.card
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = bgColor,
        border = BorderStroke(1.dp, ext.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun ConsoleButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    testTag: String? = null
) {
    val ext = LocalExtendedColors.current
    val bg = when {
        !enabled -> ext.surfaceRecessed
        danger -> ext.danger
        primary -> MaterialTheme.colorScheme.primary
        else -> ext.card
    }
    val fg = when {
        !enabled -> ext.textMuted
        danger -> MaterialTheme.colorScheme.onError
        primary -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val border = when {
        primary || danger -> BorderStroke(1.dp, Color.Transparent)
        else -> BorderStroke(1.dp, ext.borderStrong)
    }

    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier
            .height(height)
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        color = bg,
        border = border
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Renders keyboard shortcuts and keys as crisp physical keycaps with monospaced text.
 */
@Composable
fun Keycap(
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val ext = LocalExtendedColors.current
    val bg = if (active) ext.accentSoft else ext.card
    val fg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val borderColor = if (active) MaterialTheme.colorScheme.primary else ext.borderStrong
    val shape = RoundedCornerShape(8.dp)

    Surface(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clip(shape)
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = bg,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Normal,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun KeycapSequence(
    combo: String,
    modifier: Modifier = Modifier
) {
    val parts = combo.split("+").map { it.trim() }.filter { it.isNotEmpty() }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        parts.forEach { part ->
            Keycap(label = part)
        }
    }
}

/**
 * Persistent connection status strip with one-tap emergency Stop/Release button.
 */
@Composable
fun ConnectionHeaderStrip(
    status: ConnectionStatus,
    diagnostics: TransportDiagnostics,
    onEmergencyStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val (icon, statusText, accentColor) = when (status) {
        is ConnectionStatus.Connected -> {
            val transportIcon = if (status.transport == TransportKind.BLUETOOTH_HID) {
                Icons.Rounded.BluetoothConnected
            } else {
                Icons.Rounded.Wifi
            }
            val modeLabel = if (status.transport == TransportKind.BLUETOOTH_HID) {
                "Bluetooth HID"
            } else {
                "Wi-Fi TLS"
            }
            Triple(transportIcon, "${status.hostName} ($modeLabel)", ext.connected)
        }
        is ConnectionStatus.Connecting -> {
            Triple(Icons.Rounded.Sync, "Connecting to ${status.hostName}", MaterialTheme.colorScheme.primary)
        }
        is ConnectionStatus.Error -> {
            Triple(Icons.Rounded.ErrorOutline, status.message, ext.danger)
        }
        ConnectionStatus.Offline -> {
            Triple(Icons.Rounded.LinkOff, "Offline", ext.textMuted)
        }
    }

    val latencyText = diagnostics.lastLatencyMs?.let { current ->
        val delta = diagnostics.previousLatencyMs?.let { prev ->
            val diff = current - prev
            when {
                diff < 0 -> " (${diff} ms vs prev)"
                diff > 0 -> " (+${diff} ms vs prev)"
                else -> " (0 ms vs prev)"
            }
        } ?: ""
        "${current} ms$delta"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ext.surfaceRecessed,
        border = BorderStroke(1.dp, ext.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = statusText,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (latencyText != null) {
                        Text(
                            text = "Latency $latencyText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (status !is ConnectionStatus.Offline) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("emergency_stop_button")
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onEmergencyStop),
                    shape = RoundedCornerShape(8.dp),
                    color = ext.danger
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StopCircle,
                            contentDescription = "Emergency stop and release all keys",
                            tint = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Stop",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onError
                        )
                    }
                }
            }
        }
    }
}

/**
 * Single spotlight chart: input packet rate over the last 16 seconds.
 * Uses strictly one highlight color (Cobalt) on a neutral grid — zero rainbow bars.
 */
@Composable
fun TelemetrySpotlightChart(
    diagnostics: TransportDiagnostics,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val highlight = MaterialTheme.colorScheme.primary
    val neutralBar = ext.border
    val gridLine = ext.border

    ConsoleCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Input throughput",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${diagnostics.currentRatePerSec} events/s vs 0 baseline",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = String.format(Locale.US, "%d sent", diagnostics.totalEventsSent),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(12.dp))

        val history = diagnostics.packetRateHistory
        val peak = (history.maxOrNull() ?: 0).coerceAtLeast(10)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
        ) {
            val barCount = history.size.coerceAtLeast(1)
            val gap = 6.dp.toPx()
            val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(4f)

            // Baseline and midpoint horizontal guides
            drawLine(
                color = gridLine,
                start = Offset(0f, size.height - 1f),
                end = Offset(size.width, size.height - 1f),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = gridLine.copy(alpha = 0.5f),
                start = Offset(0f, size.height * 0.5f),
                end = Offset(size.width, size.height * 0.5f),
                strokeWidth = 1.dp.toPx()
            )

            history.forEachIndexed { index, value ->
                val ratio = (value.toFloat() / peak.toFloat()).coerceIn(0.06f, 1f)
                val barHeight = size.height * ratio
                val x = index * (barWidth + gap)
                val y = size.height - barHeight
                val isRecent = index >= barCount - 3 && value > 0
                drawRoundRect(
                    color = if (isRecent) highlight else neutralBar,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }
    }
}
