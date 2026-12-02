package com.btscanner.app.bluetooth

import com.btscanner.app.data.SuffixType
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Converts text into a strictly sequential stream of 8-byte HID keyboard reports.
 *
 * Every character is sent as key-down -> delay -> key-up -> delay. A [Mutex] guarantees
 * that concurrent callers (e.g. two fast scans) queue up instead of interleaving
 * characters, and a final all-zero report is always sent in `finally` so no key or
 * modifier can remain stuck down on the host.
 *
 * The transport is abstracted as [sendReport] so this class is unit-testable on the JVM.
 */
class HidTypingEngine(
    private val sendReport: (ByteArray) -> Boolean
) {
    private val mutex = Mutex()

    data class Result(
        val typedChars: Int,
        val skippedChars: Int,
        val success: Boolean
    )

    suspend fun type(
        text: String,
        suffix: SuffixType,
        keystrokeDelayMs: Long = DEFAULT_KEYSTROKE_DELAY_MS
    ): Result = mutex.withLock {
        val delayMs = keystrokeDelayMs.coerceIn(MIN_KEYSTROKE_DELAY_MS, MAX_KEYSTROKE_DELAY_MS)
        var typed = 0
        var skipped = 0
        var ok = true
        try {
            for (ch in text) {
                val stroke = HidKeyMapper.mapChar(ch)
                if (stroke == null) {
                    skipped++
                    continue
                }
                if (!pressAndRelease(stroke, delayMs)) {
                    ok = false
                    break
                }
                typed++
            }
            if (ok) {
                val suffixStroke = when (suffix) {
                    SuffixType.ENTER -> HidKeyMapper.enterKey()
                    SuffixType.TAB -> HidKeyMapper.tabKey()
                    SuffixType.NONE -> null
                }
                if (suffixStroke != null) ok = pressAndRelease(suffixStroke, delayMs)
            }
        } finally {
            // Never leave a key/modifier held down, even on cancellation.
            withContext(NonCancellable) { sendReport(HidDescriptor.EMPTY_REPORT.copyOf()) }
        }
        Result(typedChars = typed, skippedChars = skipped, success = ok)
    }

    private suspend fun pressAndRelease(stroke: HidKeyMapper.KeyStroke, delayMs: Long): Boolean {
        if (!sendReport(stroke.toReport())) return false
        delay(delayMs)
        if (!sendReport(HidDescriptor.EMPTY_REPORT.copyOf())) return false
        delay(delayMs)
        return true
    }

    companion object {
        const val DEFAULT_KEYSTROKE_DELAY_MS = 20L
        const val MIN_KEYSTROKE_DELAY_MS = 10L
        const val MAX_KEYSTROKE_DELAY_MS = 60L
    }
}
