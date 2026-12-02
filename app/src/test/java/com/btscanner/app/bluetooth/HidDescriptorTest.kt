package com.btscanner.app.bluetooth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HidDescriptorTest {
    @Test fun descriptorIs63Bytes() {
        assertEquals(63, HidDescriptor.KEYBOARD_REPORT_DESCRIPTOR.size)
    }

    @Test fun descriptorIsKeyboardCollectionWithoutReportId() {
        val d = HidDescriptor.KEYBOARD_REPORT_DESCRIPTOR
        assertEquals(0x05.toByte(), d[0]); assertEquals(0x01.toByte(), d[1]) // Generic Desktop
        assertEquals(0x09.toByte(), d[2]); assertEquals(0x06.toByte(), d[3]) // Keyboard
        assertEquals(0xC0.toByte(), d.last())                                // End Collection
        // No Report ID item (0x85) -> REPORT_ID must be 0
        assertTrue((0 until d.size step 2).none { d[it] == 0x85.toByte() })
        assertEquals(0, HidDescriptor.REPORT_ID)
    }

    @Test fun emptyReportIsAllZero() {
        assertEquals(8, HidDescriptor.EMPTY_REPORT.size)
        assertTrue(HidDescriptor.EMPTY_REPORT.all { it == 0.toByte() })
    }
}
