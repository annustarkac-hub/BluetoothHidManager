package com.btscanner.app.bluetooth

import com.btscanner.app.data.SuffixType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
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

    @Test fun typesKeyDownKeyUpPairsThenSuffixThenFinalRelease() = runTest {
        val sent = mutableListOf<List<Byte>>()
        val engine = HidTypingEngine { sent += it.toList(); true }

        val result = engine.type("A1", SuffixType.ENTER, 20L)

        assertTrue(result.success)
        assertEquals(2, result.typedChars)
        val expected = listOf(
            listOf<Byte>(0x02, 0, 0x04, 0, 0, 0, 0, 0), zero, // 'A'
            listOf<Byte>(0x00, 0, 0x1E, 0, 0, 0, 0, 0), zero, // '1'
            listOf<Byte>(0x00, 0, 0x28, 0, 0, 0, 0, 0), zero, // Enter
            zero                                              // finally
        )
        assertEquals(expected, sent)
        // 3 strokes * 2 delays * 20ms
        assertEquals(120L, currentTime)
    }

    @Test fun suffixTabAndNone() = runTest {
        val sent = mutableListOf<ByteArray>()
        val engine = HidTypingEngine { sent += it; true }
        engine.type("x", SuffixType.TAB)
        assertEquals(0x2B.toByte(), sent[2][2])
        sent.clear()
        engine.type("x", SuffixType.NONE)
        assertEquals(3, sent.size) // down, up, final release
    }

    @Test fun unsupportedCharsAreSkipped() = runTest {
        val sent = mutableListOf<ByteArray>()
        val engine = HidTypingEngine { sent += it; true }
        val r = engine.type("a€b", SuffixType.NONE)
        assertEquals(2, r.typedChars)
        assertEquals(1, r.skippedChars)
        assertEquals(5, sent.size)
    }

    @Test fun delayIsClampedToSafeRange() = runTest {
        val engine = HidTypingEngine { true }
        engine.type("a", SuffixType.NONE, keystrokeDelayMs = 1L)
        assertEquals(20L, currentTime) // 2 * 10ms
    }

    @Test fun transportFailureStopsAndStillReleases() = runTest {
        var calls = 0
        val sent = mutableListOf<List<Byte>>()
        val engine = HidTypingEngine { calls++; sent += it.toList(); calls != 3 }
        val r = engine.type("abc", SuffixType.ENTER)
        assertFalse(r.success)
        assertEquals(1, r.typedChars)
        assertEquals(zero, sent.last())
    }

    @Test fun concurrentCallsNeverInterleave() = runTest {
        val sent = mutableListOf<Byte>()
        val engine = HidTypingEngine { sent += it[2]; true }
        val a = async { engine.type("aaaa", SuffixType.NONE) }
        val b = async { engine.type("bbbb", SuffixType.NONE) }
        a.await(); b.await()
        val keys = sent.filter { it != 0.toByte() }
        assertEquals(List(4) { 0x04.toByte() } + List(4) { 0x05.toByte() }, keys)
    }

    @Test fun cancellationAlwaysSendsReleaseReport() = runTest {
        val sent = mutableListOf<List<Byte>>()
        val engine = HidTypingEngine { sent += it.toList(); true }
        val job = launch { engine.type("abcdef", SuffixType.ENTER) }
        runCurrent()
        advanceTimeBy(10L) // mid key-down hold of 'a'
        job.cancel()
        job.join()
        assertEquals(listOf<Byte>(0, 0, 0x04, 0, 0, 0, 0, 0), sent.first())
        assertEquals(zero, sent.last())
    }
}
