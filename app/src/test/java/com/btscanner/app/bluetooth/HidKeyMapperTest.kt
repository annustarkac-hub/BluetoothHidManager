package com.btscanner.app.bluetooth

import com.btscanner.app.bluetooth.HidKeyMapper.MOD_LEFT_SHIFT
import com.btscanner.app.bluetooth.HidKeyMapper.MOD_NONE
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HidKeyMapperTest {

    private fun assertStroke(ch: Char, modifier: Byte, keyCode: Int) {
        val s = HidKeyMapper.mapChar(ch)
        assertNotNull("No mapping for '$ch'", s)
        assertEquals("modifier for '$ch'", modifier, s!!.modifier)
        assertEquals("keyCode for '$ch'", keyCode.toByte(), s.keyCode)
    }

    @Test fun digits() {
        "1234567890".forEachIndexed { i, ch -> assertStroke(ch, MOD_NONE, 0x1E + i) }
    }

    @Test fun lowercaseLetters() {
        ('a'..'z').forEachIndexed { i, ch -> assertStroke(ch, MOD_NONE, 0x04 + i) }
    }

    @Test fun uppercaseLettersUseShift() {
        ('A'..'Z').forEachIndexed { i, ch -> assertStroke(ch, MOD_LEFT_SHIFT, 0x04 + i) }
    }

    @Test fun shiftedNumberRow() {
        "!@#$%^&*()".forEachIndexed { i, ch -> assertStroke(ch, MOD_LEFT_SHIFT, 0x1E + i) }
    }

    @Test fun punctuationPairs() {
        val pairs = listOf(
            Triple('-', '_', 0x2D), Triple('=', '+', 0x2E), Triple('[', '{', 0x2F),
            Triple(']', '}', 0x30), Triple('\\', '|', 0x31), Triple(';', ':', 0x33),
            Triple('\'', '"', 0x34), Triple('`', '~', 0x35), Triple(',', '<', 0x36),
            Triple('.', '>', 0x37), Triple('/', '?', 0x38)
        )
        for ((plain, shifted, code) in pairs) {
            assertStroke(plain, MOD_NONE, code)
            assertStroke(shifted, MOD_LEFT_SHIFT, code)
        }
    }

    @Test fun whitespaceAndControlKeys() {
        assertStroke(' ', MOD_NONE, 0x2C)
        assertStroke('\n', MOD_NONE, 0x28)
        assertStroke('\r', MOD_NONE, 0x28)
        assertStroke('\t', MOD_NONE, 0x2B)
        assertEquals(HidKeyMapper.KeyStroke(MOD_NONE, 0x28), HidKeyMapper.enterKey())
        assertEquals(HidKeyMapper.KeyStroke(MOD_NONE, 0x2B), HidKeyMapper.tabKey())
    }

    @Test fun everyPrintableAsciiIsMapped() {
        for (code in 0x20..0x7E) {
            assertNotNull("Unmapped ASCII 0x${code.toString(16)}", HidKeyMapper.mapChar(code.toChar()))
        }
    }

    @Test fun unsupportedCharactersReturnNull() {
        assertNull(HidKeyMapper.mapChar('é'))
        assertNull(HidKeyMapper.mapChar('₹'))
        assertNull(HidKeyMapper.mapChar('\u0000'))
    }

    @Test fun reportLayoutIsEightBytes() {
        val report = HidKeyMapper.KeyStroke(MOD_LEFT_SHIFT, 0x04).toReport()
        assertArrayEquals(byteArrayOf(0x02, 0, 0x04, 0, 0, 0, 0, 0), report)
    }
}
