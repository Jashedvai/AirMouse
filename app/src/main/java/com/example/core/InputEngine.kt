package com.example.core

import com.example.data.local.TransportKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.hypot

sealed class ConnectionStatus {
    data object Offline : ConnectionStatus()
    data class Connecting(val hostName: String, val transport: TransportKind) : ConnectionStatus()
    data class Connected(
        val hostName: String,
        val address: String,
        val transport: TransportKind,
        val supportsUnicodeText: Boolean,
        val supportsDesktopFeatures: Boolean
    ) : ConnectionStatus()

    data class Error(val message: String, val transport: TransportKind) : ConnectionStatus()
}

data class TransportDiagnostics(
    val packetRateHistory: List<Int> = List(16) { 0 },
    val currentRatePerSec: Int = 0,
    val lastLatencyMs: Int? = null,
    val previousLatencyMs: Int? = null,
    val totalEventsSent: Long = 0L,
    val droppedEvents: Long = 0L
)

interface InputTransport {
    val kind: TransportKind
    val isConnected: Boolean
    fun sendMouseReport(buttonsMask: Int, dx: Int, dy: Int, wheelV: Int, wheelH: Int): Boolean
    fun sendKeyboardReport(modifierMask: Int, pressedKeys: List<Int>): Boolean
    fun sendConsumerReport(usageId: Int): Boolean
    fun sendUnicodeText(text: String): Boolean
    fun disconnect()
}

/**
 * Shared transport-independent input engine.
 * Thread-safe key/button tracking, residual accumulation for smooth pointer & scroll motion,
 * macro safety limits, idle telemetry skipping, and clean release on disconnect.
 */
