package com.btscanner.app.bluetooth

/**
 * Verified 63-byte Standard USB HID 1.11 Boot Keyboard Report Descriptor.
 *
 * Input Report (8 bytes, REPORT_ID = 0):
 *   Byte 0: Modifier keys bitmap (bit 1 = 0x02 = Left Shift)
 *   Byte 1: Reserved (0x00)
 *   Byte 2..7: Up to 6 simultaneous USB HID Key Usage IDs (0x00..0x65)
 *
 * Note: Because no Report ID tag (0x85) is included, always pass reportId = 0
 * to BluetoothHidDevice.sendReport(device, REPORT_ID, data).
 */
object HidDescriptor {
    const val REPORT_ID: Int = 0
    const val REPORT_SIZE: Int = 8

    val KEYBOARD_REPORT_DESCRIPTOR: ByteArray = byteArrayOf(
        0x05.toByte(), 0x01.toByte(), // Usage Page (Generic Desktop)
        0x09.toByte(), 0x06.toByte(), // Usage (Keyboard)
        0xA1.toByte(), 0x01.toByte(), // Collection (Application)

        // Modifier byte (8 bits: Ctrl, Shift, Alt, GUI)
        0x05.toByte(), 0x07.toByte(), //   Usage Page (Key Codes)
        0x19.toByte(), 0xE0.toByte(), //   Usage Minimum (224 - Left Control)
        0x29.toByte(), 0xE7.toByte(), //   Usage Maximum (231 - Right GUI)
        0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(), //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(), //   Report Size (1)
        0x95.toByte(), 0x08.toByte(), //   Report Count (8)
        0x81.toByte(), 0x02.toByte(), //   Input (Data, Variable, Absolute)

        // Reserved byte
        0x95.toByte(), 0x01.toByte(), //   Report Count (1)
        0x75.toByte(), 0x08.toByte(), //   Report Size (8)
        0x81.toByte(), 0x01.toByte(), //   Input (Constant)

        // LED output report (5 bits: Num/Caps/Scroll/Compose/Kana)
        0x95.toByte(), 0x05.toByte(), //   Report Count (5)
        0x75.toByte(), 0x01.toByte(), //   Report Size (1)
        0x05.toByte(), 0x08.toByte(), //   Usage Page (LEDs)
        0x19.toByte(), 0x01.toByte(), //   Usage Minimum (1)
        0x29.toByte(), 0x05.toByte(), //   Usage Maximum (5)
        0x91.toByte(), 0x02.toByte(), //   Output (Data, Variable, Absolute)

        // LED padding (3 bits)
        0x95.toByte(), 0x01.toByte(), //   Report Count (1)
        0x75.toByte(), 0x03.toByte(), //   Report Size (3)
        0x91.toByte(), 0x01.toByte(), //   Output (Constant)

        // Key array (6 bytes)
        0x95.toByte(), 0x06.toByte(), //   Report Count (6)
        0x75.toByte(), 0x08.toByte(), //   Report Size (8)
        0x15.toByte(), 0x00.toByte(), //   Logical Minimum (0)
        0x25.toByte(), 0x65.toByte(), //   Logical Maximum (101)
        0x05.toByte(), 0x07.toByte(), //   Usage Page (Key Codes)
        0x19.toByte(), 0x00.toByte(), //   Usage Minimum (0)
        0x29.toByte(), 0x65.toByte(), //   Usage Maximum (101)
        0x81.toByte(), 0x00.toByte(), //   Input (Data, Array)

        0xC0.toByte()                 // End Collection
    )

    val EMPTY_REPORT: ByteArray = ByteArray(REPORT_SIZE) { 0x00 }
}
