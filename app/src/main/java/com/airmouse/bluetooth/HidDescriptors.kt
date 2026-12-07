package com.airmouse.bluetooth

/**
 * Defines a single Bluetooth HID report profile within a composite HID descriptor.
 */
data class HidDeviceDescriptor(
    val deviceType: HidDeviceType,
    val reportId: Byte,
    val reportSizeBytes: Int,
    val descriptorBytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HidDeviceDescriptor) return false
        return deviceType == other.deviceType &&
            reportId == other.reportId &&
            reportSizeBytes == other.reportSizeBytes &&
            descriptorBytes.contentEquals(other.descriptorBytes)
    }

    override fun hashCode(): Int {
        var result = deviceType.hashCode()
        result = 31 * result + reportId.hashCode()
        result = 31 * result + reportSizeBytes
        result = 31 * result + descriptorBytes.contentHashCode()
        return result
    }
}

enum class HidDeviceType {
    MOUSE,
    KEYBOARD,
    CONSUMER_CONTROL
}

/**
 * Bundled composite HID configuration containing individual device descriptors
 * and the combined SDP descriptor byte array registered with BluetoothHidDevice.
 */
data class HidDescriptorBundle(
    val mouse: HidDeviceDescriptor,
    val keyboard: HidDeviceDescriptor,
    val consumerControl: HidDeviceDescriptor,
    val compositeDescriptor: ByteArray
) {
    fun descriptorFor(type: HidDeviceType): HidDeviceDescriptor = when (type) {
        HidDeviceType.MOUSE -> mouse
        HidDeviceType.KEYBOARD -> keyboard
        HidDeviceType.CONSUMER_CONTROL -> consumerControl
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HidDescriptorBundle) return false
        return mouse == other.mouse &&
            keyboard == other.keyboard &&
            consumerControl == other.consumerControl &&
            compositeDescriptor.contentEquals(other.compositeDescriptor)
    }

    override fun hashCode(): Int {
        var result = mouse.hashCode()
        result = 31 * result + keyboard.hashCode()
        result = 31 * result + consumerControl.hashCode()
        result = 31 * result + compositeDescriptor.contentHashCode()
        return result
    }
}

/**
 * Helper for building standard USB/Bluetooth HID Report Descriptors and binary input reports
 * for mouse, keyboard, and consumer control (media/TV) devices.
 */
object HidDescriptors {
    const val REPORT_ID_MOUSE: Int = 1
    const val REPORT_ID_KEYBOARD: Int = 2
    const val REPORT_ID_CONSUMER: Int = 3

    const val MOUSE_REPORT_BYTES: Int = 5
    const val KEYBOARD_REPORT_BYTES: Int = 8
    const val CONSUMER_REPORT_BYTES: Int = 2

