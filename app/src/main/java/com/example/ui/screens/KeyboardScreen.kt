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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ConnectionStatus
import com.example.core.HidKeyCodes
import com.example.ui.components.ConsoleButton
import com.example.ui.components.ConsoleCard
import com.example.ui.components.Keycap
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.MonoFontFamily

private enum class KeyboardPanel(val label: String) {
    QWERTY("QWERTY & Numpad"),
    NAV_FN("F1–F12 & Nav"),
    MEDIA("Media")
}

private data class KeySpec(
    val label: String,
    val usageId: Int,
    val weight: Float = 1f,
    val accent: Boolean = false
)

@Composable
fun KeyboardScreen(
    connectionStatus: ConnectionStatus,
    activeModifiers: Int,
    autoReleaseModifiers: Boolean,
    onAutoReleaseChange: (Boolean) -> Unit,
    onToggleModifier: (Int) -> Unit,
    onTapKey: (Int) -> Unit,
    onSendConsumer: (Int) -> Unit,
    onSendText: (String) -> Unit,
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val clipboard = LocalClipboardManager.current
    var textBuffer by remember { mutableStateOf("") }
    var activePanel by remember { mutableStateOf(KeyboardPanel.QWERTY) }
    var numLockActive by remember { mutableStateOf(true) }

    val transportNote = when (connectionStatus) {
        is ConnectionStatus.Connected -> {
            if (connectionStatus.supportsUnicodeText) {
                "Wi-Fi receiver active: supports English, বাংলা, and Unicode text"
            } else {
                "Bluetooth HID active: sends standard ASCII scancodes"
            }
        }
        else -> "Connect a host to send keys and text"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Text & Clipboard input card
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = transportNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = textBuffer,
                    onValueChange = { textBuffer = it },
                    placeholder = { Text("Type text") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("keyboard_text_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConsoleButton(
                        label = "Send text",
                        icon = Icons.AutoMirrored.Rounded.Send,
                        primary = true,
                        onClick = {
                            onSendText(textBuffer)
                            if (textBuffer.isNotBlank()) textBuffer = ""
                        },
                        modifier = Modifier.weight(1.2f),
                        testTag = "keyboard_send_button"
                    )
                    ConsoleButton(
                        label = "Paste & send",
                        icon = Icons.Rounded.ContentPaste,
                        onClick = {
                            val clip = clipboard.getText()?.text.orEmpty()
                            if (clip.isNotEmpty()) {
                                onSendText(clip)
                            } else {
                                onShowFeedback("Clipboard is empty")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Mode switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KeyboardPanel.entries.forEach { panel ->
                    val selected = activePanel == panel
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { activePanel = panel },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) ext.accentSoft else ext.card,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else ext.border
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = panel.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Sticky modifier keycaps row + Auto-release switch
        item {
            ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Keycap(
                        label = "Ctrl",
                        active = (activeModifiers and HidKeyCodes.MOD_LEFT_CTRL) != 0,
                        onClick = { onToggleModifier(HidKeyCodes.MOD_LEFT_CTRL) },
                        modifier = Modifier.weight(1f)
                    )
                    Keycap(
                        label = "Shift",
                        active = (activeModifiers and HidKeyCodes.MOD_LEFT_SHIFT) != 0,
                        onClick = { onToggleModifier(HidKeyCodes.MOD_LEFT_SHIFT) },
                        modifier = Modifier.weight(1f)
                    )
                    Keycap(
                        label = "Alt",
                        active = (activeModifiers and HidKeyCodes.MOD_LEFT_ALT) != 0,
                        onClick = { onToggleModifier(HidKeyCodes.MOD_LEFT_ALT) },
                        modifier = Modifier.weight(1f)
                    )
                    Keycap(
                        label = "Win",
                        active = (activeModifiers and HidKeyCodes.MOD_LEFT_GUI) != 0,
                        onClick = { onToggleModifier(HidKeyCodes.MOD_LEFT_GUI) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Auto-release modifiers after key tap",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(
                        checked = autoReleaseModifiers,
                        onCheckedChange = onAutoReleaseChange
                    )
                }
            }
        }

        when (activePanel) {
            KeyboardPanel.QWERTY -> {
                item {
                    ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                        QwertyMatrix(onTapKey, onSendText)
                    }
                }
                item {
                    ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Numeric keypad",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Num Lock",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Switch(
                                    checked = numLockActive,
                                    onCheckedChange = {
                                        numLockActive = it
                                        onTapKey(HidKeyCodes.KEY_NUM_LOCK)
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        NumpadMatrix(onTapKey)
                    }
                }
            }
            KeyboardPanel.NAV_FN -> {
                item {
                    ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                        NavAndFunctionMatrix(onTapKey)
                    }
                }
            }
            KeyboardPanel.MEDIA -> {
                item {
                    ConsoleCard(modifier = Modifier.fillMaxWidth()) {
                        MediaMatrix(onSendConsumer)
                    }
                }
            }
        }
    }
}

@Composable
private fun QwertyMatrix(onTapKey: (Int) -> Unit, onSendText: (String) -> Unit) {
    val ext = LocalExtendedColors.current
    val quickSymbols = listOf(".", ",", "-", "_", "/", "@", ":")

    val rows = listOf(
        listOf(
            KeySpec("Q", HidKeyCodes.KEY_Q), KeySpec("W", HidKeyCodes.KEY_W),
            KeySpec("E", HidKeyCodes.KEY_E), KeySpec("R", HidKeyCodes.KEY_R),
            KeySpec("T", HidKeyCodes.KEY_T), KeySpec("Y", HidKeyCodes.KEY_Y),
            KeySpec("U", HidKeyCodes.KEY_U), KeySpec("I", HidKeyCodes.KEY_I),
            KeySpec("O", HidKeyCodes.KEY_O), KeySpec("P", HidKeyCodes.KEY_P)
        ),
        listOf(
            KeySpec("A", HidKeyCodes.KEY_A), KeySpec("S", HidKeyCodes.KEY_S),
            KeySpec("D", HidKeyCodes.KEY_D), KeySpec("F", HidKeyCodes.KEY_F),
            KeySpec("G", HidKeyCodes.KEY_G), KeySpec("H", HidKeyCodes.KEY_H),
            KeySpec("J", HidKeyCodes.KEY_J), KeySpec("K", HidKeyCodes.KEY_K),
            KeySpec("L", HidKeyCodes.KEY_L)
        ),
        listOf(
            KeySpec("Z", HidKeyCodes.KEY_Z), KeySpec("X", HidKeyCodes.KEY_X),
            KeySpec("C", HidKeyCodes.KEY_C), KeySpec("V", HidKeyCodes.KEY_V),
            KeySpec("B", HidKeyCodes.KEY_B), KeySpec("N", HidKeyCodes.KEY_N),
            KeySpec("M", HidKeyCodes.KEY_M), KeySpec("Del", HidKeyCodes.KEY_BACKSPACE, 1.5f)
        ),
        listOf(
            KeySpec("Esc", HidKeyCodes.KEY_ESC, 1f),
            KeySpec("Tab", HidKeyCodes.KEY_TAB, 1f),
            KeySpec("Space", HidKeyCodes.KEY_SPACE, 2.6f),
            KeySpec("Enter", HidKeyCodes.KEY_ENTER, 1.5f, accent = true)
        )
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        KeyMatrix(rows, onTapKey)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            quickSymbols.forEach { sym ->
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSendText(sym) },
                    shape = RoundedCornerShape(8.dp),
                    color = ext.surfaceRecessed,
                    border = BorderStroke(1.dp, ext.border)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = sym,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavAndFunctionMatrix(onTapKey: (Int) -> Unit) {
    val rows = listOf(
        listOf(
            KeySpec("F1", HidKeyCodes.KEY_F1), KeySpec("F2", HidKeyCodes.KEY_F2),
            KeySpec("F3", HidKeyCodes.KEY_F3), KeySpec("F4", HidKeyCodes.KEY_F4),
            KeySpec("F5", HidKeyCodes.KEY_F5), KeySpec("F6", HidKeyCodes.KEY_F6)
        ),
        listOf(
            KeySpec("F7", HidKeyCodes.KEY_F7), KeySpec("F8", HidKeyCodes.KEY_F8),
            KeySpec("F9", HidKeyCodes.KEY_F9), KeySpec("F10", HidKeyCodes.KEY_F10),
            KeySpec("F11", HidKeyCodes.KEY_F11), KeySpec("F12", HidKeyCodes.KEY_F12)
        ),
        listOf(
            KeySpec("Ins", HidKeyCodes.KEY_INSERT), KeySpec("Home", HidKeyCodes.KEY_HOME),
            KeySpec("PgUp", HidKeyCodes.KEY_PAGE_UP), KeySpec("PrtSc", HidKeyCodes.KEY_PRINT_SCREEN)
        ),
        listOf(
            KeySpec("Del", HidKeyCodes.KEY_DELETE), KeySpec("End", HidKeyCodes.KEY_END),
            KeySpec("PgDn", HidKeyCodes.KEY_PAGE_DOWN), KeySpec("Menu", HidKeyCodes.KEY_MENU)
        ),
        listOf(
            KeySpec("Left", HidKeyCodes.KEY_LEFT_ARROW),
            KeySpec("Up", HidKeyCodes.KEY_UP_ARROW),
            KeySpec("Down", HidKeyCodes.KEY_DOWN_ARROW),
            KeySpec("Right", HidKeyCodes.KEY_RIGHT_ARROW)
        )
    )
    KeyMatrix(rows, onTapKey)
}

@Composable
private fun NumpadMatrix(onTapKey: (Int) -> Unit) {
    val rows = listOf(
        listOf(
            KeySpec("7", HidKeyCodes.KEY_KP_7),
            KeySpec("8", HidKeyCodes.KEY_KP_8),
            KeySpec("9", HidKeyCodes.KEY_KP_9),
            KeySpec("/", HidKeyCodes.KEY_KP_DIVIDE)
        ),
        listOf(
            KeySpec("4", HidKeyCodes.KEY_KP_4),
            KeySpec("5", HidKeyCodes.KEY_KP_5),
            KeySpec("6", HidKeyCodes.KEY_KP_6),
            KeySpec("*", HidKeyCodes.KEY_KP_MULTIPLY)
        ),
        listOf(
            KeySpec("1", HidKeyCodes.KEY_KP_1),
            KeySpec("2", HidKeyCodes.KEY_KP_2),
            KeySpec("3", HidKeyCodes.KEY_KP_3),
            KeySpec("-", HidKeyCodes.KEY_KP_MINUS)
        ),
        listOf(
            KeySpec("0", HidKeyCodes.KEY_KP_0),
            KeySpec(".", HidKeyCodes.KEY_KP_DOT),
            KeySpec("+", HidKeyCodes.KEY_KP_PLUS),
            KeySpec("Enter", HidKeyCodes.KEY_KP_ENTER, accent = true)
        )
    )
    KeyMatrix(rows, onTapKey)
}

@Composable
private fun MediaMatrix(onSendConsumer: (Int) -> Unit) {
    val rows = listOf(
        listOf(
            KeySpec("Prev", HidKeyCodes.CONSUMER_PREV_TRACK),
            KeySpec("Play/Pause", HidKeyCodes.CONSUMER_PLAY_PAUSE, 1.5f, accent = true),
            KeySpec("Next", HidKeyCodes.CONSUMER_NEXT_TRACK)
        ),
        listOf(
            KeySpec("Rewind", HidKeyCodes.CONSUMER_REWIND),
            KeySpec("Stop", HidKeyCodes.CONSUMER_STOP),
            KeySpec("Forward", HidKeyCodes.CONSUMER_FAST_FORWARD)
        ),
        listOf(
            KeySpec("Vol -", HidKeyCodes.CONSUMER_VOLUME_DOWN),
            KeySpec("Mute", HidKeyCodes.CONSUMER_MUTE),
            KeySpec("Vol +", HidKeyCodes.CONSUMER_VOLUME_UP)
        )
    )
    KeyMatrix(rows, onSendConsumer)
}

@Composable
private fun KeyMatrix(
    rows: List<List<KeySpec>>,
    onPress: (Int) -> Unit
) {
    val ext = LocalExtendedColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                row.forEach { key ->
                    val bg = if (key.accent) MaterialTheme.colorScheme.primary else ext.surfaceRecessed
                    val fg = if (key.accent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    val border = if (key.accent) MaterialTheme.colorScheme.primary else ext.borderStrong

                    Surface(
                        modifier = Modifier
                            .weight(key.weight)
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onPress(key.usageId) },
                        shape = RoundedCornerShape(8.dp),
                        color = bg,
                        border = BorderStroke(1.dp, border)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key.label,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
