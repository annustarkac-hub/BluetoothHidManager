package com.btscanner.app.data

/** Key appended after every typed barcode. */
enum class SuffixType(val label: String) { ENTER("Enter"), TAB("Tab"), NONE("None") }

/** Continuous auto-scan vs. push-to-scan "gun" mode. */
enum class ScanMode { CONTINUOUS, TRIGGER }

data class AppSettings(
    val suffix: SuffixType = SuffixType.ENTER,
    val keystrokeDelayMs: Long = 20L,
    val sameBarcodeCooldownMs: Long = 1500L,
    val oneDimensionalOnly: Boolean = false,
    val beepEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val scanMode: ScanMode = ScanMode.CONTINUOUS,
    val autoReconnect: Boolean = true,
    val lastConnectedDeviceAddress: String? = null
)