    fun createMouseDescriptor(reportId: Int = REPORT_ID_MOUSE): HidDeviceDescriptor {
        val bytes = byteArrayOf(
            0x05.toByte(), 0x01.toByte(), // Usage Page (Generic Desktop)
            0x09.toByte(), 0x02.toByte(), // Usage (Mouse)
            0xA1.toByte(), 0x01.toByte(), // Collection (Application)
            0x85.toByte(), reportId.toByte(), // Report ID
            0x09.toByte(), 0x01.toByte(), //   Usage (Pointer)
            0xA1.toByte(), 0x00.toByte(), //   Collection (Physical)
            0x05.toByte(), 0x09.toByte(), //     Usage Page (Button)
            0x19.toByte(), 0x01.toByte(), //     Usage Minimum (Button 1)
            0x29.toByte(), 0x05.toByte(), //     Usage Maximum (Button 5)
            0x15.toByte(), 0x00.toByte(), //     Logical Minimum (0)
            0x25.toByte(), 0x01.toByte(), //     Logical Maximum (1)
            0x95.toByte(), 0x05.toByte(), //     Report Count (5)
            0x75.toByte(), 0x01.toByte(), //     Report Size (1)
            0x81.toByte(), 0x02.toByte(), //     Input (Data, Variable, Absolute)
            0x95.toByte(), 0x01.toByte(), //     Report Count (1)
            0x75.toByte(), 0x03.toByte(), //     Report Size (3) padding
            0x81.toByte(), 0x01.toByte(), //     Input (Constant)
            0x05.toByte(), 0x01.toByte(), //     Usage Page (Generic Desktop)
            0x09.toByte(), 0x30.toByte(), //     Usage (X)
            0x09.toByte(), 0x31.toByte(), //     Usage (Y)
            0x09.toByte(), 0x38.toByte(), //     Usage (Wheel)
            0x15.toByte(), 0x81.toByte(), //     Logical Minimum (-127)
            0x25.toByte(), 0x7F.toByte(), //     Logical Maximum (127)
            0x75.toByte(), 0x08.toByte(), //     Report Size (8)
            0x95.toByte(), 0x03.toByte(), //     Report Count (3)
            0x81.toByte(), 0x06.toByte(), //     Input (Data, Variable, Relative)
            0x05.toByte(), 0x0C.toByte(), //     Usage Page (Consumer)
            0x0A.toByte(), 0x38.toByte(), 0x02.toByte(), // Usage (AC Pan)
            0x15.toByte(), 0x81.toByte(), //     Logical Minimum (-127)
            0x25.toByte(), 0x7F.toByte(), //     Logical Maximum (127)
            0x75.toByte(), 0x08.toByte(), //     Report Size (8)
            0x95.toByte(), 0x01.toByte(), //     Report Count (1)
            0x81.toByte(), 0x06.toByte(), //     Input (Data, Variable, Relative)
            0xC0.toByte(),                //   End Collection
            0xC0.toByte()                 // End Collection
        )
        return HidDeviceDescriptor(
            deviceType = HidDeviceType.MOUSE,
            reportId = reportId.toByte(),
            reportSizeBytes = MOUSE_REPORT_BYTES,
            descriptorBytes = bytes
        )
    }

    fun createKeyboardDescriptor(reportId: Int = REPORT_ID_KEYBOARD): HidDeviceDescriptor {
        val bytes = byteArrayOf(
            0x05.toByte(), 0x01.toByte(), // Usage Page (Generic Desktop)
            0x09.toByte(), 0x06.toByte(), // Usage (Keyboard)
            0xA1.toByte(), 0x01.toByte(), // Collection (Application)
            0x85.toByte(), reportId.toByte(), // Report ID
            0x05.toByte(), 0x07.toByte(), //   Usage Page (Keyboard/Keypad)
            0x19.toByte(), 0xE0.toByte(), //   Usage Minimum (Left Control)
            0x29.toByte(), 0xE7.toByte(), //   Usage Maximum (Right GUI)
            0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
            0x25.toByte(), 0x01.toByte(), //   Logical Maximum (1)
            0x75.toByte(), 0x01.toByte(), //   Report Size (1)
            0x95.toByte(), 0x08.toByte(), //   Report Count (8)
            0x81.toByte(), 0x02.toByte(), //   Input (Data, Variable, Absolute)
            0x95.toByte(), 0x01.toByte(), //   Report Count (1)
            0x75.toByte(), 0x08.toByte(), //   Report Size (8)
            0x81.toByte(), 0x01.toByte(), //   Input (Constant - Reserved)
            0x95.toByte(), 0x06.toByte(), //   Report Count (6)
            0x75.toByte(), 0x08.toByte(), //   Report Size (8)
            0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
            0x25.toByte(), 0x65.toByte(), //   Logical Maximum (101)
            0x05.toByte(), 0x07.toByte(), //   Usage Page (Keyboard/Keypad)
            0x19.toByte(), 0x00.toByte(), //   Usage Minimum (0)
            0x29.toByte(), 0x65.toByte(), //   Usage Maximum (101)
            0x81.toByte(), 0x00.toByte(), //   Input (Data, Array)
            0xC0.toByte()                 // End Collection
        )
        return HidDeviceDescriptor(
            deviceType = HidDeviceType.KEYBOARD,
            reportId = reportId.toByte(),
            reportSizeBytes = KEYBOARD_REPORT_BYTES,
            descriptorBytes = bytes
        )
    }

