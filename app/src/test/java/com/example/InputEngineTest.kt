package com.example

import com.example.core.ConnectionStatus
import com.example.core.HidKeyCodes
import com.example.core.InputEngine
import com.example.core.InputTransport
import com.example.data.local.TransportKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeTransport : InputTransport {
    override val kind: TransportKind = TransportKind.BLUETOOTH_HID
    override var isConnected: Boolean = true

    val mouseReports = mutableListOf<IntArray>()
    val keyboardReports = mutableListOf<Pair<Int, List<Int>>>()
    val consumerReports = mutableListOf<Int>()
    var disconnected = false

    override fun sendMouseReport(
        buttonsMask: Int,
        dx: Int,
        dy: Int,
        wheelV: Int,
        wheelH: Int
    ): Boolean {
        mouseReports.add(intArrayOf(buttonsMask, dx, dy, wheelV, wheelH))
        return true
    }

    override fun sendKeyboardReport(modifierMask: Int, pressedKeys: List<Int>): Boolean {
        keyboardReports.add(modifierMask to pressedKeys)
        return true
    }

    override fun sendConsumerReport(usageId: Int): Boolean {
        consumerReports.add(usageId)
        return true
    }

    override fun sendUnicodeText(text: String): Boolean = false

    override fun disconnect() {
        disconnected = true
        isConnected = false
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class InputEngineTest {

    @Test
    fun highVolumeMouseMovementAndEmergencyRelease() = runTest {
        val engine = InputEngine(backgroundScope)
        val transport = FakeTransport()
        engine.attachTransport(
            transport,
            ConnectionStatus.Connected(
                hostName = "Test-PC",
                address = "00:11:22:33:44:55",
                transport = TransportKind.BLUETOOTH_HID,
                supportsUnicodeText = false,
                supportsDesktopFeatures = false
            )
        )

        repeat(10_000) {
            engine.movePointer(2.5f, -1.5f, 1.0f, accelerationEnabled = false)
        }
        assertEquals(10_000, transport.mouseReports.size)

        // Hold modifier and key, then verify emergencyDisconnect releases all and disconnects
        engine.toggleModifier(HidKeyCodes.MOD_LEFT_CTRL)
        engine.pressKey(HidKeyCodes.KEY_C)
        engine.pressKey(HidKeyCodes.KEY_C) // duplicate ignored

        val nonZeroReports = transport.keyboardReports.filter { it.second.isNotEmpty() }
        assertEquals(1, nonZeroReports.size)

        engine.emergencyDisconnect()
        assertTrue(transport.disconnected)
        assertEquals(ConnectionStatus.Offline, engine.status.value)
        assertEquals(0, engine.activeModifiers.value)
        val lastKb = transport.keyboardReports.last()
        assertEquals(0, lastKb.first)
        assertTrue(lastKb.second.isEmpty())
    }

    @Test
    fun macroExecutionAndCancellation() = runTest {
        val engine = InputEngine(backgroundScope)
        val transport = FakeTransport()
        engine.attachTransport(
            transport,
            ConnectionStatus.Connected(
                hostName = "Test-PC",
                address = "192.168.1.42:8443",
                transport = TransportKind.WIFI_SECURE,
                supportsUnicodeText = true,
                supportsDesktopFeatures = true
            )
        )

        engine.runMacro(
            modifierMask = HidKeyCodes.MOD_LEFT_CTRL,
            keyUsages = listOf(HidKeyCodes.KEY_A, HidKeyCodes.KEY_C, HidKeyCodes.KEY_V),
            stepDelayMs = 50
        )
        runCurrent()
        assertTrue(engine.isMacroRunning.value)

        advanceTimeBy(40)
        engine.cancelMacro()
        runCurrent()
        assertFalse(engine.isMacroRunning.value)
        assertEquals(0, engine.activeModifiers.value)
    }

    @Test
    fun scrollSubPixelAccumulationAndAutoReleaseModifiers() = runTest {
        val engine = InputEngine(backgroundScope)
        val transport = FakeTransport()
        engine.attachTransport(
            transport,
            ConnectionStatus.Connected(
                hostName = "Test-PC",
                address = "00:11:22:33:44:55",
                transport = TransportKind.BLUETOOTH_HID,
                supportsUnicodeText = false,
                supportsDesktopFeatures = false
            )
        )

        // Small sub-threshold scroll events should accumulate cleanly until >= 1 tick
        repeat(6) {
            engine.scroll(0f, 4f, naturalScrolling = true, scrollSensitivity = 1.0f)
        }
        assertTrue(transport.mouseReports.any { it[3] > 0 })

        // Auto-release sticky modifier after key tap
        engine.toggleModifier(HidKeyCodes.MOD_LEFT_CTRL)
        assertEquals(HidKeyCodes.MOD_LEFT_CTRL, engine.activeModifiers.value)
        engine.tapKeyCombo(0, HidKeyCodes.KEY_C, autoReleaseStickyModifiers = true)
        advanceTimeBy(40)
        runCurrent()
        assertEquals(0, engine.activeModifiers.value)
    }
}
