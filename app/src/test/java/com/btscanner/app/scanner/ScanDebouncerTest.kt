package com.btscanner.app.scanner

import com.btscanner.app.data.ScanMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanDebouncerTest {

    // ---- Continuous mode ----

    @Test fun firstScanAccepted() {
        assertTrue(ScanDebouncer().accept("123", 0))
    }

    @Test fun emptyValueRejected() {
        assertFalse(ScanDebouncer().accept("", 0))
    }

    @Test fun sameBarcodeIgnoredWithinCooldown() {
        val d = ScanDebouncer(sameBarcodeCooldownMs = 1500)
        assertTrue(d.accept("A", 0))
        assertFalse(d.accept("A", 500))
        assertFalse(d.accept("A", 1400))
    }

    @Test fun barcodeHeldInViewIsTypedOnlyOnce() {
        val d = ScanDebouncer(sameBarcodeCooldownMs = 1500)
        assertTrue(d.accept("A", 0))
        // Seen continuously every 200 ms for 5 s -> never re-accepted.
        for (t in 200L..5000L step 200) assertFalse("t=$t", d.accept("A", t))
    }

    @Test fun sameBarcodeAcceptedAgainAfterOutOfViewForCooldown() {
        val d = ScanDebouncer(sameBarcodeCooldownMs = 1500)
        assertTrue(d.accept("A", 0))
        assertTrue(d.accept("A", 1500))
    }

    @Test fun differentBarcodeRespectsGlobalFloor() {
        val d = ScanDebouncer(globalFloorMs = 350)
        assertTrue(d.accept("A", 0))
        assertFalse(d.accept("B", 200))
        assertTrue(d.accept("B", 350))
    }

    @Test fun alternatingBarcodesAreEachAccepted() {
        val d = ScanDebouncer()
        assertTrue(d.accept("A", 0))
        assertTrue(d.accept("B", 400))
        assertTrue(d.accept("A", 800))
    }

    @Test fun cooldownIsAdjustableAtRuntime() {
        val d = ScanDebouncer(sameBarcodeCooldownMs = 3000)
        assertTrue(d.accept("A", 0))
        d.sameBarcodeCooldownMs = 500
        assertTrue(d.accept("A", 600))
    }

    @Test fun resetForgetsLastBarcode() {
        val d = ScanDebouncer()
        assertTrue(d.accept("A", 0))
        d.reset()
        assertTrue(d.accept("A", 10))
    }

    // ---- Trigger (gun) mode ----

    private fun trigger() = ScanDebouncer().apply { mode = ScanMode.TRIGGER }

    @Test fun triggerModeIgnoresFramesUntilPressed() {
        val d = trigger()
        assertFalse(d.isListening(0))
        assertFalse(d.accept("A", 0))
    }

    @Test fun holdAcceptsExactlyOneBarcodeThenLocks() {
        val d = trigger()
        d.onTriggerPressed(0)
        assertTrue(d.isListening(10))
        assertTrue(d.accept("A", 100))
        assertFalse(d.isListening(150))
        assertFalse(d.accept("B", 200)) // still holding but locked
        d.onTriggerReleased(1000)
        d.onTriggerPressed(1100)
        assertTrue(d.accept("A", 1200)) // same barcode OK on a new press
    }

    @Test fun releasingHoldDisarms() {
        val d = trigger()
        d.onTriggerPressed(0)
        d.onTriggerReleased(500) // >= hold threshold
        assertFalse(d.isListening(510))
        assertFalse(d.accept("A", 520))
    }

    @Test fun quickTapStaysArmedForTapWindow() {
        val d = ScanDebouncer(tapArmWindowMs = 3000).apply { mode = ScanMode.TRIGGER }
        d.onTriggerPressed(0)
        d.onTriggerReleased(100) // quick tap
        assertTrue(d.isListening(2000))
        assertTrue(d.accept("A", 2000))
        assertFalse(d.accept("B", 2100)) // locked after one scan
    }

    @Test fun quickTapExpires() {
        val d = ScanDebouncer(tapArmWindowMs = 3000).apply { mode = ScanMode.TRIGGER }
        d.onTriggerPressed(0)
        d.onTriggerReleased(100)
        assertFalse(d.isListening(3200))
        assertFalse(d.accept("A", 3200))
    }

    @Test fun switchingModeDisarms() {
        val d = trigger()
        d.onTriggerPressed(0)
        d.mode = ScanMode.CONTINUOUS
        d.mode = ScanMode.TRIGGER
        assertFalse(d.isListening(10))
    }
}
