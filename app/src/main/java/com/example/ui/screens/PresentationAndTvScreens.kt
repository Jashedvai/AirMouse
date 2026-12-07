package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.HidKeyCodes
import com.example.data.prefs.AirMouseSettings
import com.example.ui.PresentationTimerState
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleCard
import com.example.ui.components.Keycap
import com.example.ui.components.KeycapSequence
import com.example.ui.theme.LocalExtendedColors
import java.util.Locale

private val PRESENTATION_PROFILES = listOf(
    "PowerPoint", "Google Slides", "Keynote", "Impress", "Prezi", "Generic"
)

private data class PresentationKeySpec(
    val startLabel: String,
    val startUsage: Int,
    val startMod: Int,
    val currentLabel: String,
    val currentUsage: Int,
    val currentMod: Int
)

private fun keySpecForProfile(profile: String): PresentationKeySpec = when (profile) {
    "Google Slides" -> PresentationKeySpec(
        startLabel = "Ctrl+F5",
        startUsage = HidKeyCodes.KEY_F5,
        startMod = HidKeyCodes.MOD_LEFT_CTRL,
        currentLabel = "Ctrl+Shift+F5",
        currentUsage = HidKeyCodes.KEY_F5,
        currentMod = HidKeyCodes.MOD_LEFT_CTRL or HidKeyCodes.MOD_LEFT_SHIFT
    )
    "Keynote" -> PresentationKeySpec(
        startLabel = "Alt+Win+P",
        startUsage = HidKeyCodes.KEY_P,
        startMod = HidKeyCodes.MOD_LEFT_ALT or HidKeyCodes.MOD_LEFT_GUI,
        currentLabel = "F5",
        currentUsage = HidKeyCodes.KEY_F5,
        currentMod = 0
    )
    "Prezi" -> PresentationKeySpec(
        startLabel = "Space",
        startUsage = HidKeyCodes.KEY_SPACE,
        startMod = 0,
        currentLabel = "F5",
        currentUsage = HidKeyCodes.KEY_F5,
        currentMod = 0
    )
    else -> PresentationKeySpec(
        startLabel = "F5",
        startUsage = HidKeyCodes.KEY_F5,
        startMod = 0,
        currentLabel = "Shift+F5",
        currentUsage = HidKeyCodes.KEY_F5,
        currentMod = HidKeyCodes.MOD_LEFT_SHIFT
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun PresentationScreen(
    settings: AirMouseSettings,
    timerState: PresentationTimerState,
    onTapKey: (Int, Int) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onToggleLock: () -> Unit,
    onNotesChange: (String) -> Unit,
    onProfileChange: (String) -> Unit,
    onKeepAwakeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current

    DisposableEffect(context, settings.keepScreenAwakePresentation) {
        val window = context.findActivity()?.window
        if (settings.keepScreenAwakePresentation) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val mins = timerState.elapsedSeconds / 60
    val secs = timerState.elapsedSeconds % 60
    val targetTotalSec = settings.presentationMinutes * 60
    val diffSec = timerState.elapsedSeconds - targetTotalSec
    val timerText = String.format(Locale.US, "%02d:%02d", mins, secs)
    val comparisonText = if (diffSec <= 0) {
        val rem = -diffSec
        String.format(Locale.US, "%02d:%02d left vs %d:00 target", rem / 60, rem % 60, settings.presentationMinutes)
    } else {
        String.format(Locale.US, "+%02d:%02d over %d:00 target", diffSec / 60, diffSec % 60, settings.presentationMinutes)
    }

    val locked = timerState.lockedAgainstAccidentalTouch
    val profileKeys = remember(settings.presentationProfile) {
        keySpecForProfile(settings.presentationProfile)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Centered tabular timer card
            item {
                ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = timerText,
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (timerState.isRunning) "Presenting · $comparisonText" else comparisonText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ConsoleButton(
                                label = if (timerState.isRunning) "Pause" else "Start",
                                icon = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                primary = !timerState.isRunning,
                                onClick = onToggleTimer
                            )
                            ConsoleButton(
                                label = "Reset",
                                icon = Icons.Rounded.Refresh,
                                onClick = onResetTimer
                            )
                        }
                    }
                }
            }

            // Large side-by-side Previous / Next pads
            item {
                val padHeight = if (isWide) 156.dp else 140.dp
                val prevButton: @Composable (Modifier) -> Unit = { m ->
                    Surface(
                        modifier = m
                            .height(padHeight)
                            .alpha(if (locked) 0.5f else 1f)
                            .testTag("present_prev_button")
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = !locked) {
                                onTapKey(HidKeyCodes.KEY_LEFT_ARROW, 0)
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = ext.card,
                        border = BorderStroke(1.dp, ext.borderStrong)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("Previous", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Keycap("Left")
                        }
                    }
                }
                val nextButton: @Composable (Modifier) -> Unit = { m ->
                    Surface(
                        modifier = m
                            .height(padHeight)
                            .alpha(if (locked) 0.5f else 1f)
                            .testTag("present_next_button")
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = !locked) {
                                onTapKey(HidKeyCodes.KEY_RIGHT_ARROW, 0)
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Next",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Keycap("Right")
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (locked) {
                        Text(
                            text = "Slide controls locked against accidental touch",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (settings.leftHandedMode) {
                            nextButton(Modifier.weight(1.15f))
                            prevButton(Modifier.weight(1f))
                        } else {
                            prevButton(Modifier.weight(1f))
                            nextButton(Modifier.weight(1.15f))
                        }
                    }
                }
            }

            // Profile-aware quick controls row
            item {
                ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Quick controls (${settings.presentationProfile})",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SlideActionTile("Start", profileKeys.startLabel, Icons.Rounded.PlayArrow, !locked, Modifier.weight(1f)) {
                            onTapKey(profileKeys.startUsage, profileKeys.startMod)
                        }
                        SlideActionTile("Black", "B", Icons.Rounded.VisibilityOff, !locked, Modifier.weight(1f)) {
                            onTapKey(HidKeyCodes.KEY_B, 0)
                        }
                        SlideActionTile("Exit", "Esc", Icons.Rounded.Close, !locked, Modifier.weight(1f)) {
                            onTapKey(HidKeyCodes.KEY_ESC, 0)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SlideActionTile("Current", profileKeys.currentLabel, null, !locked, Modifier.weight(1.3f)) {
                            onTapKey(profileKeys.currentUsage, profileKeys.currentMod)
                        }
                        SlideActionTile("White", "W", null, !locked, Modifier.weight(0.9f)) {
                            onTapKey(HidKeyCodes.KEY_W, 0)
                        }
                        SlideActionTile("First", "Home", null, !locked, Modifier.weight(0.9f)) {
                            onTapKey(HidKeyCodes.KEY_HOME, 0)
                        }
                        SlideActionTile("Last", "End", null, !locked, Modifier.weight(0.9f)) {
                            onTapKey(HidKeyCodes.KEY_END, 0)
                        }
                    }
                }
            }

            // Profile selector & safety controls
            item {
                ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PRESENTATION_PROFILES) { profile ->
                            val selected = settings.presentationProfile == profile
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onProfileChange(profile) },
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
                                        text = profile,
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
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Lock slide buttons", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(checked = locked, onCheckedChange = { onToggleLock() })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Keep screen awake", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = settings.keepScreenAwakePresentation,
                            onCheckedChange = onKeepAwakeChange
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = timerState.notes,
                        onValueChange = onNotesChange,
                        placeholder = { Text("Presenter notes") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SlideActionTile(
    label: String,
    keyCombo: String,
    icon: ImageVector?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = LocalExtendedColors.current
    Surface(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = ext.surfaceRecessed,
        border = BorderStroke(1.dp, ext.border)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            KeycapSequence(combo = keyCombo)
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun TvRemoteScreen(
    onTapKey: (Int) -> Unit,
    onSendConsumer: (Int) -> Unit,
    onSendText: (String) -> Unit,
    onOpenTrackpad: () -> Unit,
    onOpenAirMouse: () -> Unit,
    onOpenTvApps: () -> Unit = {},
    onOpenCast: () -> Unit = {},
    onOpenMirroring: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    var searchQuery by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Circular Concentric D-Pad with symmetric 56dp touch targets
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ConsoleButton(
                            label = "Power",
                            icon = Icons.Rounded.PowerSettingsNew,
                            onClick = { onSendConsumer(HidKeyCodes.CONSUMER_POWER) }
                        )
                        ConsoleButton(
                            label = "Source",
                            icon = Icons.Rounded.Input,
                            onClick = { onSendConsumer(HidKeyCodes.CONSUMER_MENU) }
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Surface(
                        modifier = Modifier.size(224.dp),
                        shape = CircleShape,
                        color = ext.surfaceRecessed,
                        border = BorderStroke(1.dp, ext.borderStrong)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // Up
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 8.dp)
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .clickable { onTapKey(HidKeyCodes.KEY_UP_ARROW) },
                                shape = CircleShape,
                                color = ext.card,
                                border = BorderStroke(1.dp, ext.border)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Up", modifier = Modifier.size(28.dp))
                                }
                            }
                            // Down
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 8.dp)
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .clickable { onTapKey(HidKeyCodes.KEY_DOWN_ARROW) },
                                shape = CircleShape,
                                color = ext.card,
                                border = BorderStroke(1.dp, ext.border)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Down", modifier = Modifier.size(28.dp))
                                }
                            }
                            // Left
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 8.dp)
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .clickable { onTapKey(HidKeyCodes.KEY_LEFT_ARROW) },
                                shape = CircleShape,
                                color = ext.card,
                                border = BorderStroke(1.dp, ext.border)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Left", modifier = Modifier.size(28.dp))
                                }
                            }
                            // Right
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 8.dp)
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .clickable { onTapKey(HidKeyCodes.KEY_RIGHT_ARROW) },
                                shape = CircleShape,
                                color = ext.card,
                                border = BorderStroke(1.dp, ext.border)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Right", modifier = Modifier.size(28.dp))
                                }
                            }
                            // Central OK button
                            Surface(
                                modifier = Modifier
                                    .size(88.dp)
                                    .align(Alignment.Center)
                                    .testTag("tv_ok_button")
                                    .clip(CircleShape)
                                    .clickable { onTapKey(HidKeyCodes.KEY_ENTER) },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "OK",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Rewind / Play-Pause / Fast-Forward row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConsoleButton(
                            label = "Rew",
                            icon = Icons.Rounded.FastRewind,
                            onClick = { onSendConsumer(HidKeyCodes.CONSUMER_REWIND) },
                            modifier = Modifier.weight(1f),
                            height = 56.dp
                        )
                        ConsoleButton(
                            label = "Play",
                            icon = Icons.Rounded.PlayArrow,
                            primary = true,
                            onClick = { onSendConsumer(HidKeyCodes.CONSUMER_PLAY_PAUSE) },
                            modifier = Modifier.weight(1.2f),
                            height = 56.dp
                        )
                        ConsoleButton(
                            label = "Fwd",
                            icon = Icons.Rounded.FastForward,
                            onClick = { onSendConsumer(HidKeyCodes.CONSUMER_FAST_FORWARD) },
                            modifier = Modifier.weight(1f),
                            height = 56.dp
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Unified Volume Bar
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ext.surfaceRecessed,
                        border = BorderStroke(1.dp, ext.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ConsoleButton(
                                label = "Vol -",
                                icon = Icons.Rounded.VolumeDown,
                                onClick = { onSendConsumer(HidKeyCodes.CONSUMER_VOLUME_DOWN) },
                                modifier = Modifier.weight(1f)
                            )
                            ConsoleButton(
                                label = "Mute",
                                icon = Icons.AutoMirrored.Rounded.VolumeMute,
                                onClick = { onSendConsumer(HidKeyCodes.CONSUMER_MUTE) },
                                modifier = Modifier.weight(0.9f)
                            )
                            ConsoleButton(
                                label = "Vol +",
                                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                onClick = { onSendConsumer(HidKeyCodes.CONSUMER_VOLUME_UP) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Bottom Home / Menu / Back row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConsoleButton(
                            label = "Home",
                            icon = Icons.Rounded.Home,
                            onClick = { onSendConsumer(HidKeyCodes.CONSUMER_HOME) },
                            modifier = Modifier.weight(1f)
                        )
                        ConsoleButton(
                            label = "Menu",
                            icon = Icons.Rounded.Menu,
                            onClick = { onSendConsumer(HidKeyCodes.CONSUMER_MENU) },
                            modifier = Modifier.weight(1f)
                        )
                        ConsoleButton(
                            label = "Back",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            onClick = { onSendConsumer(HidKeyCodes.CONSUMER_BACK) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Channel / Track controls + TV Search text input
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Prev",
                        icon = Icons.Rounded.SkipPrevious,
                        onClick = { onSendConsumer(HidKeyCodes.CONSUMER_PREV_TRACK) },
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = "Ch -",
                        onClick = { onSendConsumer(HidKeyCodes.CONSUMER_CHANNEL_DOWN) },
                        modifier = Modifier.weight(0.85f)
                    )
                    ConsoleButton(
                        label = "Ch +",
                        onClick = { onSendConsumer(HidKeyCodes.CONSUMER_CHANNEL_UP) },
                        modifier = Modifier.weight(0.85f)
                    )
                    ConsoleButton(
                        label = "Next",
                        icon = Icons.Rounded.SkipNext,
                        onClick = { onSendConsumer(HidKeyCodes.CONSUMER_NEXT_TRACK) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Exit",
                        icon = Icons.Rounded.Close,
                        onClick = { onTapKey(HidKeyCodes.KEY_ESC) },
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = "Apps",
                        icon = Icons.Rounded.Apps,
                        onClick = onOpenTvApps,
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = "Cast",
                        icon = Icons.Rounded.Cast,
                        onClick = onOpenCast,
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = "Mirror",
                        icon = Icons.Rounded.ScreenShare,
                        onClick = onOpenMirroring,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("TV search input", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Type search") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Send to TV",
                        icon = Icons.AutoMirrored.Rounded.Send,
                        primary = true,
                        onClick = {
                            onSendText(searchQuery)
                            if (searchQuery.isNotBlank()) searchQuery = ""
                        },
                        modifier = Modifier.weight(1.2f)
                    )
                    ConsoleButton(
                        label = "Touchpad",
                        onClick = onOpenTrackpad,
                        modifier = Modifier.weight(1f)
                    )
                    ConsoleButton(
                        label = "Air",
                        onClick = onOpenAirMouse,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Uses standard Bluetooth HID navigation and consumer usages. Vendor-specific IR commands depend on TV firmware.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
