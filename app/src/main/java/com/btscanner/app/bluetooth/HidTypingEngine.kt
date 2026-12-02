package com.btscanner.app.bluetooth

import com.btscanner.app.data.SuffixType
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Turns text into a paced stream of 8-byte HID keyboard reports.
 *
 * ## Why "state transitions" instead of key-down/key-up per character
 * A HID input report is the *complete keyboard state* ("these keys are down now"), not an
 * event. Real-PC testing showed that Android's Bluetooth stack silently drops reports when
 * they are queued faster than the link drains (e.g. while the PC keeps the link in sniff
 * mode). With down/up pairs, a lost key-up leaves the key held → doubled characters and
 * runaway auto-repeat (`8906600644357773`, `…7777777…`), and a lost Enter merges scans.
 *
 * So each character is sent as a single state change:
 *  - `[8] → [9]` releases 8 and presses 9 in one report (standard n-key behaviour);
 *  - an all-zero report is inserted only when the *same* key repeats (`"00"`, `"77"`) or the
 *    Shift state changes (modifier is pressed on its own first, so `!` never becomes `1`).
 * That roughly halves the number of reports for a barcode, so the stack's queue stays short,
 * and every report is idempotent: a duplicate or retried report can never add a character.
 *
 * Other measures:
 *  - Reports are evenly paced by `keystrokeDelayMs` (no bursts).
 *  - `sendReport` returning false is retried (safe — reports are idempotent).
 *  - After ≥1 s idle, a warm-up all-zero report + [warmUpMs] wait lets the link leave sniff mode.
 *  - The final release is sent [FINAL_RELEASES] times, also from `finally`, so nothing stays stuck.
 *  - A [Mutex] guarantees concurrent callers queue instead of interleaving.
 *
 * The transport is abstracted as [sendReport] so this class is unit-testable on the JVM.
 */
class HidTypingEngine(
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
        val retries: Int = 0,
        val reportsSent: Int = 0
    )

    /** Keyboard state as last reported to the host. */
    private data class State(val modifier: Byte, val keyCode: Byte) {
        fun toReport() = HidKeyMapper.KeyStroke(modifier, keyCode).toReport()
        companion object {
            val RELEASED = State(0, 0)
        }
    }

    suspend fun type(
        text: String,
        suffix: SuffixType,
        keystrokeDelayMs: Long = DEFAULT_KEYSTROKE_DELAY_MS
    ): Result = mutex.withLock {
        val gapMs = keystrokeDelayMs.coerceIn(MIN_KEYSTROKE_DELAY_MS, MAX_KEYSTROKE_DELAY_MS)
        var typed = 0
        var skipped = 0
        var retries = 0
        var sent = 0
        var ok = true
        var current = State.RELEASED

        suspend fun emit(state: State, attempts: Int = ATTEMPTS): Boolean {
            val report = state.toReport()
            for (i in 0 until attempts) {
                if (sendReport(report.copyOf())) {
                    sent++
                    current = state
                    delay(gapMs)
                    return true
                }
                retries++
                delay(RETRY_BACKOFF_MS * (i + 1).coerceAtMost(4))
            }
            return false
        }

        suspend fun press(stroke: HidKeyMapper.KeyStroke): Boolean {
            val target = State(stroke.modifier, stroke.keyCode)
            val c = current
            val mustRelease = (c.keyCode != 0.toByte() && (c.keyCode == target.keyCode || c.modifier != target.modifier)) ||
                (c.keyCode == 0.toByte() && c.modifier != 0.toByte() && c.modifier != target.modifier)
            if (mustRelease && !emit(State.RELEASED)) return false
            if (target.modifier != 0.toByte() && current.modifier != target.modifier) {
                if (!emit(State(target.modifier, 0))) return false // press Shift on its own first
            }
            return emit(target)
        }

        try {
            val last = lastActivityMs
            if (last == null || clockMs() - last >= idleBeforeWarmUpMs) {
                // Wake the link out of sniff mode with a harmless no-key report.
                ok = emit(State.RELEASED)
                if (ok) delay(warmUpMs)
            }
            if (ok) {
                for (ch in text) {
                    val stroke = HidKeyMapper.mapChar(ch)
                    if (stroke == null) {
                        skipped++
                        continue
                    }
                    if (!press(stroke)) {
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
                if (suffixStroke != null) ok = press(suffixStroke)
            }
        } finally {
            // Never leave a key/modifier held down, even on failure or cancellation.
            // Repeated on purpose: a single dropped release would trigger PC auto-repeat.
            withContext(NonCancellable) {
                repeat(FINAL_RELEASES) { emit(State.RELEASED) }
                lastActivityMs = clockMs()
            }
        }
        Result(typedChars = typed, skippedChars = skipped, success = ok, retries = retries, reportsSent = sent)
    }

    companion object {
        const val DEFAULT_KEYSTROKE_DELAY_MS = 20L
        const val MIN_KEYSTROKE_DELAY_MS = 10L
        const val MAX_KEYSTROKE_DELAY_MS = 60L

        const val DEFAULT_WARM_UP_MS = 80L
        const val DEFAULT_IDLE_BEFORE_WARM_UP_MS = 1_000L
        const val FINAL_RELEASES = 3

        const val ATTEMPTS = 10
        const val RETRY_BACKOFF_MS = 5L
    }
}
