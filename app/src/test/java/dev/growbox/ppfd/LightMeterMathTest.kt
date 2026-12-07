package dev.growbox.ppfd

import dev.growbox.ppfd.model.LIGHT_SOURCES
import dev.growbox.ppfd.model.LightMeterMath
import dev.growbox.ppfd.model.LightVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LightMeterMathTest {

    @Test
    fun calculatePpfdAndDli() {
        val ppfd = LightMeterMath.calculatePpfd(lux = 25_000.0, factor = 0.0170)
        assertEquals(425.0, ppfd, 0.01)

        val dli18 = LightMeterMath.calculateDli(ppfd = 500.0, hours = 18)
        assertEquals(32.4, dli18, 0.01)

        val dli12 = LightMeterMath.calculateDli(ppfd = 800.0, hours = 12)
        assertEquals(34.56, dli12, 0.01)
    }

    @Test
    fun evaluatePpfdBoundariesForCannabisVeg() {
        assertEquals(LightVerdict.TOO_DARK, LightMeterMath.evaluatePpfd(100.0, 300, 600))
        assertEquals(LightVerdict.SLIGHTLY_LOW, LightMeterMath.evaluatePpfd(250.0, 300, 600))
        assertEquals(LightVerdict.OPTIMAL, LightMeterMath.evaluatePpfd(300.0, 300, 600))
        assertEquals(LightVerdict.OPTIMAL, LightMeterMath.evaluatePpfd(450.0, 300, 600))
        assertEquals(LightVerdict.OPTIMAL, LightMeterMath.evaluatePpfd(600.0, 300, 600))
        assertEquals(LightVerdict.SLIGHTLY_HIGH, LightMeterMath.evaluatePpfd(720.0, 300, 600))
        assertEquals(LightVerdict.TOO_BRIGHT, LightMeterMath.evaluatePpfd(850.0, 300, 600))
    }

    @Test
    fun smoothLuxInitializesAndSmooths() {
        assertEquals(10_000f, LightMeterMath.smoothLux(0f, 10_000f), 0.01f)
        assertEquals(12_000f, LightMeterMath.smoothLux(10_000f, 20_000f), 0.01f)
        assertEquals(0f, LightMeterMath.smoothLux(0f, -50f), 0.01f)
    }

    @Test
    fun calibrateFactorRejectsInvalidInputs() {
        assertNull(LightMeterMath.calibrateFactor(0.0, 10_000.0))
        assertNull(LightMeterMath.calibrateFactor(-100.0, 10_000.0))
        assertNull(LightMeterMath.calibrateFactor(400.0, 0.5))
        assertNull(LightMeterMath.calibrateFactor(Double.NaN, 10_000.0))

        val calibrated = LightMeterMath.calibrateFactor(510.0, 30_000.0)
        assertNotNull(calibrated)
        assertEquals(0.017, calibrated!!, 0.0001)
    }

    @Test
    fun effectiveFactorHandlesPresetsAndCustom() {
        assertEquals(0.0170, LightMeterMath.effectiveFactor(0, 0.02f), 0.00001)
        assertEquals(0.0185, LightMeterMath.effectiveFactor(3, 0.02f), 0.00001)
        assertEquals(0.0215, LightMeterMath.effectiveFactor(LIGHT_SOURCES.lastIndex, 0.0215f), 0.0001)
    }

    @Test
    fun gaugeScaleMaxProvidesHeadroomAboveTarget() {
        assertTrue(LightMeterMath.gaugeScaleMax(300) >= 480f)
        assertTrue(LightMeterMath.gaugeScaleMax(950) >= 1500f)
    }
}
