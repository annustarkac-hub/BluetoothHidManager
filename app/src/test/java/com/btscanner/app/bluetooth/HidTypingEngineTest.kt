package com.btscanner.app.bluetooth

import com.btscanner.app.data.SuffixType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HidTypingEngineTest {

    private val zero = HidDescriptor.EMPTY_REPORT.toList()
    private fun st(mod: Int, key: Int) = listOf<Byte>(mod.toByte(), 0, key.toByte(), 0, 0, 0, 0, 0)

    private fun TestScope.engine(warmUpMs: Long = HidTypingEngine.DEFAULT_WARM_UP_MS, sink: (ByteArray) -> Boolean) =
        HidTypingEngine(warmUpMs = warmUpMs, clockMs = { currentTime }, sendReport = sink)

    /**
     * Simulates how a host OS turns the report stream into typed text: a character is produced
     * whenever a key appears in a report that wasn't in the previous one. Duplicated reports
     * therefore never produce extra characters.
     */
    private fun hostTyped(reports: List<List<Byte>>): String {
        val reverse = buildMap {
            for (c in (0x20..0x7E).map { it.toChar() } + '\n' + '\t') {
                HidKeyMapper.mapChar(c)?.let { putIfAbsent(it.modifier to it.keyCode, c) }
            }
        }
        val sb = StringBuilder()
        var prevKey: Byte = 0
        for (r in reports) {
            val mod = r[0]; val key = r[2]
            if (key != 0.toByte() && key != prevKey) sb.append(reverse[mod to key] ?: '?')
            prevKey = key
        }
        return sb.toString()
    }

    @Test fun barcodeUsesStateTransitionsAndFewReports() = runTest {
        val sent = mutableListOf<List<Byte>>()
        val engine = engine { sent += it.toList(); true }
        val r = engine.type("8906006435773", SuffixType.ENTER, 20L)
        assertTrue(r.success)
        assertEquals(13, r.typedChars)
        assertEquals("8906006435773\n", hostTyped(sent))
        // warm-up + 13 chars + 2 releases for "00"/"77" + Enter + 3 final releases
        assertEquals(1 + 13 + 2 + 1 + 3, sent.size)
        assertEquals(20, r.reportsSent)
    }

    @Test fun differentKeysTransitionDirectly() = runTest {
        val sent = mutableListOf<List<Byte>>()
        val engine = engine(warmUpMs = 0) { sent += it.toList(); true }
        engine.type("89", SuffixType.NONE)
        assertEquals(listOf(zero, st(0, 0x25), st(0, 0x26), zero, zero, zero), sent)
    }

    @Test fun repeatedKeyIsReleasedInBetween() = runTest {
        val sent = mutableListOf<List<Byte>>()
        val engine = engine(warmUpMs = 0) { sent += it.toList(); true }
        engine.type("00", SuffixType.NONE)
        assertEquals(listOf(zero, st(0, 0x27), zero, st(0, 0x27), zero, zero, zero), sent)
    }

    @Test fun shiftIsPressedAloneAndReleasedBeforeUnshiftedKey() = runTest {
        val sent = mutableListOf<List<Byte>>()
        val engine = engine(warmUpMs = 0) { sent += it.toList(); true }
        engine.type("A!1a", SuffixType.NONE)
        assertEquals(
            listOf(
                zero,
                st(2, 0), st(2, 0x04),        // Shift, then Shift+A
                st(2, 0x1E),                  // '!' = Shift+1 (same modifier, different key)
                zero, st(0, 0x1E),            // '1': Shift must be released first
                st(0, 0x04),                  // 'a'
                zero, zero, zero
            ),
            sent
        )
        assertEquals("A!1a", hostTyped(sent))
    }

    @Test fun everyPrintableCharacterRoundTrips() = runTest {
        val all = (0x20..0x7E).map { it.toChar() }.joinToString("")
        val sent = mutableListOf<List<Byte>>()
        val engine = engine(warmUpMs = 0) { sent += it.toList(); true }
        engine.type(all + all.reversed() + "aaAA11!!", SuffixType.TAB)
        assertEquals(all + all.reversed() + "aaAA11!!\t", hostTyped(sent))
    }

    @Test fun duplicatedReportsNeverAddCharacters() = runTest {
        val sent = mutableListOf<List<Byte>>()
        // Simulate a link that delivers every report twice.
        val engine = engine { sent += it.toList(); sent += it.toList(); true }
        engine.type("8906006435773", SuffixType.ENTER)
        assertEquals("8906006435773\n", hostTyped(sent))
    }

    @Test fun reportsAreEvenlyPaced() = runTest {
        val times = mutableListOf<Long>()
        val engine = engine(warmUpMs = 0) { times += currentTime; true }
        engine.type("1234", SuffixType.NONE, 25L)
        val gaps = times.zipWithNext { a, b -> b - a }
        assertTrue("gaps=$gaps", gaps.all { it == 25L })
    }

    @Test fun warmUpOnlyAfterIdle() = runTest {
        val sent = mutableListOf<List<Byte>>()
        val engine = engine { sent += it.toList(); true }
        engine.type("a", SuffixType.NONE)
        val first = sent.size
        sent.clear()
        engine.type("a", SuffixType.NONE) // immediately again -> no warm-up
        assertEquals(first - 1, sent.size)
        sent.clear()
        advanceTimeBy(HidTypingEngine.DEFAULT_IDLE_BEFORE_WARM_UP_MS)
        engine.type("a", SuffixType.NONE)
        assertEquals(first, sent.size)
    }

    @Test fun unsupportedCharsAreSkipped() = runTest {
        val sent = mutableListOf<List<Byte>>()
        val engine = engine { sent += it.toList(); true }
        val r = engine.type("a€b", SuffixType.NONE)
        assertEquals(2, r.typedChars)
        assertEquals(1, r.skippedChars)
        assertEquals("ab", hostTyped(sent))
    }

    @Test fun delayIsClampedToSafeRange() = runTest {
        val times = mutableListOf<Long>()
        val engine = engine(warmUpMs = 0) { times += currentTime; true }
        engine.type("ab", SuffixType.NONE, keystrokeDelayMs = 1L)
        assertEquals(HidTypingEngine.MIN_KEYSTROKE_DELAY_MS, times[2] - times[1])
    }

    @Test fun busyStackIsRetriedNotDropped() = runTest {
        var calls = 0
        val sent = mutableListOf<List<Byte>>()
        val engine = engine { calls++; if (calls % 3 == 0) false else { sent += it.toList(); true } }
        val r = engine.type("8906006435773", SuffixType.ENTER)
        assertTrue(r.success)
        assertTrue(r.retries > 0)
        assertEquals("8906006435773\n", hostTyped(sent))
    }

    @Test fun persistentFailureStopsAndStillTriesToRelease() = runTest {
        var calls = 0
        val sent = mutableListOf<List<Byte>>()
        // Works for warm-up + 'a', then the link dies for good, then recovers for the release.
        val engine = engine {
            calls++
            val ok = calls <= 2 || calls > 2 + HidTypingEngine.ATTEMPTS
            if (ok) sent += it.toList()
            ok
        }
        val r = engine.type("abc", SuffixType.ENTER)
        assertFalse(r.success)
        assertEquals(1, r.typedChars)
        assertEquals(zero, sent.last())
    }

    @Test fun concurrentCallsNeverInterleave() = runTest {
        val sent = mutableListOf<List<Byte>>()
        val engine = engine { sent += it.toList(); true }
        val a = async { engine.type("1111", SuffixType.ENTER) }
        val b = async { engine.type("2222", SuffixType.ENTER) }
        a.await(); b.await()
        assertEquals("1111\n2222\n", hostTyped(sent))
    }

    @Test fun cancellationAlwaysEndsReleased() = runTest {
        val sent = mutableListOf<List<Byte>>()
        val engine = engine(warmUpMs = 0) { sent += it.toList(); true }
        val job = launch { engine.type("abcdef", SuffixType.ENTER) }
        runCurrent()
        advanceTimeBy(30L) // mid-string
        job.cancel()
        job.join()
        assertEquals(st(0, 0x04), sent[1])
        assertEquals(List(HidTypingEngine.FINAL_RELEASES) { zero }, sent.takeLast(HidTypingEngine.FINAL_RELEASES))
    }
}
