package com.example.bluetooth

import com.airmouse.bluetooth.HidDescriptors

/**
 * Compatibility facade delegating to [com.airmouse.bluetooth.HidDescriptors].
 */
object HidReportDescriptor {
    const val REPORT_ID_MOUSE: Int = HidDescriptors.REPORT_ID_MOUSE
    const val REPORT_ID_KEYBOARD: Int = HidDescriptors.REPORT_ID_KEYBOARD
    const val REPORT_ID_CONSUMER: Int = HidDescriptors.REPORT_ID_CONSUMER

    private val bundle = HidDescriptors.createCompositeBundle()

    val DESCRIPTOR: ByteArray
        get() = bundle.compositeDescriptor

    fun buildMouseReport(
        buttonsMask: Int,
        dx: Int,
        dy: Int,
        wheelV: Int,
        wheelH: Int
    ): ByteArray = HidDescriptors.buildMouseReport(buttonsMask, dx, dy, wheelV, wheelH)

    fun buildKeyboardReport(modifierMask: Int, pressedKeys: List<Int>): ByteArray =
        HidDescriptors.buildKeyboardReport(modifierMask, pressedKeys)

    fun buildConsumerReport(usageId: Int): ByteArray =
        HidDescriptors.buildConsumerReport(usageId)
}
