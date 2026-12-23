package dev.growbox.ppfd

import dev.growbox.ppfd.model.LiveReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveReadingTest {

    @Test
    fun singleEventAfterChangeSettlesWithinTwoSeconds() {
        val reading = LiveReading()
        reading.onEvent(10_000f, 0)
        assertEquals(10_000f, reading.value(5_000)!!, 0.01f)

        reading.onEvent(500f, 5_000) // the only event after the change
        val halfWay = reading.value(5_500)!!
        assertTrue(halfWay > 500f && halfWay < 10_000f)
        assertEquals(500f, reading.value(7_000)!!, 0.01f)
    }

    @Test
    fun resultDependsOnTimeNotOnEventCount() {
        val one = LiveReading()
        val many = LiveReading()
        one.onEvent(1_000f, 0)
        many.onEvent(1_000f, 0)
        one.onEvent(3_000f, 2_000)
        for (t in 2_000L..2_500L step 50) many.onEvent(3_000f, t)
        assertEquals(one.value(2_500)!!, many.value(2_500)!!, 0.5f)
    }

    @Test
    fun noisySensorDoesNotMoveTheShownValue() {
        val reading = LiveReading()
        val shown = mutableSetOf<Float>()
        for (i in 0 until 100) {
            val t = i * 100L
            reading.onEvent(if (i % 2 == 0) 10_150f else 9_850f, t)
            val value = reading.value(t + 50)!!
            if (t >= 2_000) shown += value
        }
        assertEquals(1, shown.size)
        assertEquals(10_000f, shown.single(), 200f)
    }

    @Test
    fun resetForgetsTheOldValue() {
        val reading = LiveReading()
        reading.onEvent(10_000f, 0)
        reading.value(100)
        reading.reset() // resume
        assertNull(reading.value(200))
        assertNull(reading.stableLux(10_000))
        reading.onEvent(100f, 300)
        assertEquals(100f, reading.value(300)!!, 0.01f)
    }

    @Test
    fun unfreezeStartsFromTheCurrentLevel() {
        val reading = LiveReading()
        reading.onEvent(10_554f, 0)
        reading.value(100)
        reading.onEvent(300f, 200) // arrives while the screen is frozen
        reading.restartFromLatest(300)
        assertEquals(300f, reading.value(300)!!, 0.01f)
    }

    @Test
    fun steadyLightIsStableWithoutNewEvents() {
        val reading = LiveReading()
        reading.onEvent(5_000f, 0)
        assertNull(reading.stableLux(1_999))
        assertEquals(5_000f, reading.stableLux(2_000)!!, 0.01f)
        assertEquals(5_000f, reading.stableLux(3_600_000)!!, 0.01f)
    }

    @Test
    fun changingLightIsNotStable() {
        val reading = LiveReading()
        reading.onEvent(10_000f, 0)
        reading.onEvent(500f, 5_000)
        assertNull(reading.stableLux(6_000))
        assertNull(reading.stableLux(6_999))
        assertEquals(500f, reading.stableLux(7_000)!!, 0.01f)
    }
}
