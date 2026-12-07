package com.example

import com.airmouse.bluetooth.HidDescriptors
import com.airmouse.bluetooth.HidDeviceType
import com.example.bluetooth.HidReportDescriptor
import com.example.core.HidKeyCodes
import com.example.network.ProtocolAllowlist
import com.example.network.ProtocolCodec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProtocolAndHidTest {

    @Test
    fun hidDescriptorsBundleDefinesMouseKeyboardAndConsumerProfiles() {
        val bundle = HidDescriptors.createCompositeBundle()

        assertEquals(HidDeviceType.MOUSE, bundle.mouse.deviceType)
        assertEquals(HidDescriptors.REPORT_ID_MOUSE.toByte(), bundle.mouse.reportId)
        assertEquals(HidDescriptors.MOUSE_REPORT_BYTES, bundle.mouse.reportSizeBytes)

        assertEquals(HidDeviceType.KEYBOARD, bundle.keyboard.deviceType)
        assertEquals(HidDescriptors.REPORT_ID_KEYBOARD.toByte(), bundle.keyboard.reportId)
        assertEquals(HidDescriptors.KEYBOARD_REPORT_BYTES, bundle.keyboard.reportSizeBytes)

        assertEquals(HidDeviceType.CONSUMER_CONTROL, bundle.consumerControl.deviceType)
        assertEquals(HidDescriptors.REPORT_ID_CONSUMER.toByte(), bundle.consumerControl.reportId)
        assertEquals(HidDescriptors.CONSUMER_REPORT_BYTES, bundle.consumerControl.reportSizeBytes)

        val expectedLen = bundle.mouse.descriptorBytes.size +
            bundle.keyboard.descriptorBytes.size +
            bundle.consumerControl.descriptorBytes.size
        assertEquals(expectedLen, bundle.compositeDescriptor.size)
        assertEquals(bundle.mouse, bundle.descriptorFor(HidDeviceType.MOUSE))
        assertArrayEquals(bundle.compositeDescriptor, HidReportDescriptor.DESCRIPTOR)
        assertArrayEquals(
            bundle.compositeDescriptor,
            HidDescriptors.buildCompositeDescriptorBytes(
                bundle.mouse,
                bundle.keyboard,
                bundle.consumerControl
            )
        )
        val sdp = HidDescriptors.createSdpSettings()
        assertEquals("AirMouse", sdp.name)
        assertArrayEquals(bundle.compositeDescriptor, sdp.descriptors)

        assertEquals(5, HidDescriptors.emptyReportFor(HidDescriptors.REPORT_ID_MOUSE).size)
        assertEquals(8, HidDescriptors.emptyReportFor(HidDescriptors.REPORT_ID_KEYBOARD).size)
        assertEquals(2, HidDescriptors.emptyReportFor(HidDescriptors.REPORT_ID_CONSUMER).size)
    }

    @Test
    fun hidReportsMatchStandardByteLayouts() {
        val mouse = HidDescriptors.buildMouseReport(
            buttonsMask = HidKeyCodes.MOUSE_LEFT or HidKeyCodes.MOUSE_RIGHT,
            dx = 12,
            dy = -10,
            wheelV = 1,
            wheelH = -1
        )
        assertArrayEquals(byteArrayOf(0x03, 12, (-10).toByte(), 1, (-1).toByte()), mouse)

        val kb = HidDescriptors.buildKeyboardReport(
            modifierMask = HidKeyCodes.MOD_LEFT_CTRL,
            pressedKeys = listOf(HidKeyCodes.KEY_C, HidKeyCodes.KEY_V)
        )
        assertEquals(8, kb.size)
        assertEquals(HidKeyCodes.MOD_LEFT_CTRL.toByte(), kb[0])
        assertEquals(0.toByte(), kb[1])
        assertEquals(HidKeyCodes.KEY_C.toByte(), kb[2])
        assertEquals(HidKeyCodes.KEY_V.toByte(), kb[3])

        val consumer = HidDescriptors.buildConsumerReport(HidKeyCodes.CONSUMER_PLAY_PAUSE)
        assertArrayEquals(byteArrayOf(0xCD.toByte(), 0x00), consumer)
    }

    @Test
    fun asciiMappingMapsShiftAndCharacters() {
        val lower = HidKeyCodes.mapAsciiChar('a')
        assertEquals(HidKeyCodes.KeyMapping(0, HidKeyCodes.KEY_A), lower)

        val upper = HidKeyCodes.mapAsciiChar('A')
        assertEquals(HidKeyCodes.KeyMapping(HidKeyCodes.MOD_LEFT_SHIFT, HidKeyCodes.KEY_A), upper)

        val nonAscii = HidKeyCodes.mapAsciiChar('ক')
        assertNull(nonAscii)
    }

    @Test
    fun protocolRejectsReplayOversizedAndDisallowedFrames() {
        val codec = ProtocolCodec()
        val validJson = """{"v":1,"type":"pong","seq":5,"payload":{}}""".toByteArray()
        val ok = codec.parseAndValidateIncoming(validJson, lastSeenSeq = 4L)
        assertTrue(ok.isSuccess)
        assertEquals(5L, ok.getOrThrow().first)

        // Replay attack (seq <= lastSeenSeq)
        val replay = codec.parseAndValidateIncoming(validJson, lastSeenSeq = 5L)
        assertTrue(replay.isFailure)

        // Disallowed command type (arbitrary shell attempt)
        val shellAttempt = """{"v":1,"type":"exec_shell","seq":6,"payload":{}}""".toByteArray()
        val disallowed = codec.parseAndValidateIncoming(shellAttempt, lastSeenSeq = 5L)
        assertTrue(disallowed.isFailure)

        // Oversized packet > MAX_FRAME_BYTES
        val huge = ByteArray(ProtocolAllowlist.MAX_FRAME_BYTES + 1)
        val oversized = codec.parseAndValidateIncoming(huge, lastSeenSeq = 5L)
        assertTrue(oversized.isFailure)
    }

    @Test
    fun pairingUriParsesValidLinkAndRejectsMalformed() {
        val parsed = ProtocolCodec.parsePairingUri(
            "airmouse://pair?host=192.168.1.42&port=8443&fp=abcdef1234&pin=4921&name=WorkPC"
        )
        assertNotNull(parsed)
        assertEquals("192.168.1.42", parsed?.host)
        assertEquals(8443, parsed?.port)
        assertEquals("abcdef1234", parsed?.fingerprintSha256)
        assertEquals("4921", parsed?.pinCode)
        assertEquals("WorkPC", parsed?.hostName)

        assertNull(ProtocolCodec.parsePairingUri("https://example.com"))
    }

    @Test
    fun protocolAllowsTvAppsListAndTvConsumerUsagesExist() {
        val codec = ProtocolCodec()
        val tvAppsFrame = """{"v":1,"type":"tv_apps_list","seq":1,"payload":{"apps":[{"id":"yt","title":"YouTube"}]}}""".toByteArray()
        val parsed = codec.parseAndValidateIncoming(tvAppsFrame, lastSeenSeq = 0L)
        assertTrue(parsed.isSuccess)
        assertEquals(0x0030, HidKeyCodes.CONSUMER_POWER)
        assertEquals(0x009C, HidKeyCodes.CONSUMER_CHANNEL_UP)
        assertEquals(0x009D, HidKeyCodes.CONSUMER_CHANNEL_DOWN)
    }
}
