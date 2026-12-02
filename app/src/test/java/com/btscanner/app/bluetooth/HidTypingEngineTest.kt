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
    private fun down(mod: Int, key: Int) = listOf<Byte>(mod.toByte(), 0, key.toByte(), 0, 0, 0, 0, 0)

    /** Engine on the test scheduler's virtual clock. */
    private fun TestScope.engine(
        warmUpMs: Long = HidTypingEngine.DEFAULT_WARM_UP_MS,
        sink: (ByteArray) -> Boolean
    ) = HidTypingEngine(warmUpMs = warmUpMs, clockMs = { currentTime }, sendReport = sink)

    @Test fun warmUpThenDownUpPairsThenSuffixThenDoubleRelease() = runTest {
        val sent = mutableListOf<List<Byte>>()
        val engine = engine { sent += it.toList(); true }

        val result = engine.type("A1", SuffixType.ENTER, 20L)

        assertTrue(result.success)
        assertEquals(2, result.typedChars)
        assertEquals(0, result.retries)
        val expected = listOf(
            zero,                          // warm-up
            down(0x02, 0x04), zero,        // 'A' (Shift + a)
            down(0x00, 0x1E), zero,        // '1'
            down(0x00, 0x28), zero,        // Enter
            zero, zero                     // guaranteed release x2
        )
        assertEquals(expected, sent)
        // warm-up 80 + 3 strokes * 20ms gap + trailing 30
        assertEquals(80L + 60L + 30L, currentTime)
    }

    @Test fun keyUpFollowsKeyDownImmediately() = runTest {
        val times = mutableListOf<Long>()
        val engine = engine(warmUpMs = 0) { times += currentTime; true }
        engine.type("ab", SuffixType.NONE, 40L)
        // [warm-up, a-down, a-up, b-down, b-up, rel, rel]
        assertEquals(times[1], times[2]) // no hold between down and up
        assertEquals(times[3], times[4])
        assertEquals(40L, times[3] - times[2]) // gap comes after key-up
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
        engine.type("a", SuffixType.NONE) // idle again -> warm-up
        assertEquals(first, sent.size)
    }

    @Test fun suffixTabAndNone() = runTest {
        val sent = mutableListOf<ByteArray>()
        val engine = engine { sent += it; true }
        engine.type("x", SuffixType.TAB)
        assertEquals(0x2B.toByte(), sent[3][2])
        sent.clear()
        engine.type("x", SuffixType.NONE)
        assertEquals(4, sent.size) // down, up, release, release
    }

    @Test fun unsupportedCharsAreSkipped() = runTest {
        val sent = mutableListOf<ByteArray>()
        val engine = engine { sent += it; true }
        val r = engine.type("a€b", SuffixType.NONE)
        assertEquals(2, r.typedChars)
        assertEquals(1, r.skippedChars)
        assertEquals(1 + 4 + 2, sent.size)
    }

    @Test fun delayIsClampedToSafeRange() = runTest {
        val engine = engine(warmUpMs = 0) { true }
        engine.type("a", SuffixType.NONE, keystrokeDelayMs = 1L)
        assertEquals(10L + HidTypingEngine.TRAILING_RELEASE_DELAY_MS, currentTime)
    }

    @Test fun busyStackIsRetriedNotDropped() = runTest {
        var calls = 0
        val sent = mutableListOf<List<Byte>>()
        // Every 3rd call fails once.
        val engine = engine { calls++; if (calls % 3 == 0) false else { sent += it.toList(); true } }
        val r = engine.type("abc", SuffixType.ENTER)
        assertTrue(r.success)
        assertEquals(3, r.typedChars)
        assertTrue(r.retries > 0)
        val keys = sent.filter { it != zero }.map { it[2] }
        assertEquals(listOf<Byte>(0x04, 0x05, 0x06, 0x28), keys)
    }

    @Test fun persistentFailureStopsAndStillTriesToRelease() = runTest {
        var calls = 0
        val sent = mutableListOf<List<Byte>>()
        // Works for warm-up + 'a', then the link dies for good.
        val engine = engine { calls++; if (calls <= 3) { sent += it.toList(); true } else false }
        val r = engine.type("abc", SuffixType.ENTER)
        assertFalse(r.success)
        assertEquals(1, r.typedChars)
        assertEquals(zero, sent.last())
    }

    @Test fun concurrentCallsNeverInterleave() = runTest {
        val sent = mutableListOf<Byte>()
        val engine = engine { sent += it[2]; true }
        val a = async { engine.type("aaaa", SuffixType.NONE) }
        val b = async { engine.type("bbbb", SuffixType.NONE) }
        a.await(); b.await()
        val keys = sent.filter { it != 0.toByte() }
        assertEquals(List(4) { 0x04.toByte() } + List(4) { 0x05.toByte() }, keys)
    }

    @Test fun cancellationAlwaysSendsReleaseReport() = runTest {
        val sent = mutableListOf<List<Byte>>()
        val engine = engine(warmUpMs = 0) { sent += it.toList(); true }
        val job = launch { engine.type("abcdef", SuffixType.ENTER) }
        runCurrent()
        advanceTimeBy(10L) // inside the gap after 'a'
        job.cancel()
        job.join()
        assertEquals(down(0, 0x04), sent[1])
        assertEquals(zero, sent.last())
    }
}