class InputEngine(
    private val scope: CoroutineScope
) {
    private val stateLock = Any()

    @Volatile
    private var activeTransport: InputTransport? = null

    private val _status = MutableStateFlow<ConnectionStatus>(ConnectionStatus.Offline)
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    private val _diagnostics = MutableStateFlow(TransportDiagnostics())
    val diagnostics: StateFlow<TransportDiagnostics> = _diagnostics.asStateFlow()

    private val _activeModifiers = MutableStateFlow(0)
    val activeModifiers: StateFlow<Int> = _activeModifiers.asStateFlow()

    private val _isMacroRunning = MutableStateFlow(false)
    val isMacroRunning: StateFlow<Boolean> = _isMacroRunning.asStateFlow()

    private val pressedKeys = LinkedHashSet<Int>()
    private var pressedMouseButtons = 0
    private var macroJob: Job? = null

    // Sub-pixel residual accumulation for smooth low-speed movement and scrolling
    private var remainderX = 0f
    private var remainderY = 0f
    private var scrollRemainderX = 0f
    private var scrollRemainderY = 0f

    // Telemetry bucket counters
    @Volatile
    private var eventsInCurrentBucket = 0

    init {
        scope.launch {
            while (isActive) {
                delay(1000L)
                val rate = synchronized(stateLock) {
                    val current = eventsInCurrentBucket
                    eventsInCurrentBucket = 0
                    current
                }
                val snap = _diagnostics.value
                // Skip emitting identical zero updates when completely idle to save CPU/battery
                if (rate == 0 && snap.currentRatePerSec == 0 && snap.packetRateHistory.all { it == 0 }) {
                    continue
                }
                _diagnostics.update { current ->
                    current.copy(
                        packetRateHistory = current.packetRateHistory.drop(1) + rate,
                        currentRatePerSec = rate
                    )
                }
            }
        }
    }

    fun attachTransport(transport: InputTransport, newStatus: ConnectionStatus) {
        val previous = synchronized(stateLock) {
            val prev = activeTransport
            activeTransport = transport
            prev
        }
        if (previous != null && previous !== transport) {
            releaseAllInputs()
        }
        _status.value = newStatus
    }

    fun updateConnectionStatus(newStatus: ConnectionStatus) {
        if (newStatus is ConnectionStatus.Offline || newStatus is ConnectionStatus.Error) {
            clearLocalInputState()
        }
        _status.value = newStatus
    }

    fun updateLatency(newLatencyMs: Int) {
        _diagnostics.update { current ->
            current.copy(
                previousLatencyMs = current.lastLatencyMs,
                lastLatencyMs = newLatencyMs
            )
        }
    }

    fun movePointer(
        rawDx: Float,
        rawDy: Float,
        speedMultiplier: Float,
        accelerationEnabled: Boolean
    ) {
        val transport = activeTransport ?: return
        if (!transport.isConnected) return

        val magnitude = hypot(rawDx.toDouble(), rawDy.toDouble()).toFloat()
        val accelGain = if (accelerationEnabled && magnitude > 6f) {
            (1f + ((magnitude - 6f) / 28f)).coerceIn(1f, 2.2f)
        } else {
            1f
        }

        val (buttons, intX, intY) = synchronized(stateLock) {
            val scaledX = rawDx * speedMultiplier * accelGain + remainderX
            val scaledY = rawDy * speedMultiplier * accelGain + remainderY
            val x = scaledX.toInt().coerceIn(-127, 127)
            val y = scaledY.toInt().coerceIn(-127, 127)
            remainderX = scaledX - x
            remainderY = scaledY - y
            Triple(pressedMouseButtons, x, y)
        }

        if (intX == 0 && intY == 0) return
        val ok = transport.sendMouseReport(buttons, intX, intY, 0, 0)
        recordSend(ok)
    }

    fun setMouseButton(buttonMask: Int, pressed: Boolean) {
        val buttons = synchronized(stateLock) {
            val next = if (pressed) {
                pressedMouseButtons or buttonMask
            } else {
                pressedMouseButtons and buttonMask.inv()
            }
            if (next == pressedMouseButtons) return
            pressedMouseButtons = next
            next
        }
        val transport = activeTransport
        if (transport != null && transport.isConnected) {
            val ok = transport.sendMouseReport(buttons, 0, 0, 0, 0)
            recordSend(ok)
        }
    }

    fun clickMouseButton(buttonMask: Int) {
        scope.launch {
            setMouseButton(buttonMask, true)
            delay(28L)
            setMouseButton(buttonMask, false)
        }
    }

    fun doubleClickLeft() {
        scope.launch {
            clickMouseButton(HidKeyCodes.MOUSE_LEFT)
            delay(75L)
            clickMouseButton(HidKeyCodes.MOUSE_LEFT)
        }
    }

    fun scroll(
        deltaX: Float,
        deltaY: Float,
        naturalScrolling: Boolean,
        scrollSensitivity: Float = 1.0f
    ) {
        val transport = activeTransport ?: return
        if (!transport.isConnected) return

        val sign = if (naturalScrolling) 1f else -1f
        val (buttons, v, h) = synchronized(stateLock) {
            val scaledV = (deltaY / 18f) * scrollSensitivity * sign + scrollRemainderY
            val scaledH = (deltaX / 18f) * scrollSensitivity * sign + scrollRemainderX
            val intV = scaledV.toInt().coerceIn(-12, 12)
            val intH = scaledH.toInt().coerceIn(-12, 12)
            scrollRemainderY = scaledV - intV
            scrollRemainderX = scaledH - intH
            Triple(pressedMouseButtons, intV, intH)
        }
        if (v == 0 && h == 0) return
        val ok = transport.sendMouseReport(buttons, 0, 0, v, h)
        recordSend(ok)
    }

    fun toggleModifier(modifierMask: Int) {
        synchronized(stateLock) {
            _activeModifiers.value = _activeModifiers.value xor modifierMask
        }
        flushKeyboardReport()
    }

    fun setModifier(modifierMask: Int, pressed: Boolean) {
        val changed = synchronized(stateLock) {
            val next = if (pressed) {
                _activeModifiers.value or modifierMask
            } else {
                _activeModifiers.value and modifierMask.inv()
            }
            if (next == _activeModifiers.value) {
                false
            } else {
                _activeModifiers.value = next
                true
            }
        }
        if (changed) flushKeyboardReport()
    }

    fun pressKey(usageId: Int) {
        val changed = synchronized(stateLock) {
            if (pressedKeys.contains(usageId) || pressedKeys.size >= 6) {
                false
            } else {
                pressedKeys.add(usageId)
            }
        }
        if (changed) flushKeyboardReport()
    }

    fun releaseKey(usageId: Int) {
        val changed = synchronized(stateLock) {
            pressedKeys.remove(usageId)
        }
        if (changed) flushKeyboardReport()
    }

    fun tapKeyCombo(
        modifierMask: Int,
        usageId: Int,
        holdMs: Long = 28L,
        autoReleaseStickyModifiers: Boolean = false
    ) {
        scope.launch {
            val transport = activeTransport ?: return@launch
            if (!transport.isConnected) return@launch
            val combinedMod = synchronized(stateLock) {
                _activeModifiers.value or modifierMask
            }
            val okDown = transport.sendKeyboardReport(combinedMod, listOf(usageId))
            recordSend(okDown)
            delay(holdMs)
            val (nextMod, keysSnapshot) = synchronized(stateLock) {
                if (autoReleaseStickyModifiers && _activeModifiers.value != 0) {
                    _activeModifiers.value = 0
                }
                _activeModifiers.value to pressedKeys.toList()
            }
            val okUp = transport.sendKeyboardReport(nextMod, keysSnapshot)
            recordSend(okUp)
        }
    }

    fun sendConsumerAction(usageId: Int) {
        val transport = activeTransport ?: return
        if (!transport.isConnected) return
        scope.launch {
            val okDown = transport.sendConsumerReport(usageId)
            recordSend(okDown)
            delay(35L)
            val okUp = transport.sendConsumerReport(0)
            recordSend(okUp)
        }
    }

    /**
     * Sends text using Unicode protocol over Wi-Fi when supported, or maps ASCII
     * characters cleanly to HID key reports over Bluetooth HID.
     */
    fun sendText(text: String, onComplete: (Int, Int) -> Unit = { _, _ -> }) {
        val transport = activeTransport
        if (transport == null || !transport.isConnected || text.isEmpty()) {
            onComplete(0, text.length)
            return
        }
        val statusSnapshot = _status.value
        if (statusSnapshot is ConnectionStatus.Connected && statusSnapshot.supportsUnicodeText) {
            val ok = transport.sendUnicodeText(text)
            recordSend(ok)
            onComplete(if (ok) text.length else 0, if (ok) 0 else text.length)
            return
        }

        // Bluetooth HID ASCII scancode path
        scope.launch {
            var sent = 0
            var skipped = 0
            for (ch in text.take(512)) {
                if (!transport.isConnected) break
                val mapped = HidKeyCodes.mapAsciiChar(ch)
                if (mapped == null) {
                    skipped++
                    continue
                }
                val okDown = transport.sendKeyboardReport(mapped.modifier, listOf(mapped.usage))
                recordSend(okDown)
                delay(16L)
                val okUp = transport.sendKeyboardReport(0, emptyList())
                recordSend(okUp)
                delay(12L)
                if (okDown) sent++ else skipped++
            }
            onComplete(sent, skipped)
        }
    }

    fun runMacro(
        modifierMask: Int,
        keyUsages: List<Int>,
        stepDelayMs: Int,
        maxSteps: Int = 16
    ) {
        val transport = activeTransport ?: return
        if (!transport.isConnected) return
        macroJob?.cancel()
        macroJob = scope.launch {
            _isMacroRunning.value = true
            try {
                val safeSteps = keyUsages.take(maxSteps)
                val safeDelay = stepDelayMs.coerceIn(15, 1000).toLong()
                for (usage in safeSteps) {
                    if (!transport.isConnected) break
                    val okDown = transport.sendKeyboardReport(modifierMask, listOf(usage))
                    recordSend(okDown)
                    delay(28L)
                    val okUp = transport.sendKeyboardReport(0, emptyList())
                    recordSend(okUp)
                    delay(safeDelay)
                }
            } finally {
                _isMacroRunning.value = false
                releaseAllInputs()
            }
        }
    }

    fun cancelMacro() {
        macroJob?.cancel()
        macroJob = null
        _isMacroRunning.value = false
        releaseAllInputs()
    }

    fun releaseAllInputs() {
        clearLocalInputState()
        val transport = activeTransport ?: return
        if (transport.isConnected) {
            transport.sendMouseReport(0, 0, 0, 0, 0)
            transport.sendKeyboardReport(0, emptyList())
            transport.sendConsumerReport(0)
        }
    }

    fun emergencyDisconnect() {
        cancelMacro()
        releaseAllInputs()
        val previous = synchronized(stateLock) {
            val t = activeTransport
            activeTransport = null
            t
        }
        previous?.disconnect()
        _status.value = ConnectionStatus.Offline
    }

    private fun clearLocalInputState() {
        synchronized(stateLock) {
            pressedKeys.clear()
            pressedMouseButtons = 0
            _activeModifiers.value = 0
            remainderX = 0f
            remainderY = 0f
            scrollRemainderX = 0f
            scrollRemainderY = 0f
        }
    }

    private fun flushKeyboardReport() {
        val transport = activeTransport ?: return
        if (!transport.isConnected) return
        val (mod, keys) = synchronized(stateLock) {
            _activeModifiers.value to pressedKeys.take(6)
        }
        val ok = transport.sendKeyboardReport(mod, keys)
        recordSend(ok)
    }

    private fun recordSend(success: Boolean) {
        synchronized(stateLock) {
            eventsInCurrentBucket++
        }
        _diagnostics.update { d ->
            if (success) d.copy(totalEventsSent = d.totalEventsSent + 1L)
            else d.copy(droppedEvents = d.droppedEvents + 1L)
        }
    }
}
