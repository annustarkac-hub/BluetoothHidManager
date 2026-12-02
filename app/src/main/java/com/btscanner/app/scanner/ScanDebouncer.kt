package com.btscanner.app.scanner

import com.btscanner.app.data.ScanMode

/**
 * Decides whether a decoded frame should be accepted as a new scan.
 *
 * **Continuous mode**
 * - The same value is ignored while it keeps being seen within [sameBarcodeCooldownMs].
 *   Every sighting refreshes the timer, so a barcode left in front of the camera is typed
 *   once — not every 1.5 s. Take it away for the cooldown and it can be scanned again.
 * - Any accepted scan is followed by a global floor of [globalFloorMs] so shaky frames
 *   can't fire twice.
 *
 * **Trigger (gun) mode**
 * - Frames are ignored unless the trigger is armed.
 * - Holding the trigger arms it while held; a quick tap arms it for [tapArmWindowMs].
 * - The first accepted barcode disarms it until the next press (physical scan-gun behaviour).
 *
 * Pure Kotlin + an injected clock value, so it is fully unit-testable.
 */
class ScanDebouncer(
    sameBarcodeCooldownMs: Long = DEFAULT_COOLDOWN_MS,
    val globalFloorMs: Long = DEFAULT_GLOBAL_FLOOR_MS,
    val tapArmWindowMs: Long = DEFAULT_TAP_ARM_WINDOW_MS,
    val holdThresholdMs: Long = DEFAULT_HOLD_THRESHOLD_MS
) {
    @Volatile var sameBarcodeCooldownMs: Long = sameBarcodeCooldownMs

    var mode: ScanMode = ScanMode.CONTINUOUS
        @Synchronized set(value) {
            if (field != value) {
                field = value
                disarm()
            }
        }

    private var lastValue: String? = null
    private var lastSeenMs: Long = 0L
    private var lastAcceptedMs: Long? = null

    private var armed = false
    private var holding = false
    private var pressedAtMs = 0L
    private var armWindowStartMs = 0L

    /** Whether frames should be decoded at all right now (saves CPU in trigger mode). */
    @Synchronized
    fun isListening(nowMs: Long): Boolean = when (mode) {
        ScanMode.CONTINUOUS -> true
        ScanMode.TRIGGER -> armed && (holding || nowMs - armWindowStartMs <= tapArmWindowMs)
    }

    @Synchronized
    fun onTriggerPressed(nowMs: Long) {
        armed = true
        holding = true
        pressedAtMs = nowMs
        armWindowStartMs = nowMs
    }

    @Synchronized
    fun onTriggerReleased(nowMs: Long) {
        if (!holding) return
        holding = false
        if (nowMs - pressedAtMs >= holdThresholdMs) {
            armed = false // end of a press-and-hold
        } else {
            armWindowStartMs = nowMs // quick tap: stay armed for the tap window
        }
    }

    @Synchronized
    fun accept(value: String, nowMs: Long): Boolean {
        if (value.isEmpty()) return false
        return when (mode) {
            ScanMode.TRIGGER -> {
                if (!isListening(nowMs)) return false
                armed = false
                record(value, nowMs)
                true
            }
            ScanMode.CONTINUOUS -> {
                val sameAsLast = value == lastValue && nowMs - lastSeenMs < sameBarcodeCooldownMs
                if (value == lastValue) lastSeenMs = nowMs
                val accepted = lastAcceptedMs
                when {
                    sameAsLast -> false
                    accepted != null && nowMs - accepted < globalFloorMs -> false
                    else -> {
                        record(value, nowMs)
                        true
                    }
                }
            }
        }
    }

    @Synchronized
    fun reset() {
        lastValue = null
        lastAcceptedMs = null
        lastSeenMs = 0L
        disarm()
    }

    private fun disarm() {
        armed = false
        holding = false
    }

    private fun record(value: String, nowMs: Long) {
        lastValue = value
        lastSeenMs = nowMs
        lastAcceptedMs = nowMs
    }

    companion object {
        const val DEFAULT_COOLDOWN_MS = 1500L
        const val DEFAULT_GLOBAL_FLOOR_MS = 350L
        const val DEFAULT_TAP_ARM_WINDOW_MS = 3000L
        const val DEFAULT_HOLD_THRESHOLD_MS = 300L
    }
}
