package com.btscanner.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Raw palette. Screens never use these directly — they read [MaterialTheme.colorScheme]
 * or [BtColors] (semantic status colours), so the palette can be retuned in one place.
 */
internal object Palette {
    // Obsidian / slate neutrals (cool, slightly blue-tinted)
    val Obsidian950 = Color(0xFF05070B)
    val Obsidian900 = Color(0xFF090C12)
    val Slate850 = Color(0xFF0E131B)
    val Slate800 = Color(0xFF121923)
    val Slate750 = Color(0xFF17202C)
    val Slate700 = Color(0xFF1D2734)
    val Slate650 = Color(0xFF25303F)
    val Slate600 = Color(0xFF2E3A4B)
    val Slate500 = Color(0xFF475569)
    val Slate400 = Color(0xFF8A97AA)
    val Slate300 = Color(0xFFB7C1CF)
    val Slate100 = Color(0xFFE8EDF4)
    val Slate50 = Color(0xFFF5F7FA)

    // Emerald accent
    val Emerald200 = Color(0xFFA7F3D0)
    val Emerald300 = Color(0xFF6EE7B7)
    val Emerald400 = Color(0xFF34D399)
    val Emerald600 = Color(0xFF059669)
    val Emerald900 = Color(0xFF053B2C)
    val Emerald950 = Color(0xFF022C1F)

    // Supporting hues
    val Amber400 = Color(0xFFFBBF24)
    val Amber950 = Color(0xFF2B1D04)
    val Red400 = Color(0xFFF87171)
    val Red950 = Color(0xFF2C0B0B)
    val Sky300 = Color(0xFF7DD3FC)
    val Sky950 = Color(0xFF082233)
}
