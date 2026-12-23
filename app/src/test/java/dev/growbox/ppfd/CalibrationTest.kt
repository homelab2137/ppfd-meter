package dev.growbox.ppfd

import dev.growbox.ppfd.model.Calibration
import dev.growbox.ppfd.model.CalibrationCheck
import dev.growbox.ppfd.model.LiveReading
import dev.growbox.ppfd.model.checkCalibration
import dev.growbox.ppfd.model.isSaturated
import dev.growbox.ppfd.model.SensorRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationTest {
    private fun steady(lux: Float) = LiveReading().apply { onEvent(lux, 0) }

    private fun check(
        reference: Double?,
        reading: LiveReading,
        now: Long = 3_000,
        frozen: Boolean = false,
    ) = checkCalibration(reference, reading, now, maximumRange = 40_000f, isFrozen = frozen)

    private fun assertRejected(result: CalibrationCheck) =
        assertTrue(result.toString(), result is CalibrationCheck.Rejected)

    @Test
    fun acceptsStableReading() {
        val result = check(510.0, steady(30_000f)) as CalibrationCheck.Ready
        assertEquals(0.017, result.factor, 0.0001)
        assertEquals(30_000f, result.lux, 0.01f)
    }

    @Test
    fun rejectsDarkSensor() {
        // The audit's cases: 450 PPFD at 0 and 1 lx.
        assertRejected(check(450.0, steady(0f)))
        assertRejected(check(450.0, steady(1f)))
        assertRejected(check(12.0, steady(999f)))
    }

    @Test
    fun rejectsMissingStaleOrUnsteadyReading() {
        assertRejected(check(450.0, LiveReading()))
        assertRejected(check(450.0, steady(30_000f), now = 500))
        assertRejected(check(450.0, steady(30_000f), frozen = true))
        val changing = steady(10_000f).apply { onEvent(30_000f, 2_500) }
        assertRejected(check(450.0, changing))
    }

    @Test
    fun rejectsBadReferenceImplausibleFactorAndSaturation() {
        val reading = steady(10_000f)
        assertRejected(check(null, reading))
        assertRejected(check(0.0, reading))
        assertRejected(check(Double.NaN, reading))
        assertRejected(check(79.0, reading)) // factor below 0.008
        assertRejected(check(801.0, reading)) // factor above 0.08
        assertTrue(check(80.0, reading) is CalibrationCheck.Ready)
        assertTrue(check(800.0, reading) is CalibrationCheck.Ready)
        assertRejected(check(700.0, steady(40_000f)))
    }

    @Test
    fun saturationNearMaximumRange() {
        assertFalse(isSaturated(39_000f, 40_000f))
        assertTrue(isSaturated(39_200f, 40_000f))
        assertTrue(isSaturated(40_000f, 40_000f))
        assertFalse(isSaturated(40_000f, 0f))
    }

    @Test
    fun savedPreferences() {
        assertEquals(Calibration.None, Calibration.fromStored(null, null))
        assertEquals(Calibration.Valid(0.02f, null), Calibration.fromStored(0.02f, null))
        assertEquals(Calibration.Valid(0.08f, 5L), Calibration.fromStored(0.08f, 5L))
        assertEquals(Calibration.Invalid, Calibration.fromStored(0.1125f, null))
        assertEquals(Calibration.Invalid, Calibration.fromStored(Float.NaN, null))
    }

    @Test
    fun readingWithinReportedRangeIsSaturatedNearTheTop() {
        val range = SensorRange(10_000f)
        range.observe(10_000f)
        range.observe(10_400f) // not clearly above: the range is still trusted
        assertTrue(isSaturated(10_000f, range.maximum))
    }

    @Test
    fun readingClearlyAboveReportedRangeDropsIt() {
        val range = SensorRange(10_000f)
        range.observe(25_000f)
        assertFalse(isSaturated(25_000f, range.maximum))
        range.observe(9_900f)
        assertFalse(isSaturated(9_900f, range.maximum))
        val result = checkCalibration(450.0, steady(25_000f), 3_000, range.maximum, isFrozen = false)
        assertTrue(result.toString(), result is CalibrationCheck.Ready)
    }
}