    fun createConsumerControlDescriptor(reportId: Int = REPORT_ID_CONSUMER): HidDeviceDescriptor {
        val bytes = byteArrayOf(
            0x05.toByte(), 0x0C.toByte(), // Usage Page (Consumer)
            0x09.toByte(), 0x01.toByte(), // Usage (Consumer Control)
            0xA1.toByte(), 0x01.toByte(), // Collection (Application)
            0x85.toByte(), reportId.toByte(), // Report ID
            0x19.toByte(), 0x00.toByte(), //   Usage Minimum (0)
            0x2A.toByte(), 0xFF.toByte(), 0x03.toByte(), // Usage Maximum (0x03FF)
            0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
            0x26.toByte(), 0xFF.toByte(), 0x03.toByte(), // Logical Maximum (0x03FF)
            0x75.toByte(), 0x10.toByte(), //   Report Size (16)
            0x95.toByte(), 0x01.toByte(), //   Report Count (1)
            0x81.toByte(), 0x00.toByte(), //   Input (Data, Array)
            0xC0.toByte()                 // End Collection
        )
        return HidDeviceDescriptor(
            deviceType = HidDeviceType.CONSUMER_CONTROL,
            reportId = reportId.toByte(),
            reportSizeBytes = CONSUMER_REPORT_BYTES,
            descriptorBytes = bytes
        )
    }

    fun buildCompositeDescriptorBytes(vararg descriptors: HidDeviceDescriptor): ByteArray {
        val totalSize = descriptors.sumOf { it.descriptorBytes.size }
        val result = ByteArray(totalSize)
        var offset = 0
        for (item in descriptors) {
            item.descriptorBytes.copyInto(result, destinationOffset = offset)
            offset += item.descriptorBytes.size
        }
        return result
    }

    fun createCompositeBundle(): HidDescriptorBundle {
        val mouse = createMouseDescriptor(REPORT_ID_MOUSE)
        val keyboard = createKeyboardDescriptor(REPORT_ID_KEYBOARD)
        val consumer = createConsumerControlDescriptor(REPORT_ID_CONSUMER)
        val composite = buildCompositeDescriptorBytes(mouse, keyboard, consumer)
        return HidDescriptorBundle(
            mouse = mouse,
            keyboard = keyboard,
            consumerControl = consumer,
            compositeDescriptor = composite
        )
    }

    @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.P)
    fun createSdpSettings(
        name: String = "AirMouse",
        description: String = "Wireless Mouse and Keyboard",
        provider: String = "Jashed",
        subclass: Byte = android.bluetooth.BluetoothHidDevice.SUBCLASS1_COMBO
    ): android.bluetooth.BluetoothHidDeviceAppSdpSettings {
        val bundle = createCompositeBundle()
        return android.bluetooth.BluetoothHidDeviceAppSdpSettings(
            name,
            description,
            provider,
            subclass,
            bundle.compositeDescriptor
        )
    }

    fun buildMouseReport(
        buttonsMask: Int,
        dx: Int,
        dy: Int,
        wheelV: Int,
        wheelH: Int
    ): ByteArray {
        return byteArrayOf(
            (buttonsMask and 0x1F).toByte(),
            dx.coerceIn(-127, 127).toByte(),
            dy.coerceIn(-127, 127).toByte(),
            wheelV.coerceIn(-127, 127).toByte(),
            wheelH.coerceIn(-127, 127).toByte()
        )
    }

    fun buildKeyboardReport(modifierMask: Int, pressedKeys: List<Int>): ByteArray {
        val report = ByteArray(KEYBOARD_REPORT_BYTES)
        report[0] = (modifierMask and 0xFF).toByte()
        report[1] = 0
        for (i in 0 until minOf(6, pressedKeys.size)) {
            report[2 + i] = (pressedKeys[i] and 0xFF).toByte()
        }
        return report
    }

    fun buildConsumerReport(usageId: Int): ByteArray {
        val clamped = usageId.coerceIn(0, 0x03FF)
        return byteArrayOf(
            (clamped and 0xFF).toByte(),
            ((clamped shr 8) and 0xFF).toByte()
        )
    }

    fun emptyReportFor(reportId: Int): ByteArray = when (reportId) {
        REPORT_ID_MOUSE -> ByteArray(MOUSE_REPORT_BYTES)
        REPORT_ID_KEYBOARD -> ByteArray(KEYBOARD_REPORT_BYTES)
        REPORT_ID_CONSUMER -> ByteArray(CONSUMER_REPORT_BYTES)
        else -> byteArrayOf(0)
    }
}
