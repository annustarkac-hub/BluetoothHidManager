package com.btscanner.app.bluetooth

/**
 * Complete US-QWERTY ASCII-to-USB HID Usage ID mapper (Keyboard/Keypad Page 0x07).
 * Covers all printable ASCII characters (0x20..0x7E) plus Enter ('\n') and Tab ('\t').
 */
object HidKeyMapper {
    const val MOD_NONE: Byte = 0x00
    const val MOD_LEFT_SHIFT: Byte = 0x02

    const val KEY_ENTER: Byte = 0x28
    const val KEY_TAB: Byte = 0x2B
    const val KEY_SPACE: Byte = 0x2C

    data class KeyStroke(
        val modifier: Byte,
        val keyCode: Byte
    ) {
        fun toReport(): ByteArray = byteArrayOf(
            modifier,
            0x00,
            keyCode,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00
        )
    }

    private val symbolMap: Map<Char, KeyStroke> = mapOf(
        '\n' to KeyStroke(MOD_NONE, KEY_ENTER),
        '\r' to KeyStroke(MOD_NONE, KEY_ENTER),
        '\t' to KeyStroke(MOD_NONE, KEY_TAB),
        ' '  to KeyStroke(MOD_NONE, KEY_SPACE),

        // Shifted number row
        '!'  to KeyStroke(MOD_LEFT_SHIFT, 0x1E),
        '@'  to KeyStroke(MOD_LEFT_SHIFT, 0x1F),
        '#'  to KeyStroke(MOD_LEFT_SHIFT, 0x20),
        '$'  to KeyStroke(MOD_LEFT_SHIFT, 0x21),
        '%'  to KeyStroke(MOD_LEFT_SHIFT, 0x22),
        '^'  to KeyStroke(MOD_LEFT_SHIFT, 0x23),
        '&'  to KeyStroke(MOD_LEFT_SHIFT, 0x24),
        '*'  to KeyStroke(MOD_LEFT_SHIFT, 0x25),
        '('  to KeyStroke(MOD_LEFT_SHIFT, 0x26),
        ')'  to KeyStroke(MOD_LEFT_SHIFT, 0x27),

        // Punctuation & barcode symbols
        '-'  to KeyStroke(MOD_NONE, 0x2D),
        '_'  to KeyStroke(MOD_LEFT_SHIFT, 0x2D),
        '='  to KeyStroke(MOD_NONE, 0x2E),
        '+'  to KeyStroke(MOD_LEFT_SHIFT, 0x2E),
        '['  to KeyStroke(MOD_NONE, 0x2F),
        '{'  to KeyStroke(MOD_LEFT_SHIFT, 0x2F),
        ']'  to KeyStroke(MOD_NONE, 0x30),
        '}'  to KeyStroke(MOD_LEFT_SHIFT, 0x30),
        '\\' to KeyStroke(MOD_NONE, 0x31),
        '|'  to KeyStroke(MOD_LEFT_SHIFT, 0x31),
        ';'  to KeyStroke(MOD_NONE, 0x33),
        ':'  to KeyStroke(MOD_LEFT_SHIFT, 0x33),
        '\'' to KeyStroke(MOD_NONE, 0x34),
        '"'  to KeyStroke(MOD_LEFT_SHIFT, 0x34),
        '`'  to KeyStroke(MOD_NONE, 0x35),
        '~'  to KeyStroke(MOD_LEFT_SHIFT, 0x35),
        ','  to KeyStroke(MOD_NONE, 0x36),
        '<'  to KeyStroke(MOD_LEFT_SHIFT, 0x36),
        '.'  to KeyStroke(MOD_NONE, 0x37),
        '>'  to KeyStroke(MOD_LEFT_SHIFT, 0x37),
        '/'  to KeyStroke(MOD_NONE, 0x38),
        '?'  to KeyStroke(MOD_LEFT_SHIFT, 0x38)
    )

    fun mapChar(ch: Char): KeyStroke? = when (ch) {
        in 'a'..'z' -> KeyStroke(MOD_NONE, (0x04 + (ch - 'a')).toByte())
        in 'A'..'Z' -> KeyStroke(MOD_LEFT_SHIFT, (0x04 + (ch - 'A')).toByte())
        in '1'..'9' -> KeyStroke(MOD_NONE, (0x1E + (ch - '1')).toByte())
        '0'         -> KeyStroke(MOD_NONE, 0x27)
        else        -> symbolMap[ch]
    }

    fun enterKey(): KeyStroke = KeyStroke(MOD_NONE, KEY_ENTER)
    fun tabKey(): KeyStroke = KeyStroke(MOD_NONE, KEY_TAB)
}
