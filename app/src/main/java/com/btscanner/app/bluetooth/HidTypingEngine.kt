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
 * Reliability measures (learned from real-PC testing, where a 20 ms key-down hold
 * produced doubled characters, dropped characters and runaway auto-repeat whenever
 * the Bluetooth link stalled):
 *
 *  1. **Short key hold.** Key-up is sent right after key-down ([keyHoldMs], default 0),
 *     and the configurable [type] `keystrokeDelayMs` gap comes *after* key-up. Any
 *     radio stall then delays down+up together instead of leaving the key "held" on
 *     the PC long enough to trigger OS auto-repeat.
 *  2. **Retries.** `sendReport` can return false while the Bluetooth stack is busy;
 *     each report is retried instead of being silently lost. Key-up retries harder.
 *  3. **Link warm-up.** After the link has been idle, a leading all-zero report is sent
 *     and we wait [warmUpMs] so the link leaves power-save (sniff) mode before the
 *     first real character.
 *  4. **Guaranteed release.** An all-zero report is always sent in `finally`, and a
 *     second one shortly after, so a lost key-up can never leave a key stuck.
 *
 * A [Mutex] guarantees that concurrent callers queue instead of interleaving.
 * The transport is abstracted as [sendReport] so this class is unit-testable on the JVM.
 */
class HidTypingEngine(
    private val keyHoldMs: Long = DEFAULT_KEY_HOLD_MS,
    private val warmUpMs: Long = DEFAULT_WARM_UP_MS,
    private val idleBeforeWarmUpMs: Long = DEFAULT_IDLE_BEFORE_WARM_UP_MS,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000 },
    private val sendReport: (ByteArray) -> Boolean
) {
    private val mutex = Mutex()
    private var lastActivityMs: Long? = null

    data class Result(
        val typedChars: Int,
        val skippedChars: Int,
        val success: Boolean,
        val retries: Int = 0
    )

    suspend fun type(
        text: String,
        suffix: SuffixType,
        keystrokeDelayMs: Long = DEFAULT_KEYSTROKE_DELAY_MS
    ): Result = mutex.withLock {
        val gapMs = keystrokeDelayMs.coerceIn(MIN_KEYSTROKE_DELAY_MS, MAX_KEYSTROKE_DELAY_MS)
        var typed = 0
        var skipped = 0
        var ok = true
        var retries = 0

        suspend fun send(report: ByteArray, attempts: Int): Boolean {
            repeat(attempts) { i ->
                if (sendReport(report.copyOf())) return true
                retries++
                delay(RETRY_BACKOFF_MS * (i + 1).coerceAtMost(4))
            }
            return false
        }

        suspend fun pressAndRelease(stroke: HidKeyMapper.KeyStroke): Boolean {
            if (!send(stroke.toReport(), KEY_DOWN_ATTEMPTS)) return false
            if (keyHoldMs > 0) delay(keyHoldMs)
            if (!send(HidDescriptor.EMPTY_REPORT, KEY_UP_ATTEMPTS)) return false
            delay(gapMs)
            return true
        }

        try {
            val last = lastActivityMs
            if (last == null || clockMs() - last >= idleBeforeWarmUpMs) {
                // Wake the link out of sniff mode with a harmless no-key report.
                ok = send(HidDescriptor.EMPTY_REPORT, KEY_UP_ATTEMPTS)
                if (ok) delay(warmUpMs)
            }
            if (ok) {
                for (ch in text) {
                    val stroke = HidKeyMapper.mapChar(ch)
                    if (stroke == null) {
                        skipped++
                        continue
                    }
                    if (!pressAndRelease(stroke)) {
                        ok = false
                        break
                    }
                    typed++
                }
            }
            if (ok) {
                val suffixStroke = when (suffix) {
                    SuffixType.ENTER -> HidKeyMapper.enterKey()
                    SuffixType.TAB -> HidKeyMapper.tabKey()
                    SuffixType.NONE -> null
                }
                if (suffixStroke != null) ok = pressAndRelease(suffixStroke)
            }
        } finally {
            // Never leave a key/modifier held down, even on failure or cancellation.
            withContext(NonCancellable) {
                send(HidDescriptor.EMPTY_REPORT, KEY_UP_ATTEMPTS)
                delay(TRAILING_RELEASE_DELAY_MS)
                send(HidDescriptor.EMPTY_REPORT, KEY_UP_ATTEMPTS)
                lastActivityMs = clockMs()
            }
        }
        Result(typedChars = typed, skippedChars = skipped, success = ok, retries = retries)
    }

    companion object {
        const val DEFAULT_KEYSTROKE_DELAY_MS = 20L
        const val MIN_KEYSTROKE_DELAY_MS = 10L
        const val MAX_KEYSTROKE_DELAY_MS = 60L

        const val DEFAULT_KEY_HOLD_MS = 0L
        const val DEFAULT_WARM_UP_MS = 80L
        const val DEFAULT_IDLE_BEFORE_WARM_UP_MS = 1_000L
        const val TRAILING_RELEASE_DELAY_MS = 30L

        const val KEY_DOWN_ATTEMPTS = 5
        const val KEY_UP_ATTEMPTS = 20
        const val RETRY_BACKOFF_MS = 5L
    }
}
