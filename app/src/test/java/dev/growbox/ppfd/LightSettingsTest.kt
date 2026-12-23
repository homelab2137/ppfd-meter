package dev.growbox.ppfd

import dev.growbox.ppfd.model.CUSTOM_LAMP
import dev.growbox.ppfd.model.Calibration
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.LightSettings
import dev.growbox.ppfd.model.Photoperiod
import dev.growbox.ppfd.model.PrefKeys
import dev.growbox.ppfd.model.activeLight
import dev.growbox.ppfd.model.afterCalibration
import dev.growbox.ppfd.model.afterCalibrationRemoved
import dev.growbox.ppfd.model.afterMovedToWindow
import dev.growbox.ppfd.model.availableLamps
import dev.growbox.ppfd.model.loadCalibration
import dev.growbox.ppfd.model.loadLightSettings
import dev.growbox.ppfd.model.loadPhotoperiod
import dev.growbox.ppfd.model.ppfdRangeForHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LightSettingsTest {

    private fun load(prefs: Map<String, *>) =
        loadLightSettings(prefs, loadCalibration(prefs))

    private fun factor(prefs: Map<String, *>) =
        activeLight(load(prefs), loadCalibration(prefs)).factor

    @Test
    fun newInstallStartsAtWindow() {
        assertEquals(LightMode.WINDOW, load(emptyMap<String, Any>()).mode)
        assertEquals(0.0185, factor(emptyMap<String, Any>()), 1e-9)
    }

    @Test
    fun migratesEveryV11IndexWithoutCalibration() {
        for (index in 0..2) {
            val settings = load(mapOf(PrefKeys.LEGACY_LIGHT to index))
            assertEquals(LightSettings(mode = LightMode.LAMP, lampId = "white_led"), settings)
            assertEquals(0.015, factor(mapOf(PrefKeys.LEGACY_LIGHT to index)), 1e-9)
        }
        assertEquals(LightMode.WINDOW, load(mapOf(PrefKeys.LEGACY_LIGHT to 3)).mode)
        // v1.1 showed white LED when "own calibration" had nothing usable.
        assertEquals("white_led", load(mapOf(PrefKeys.LEGACY_LIGHT to 4)).lampId)
        val bad = mapOf(PrefKeys.LEGACY_LIGHT to 4, PrefKeys.CUSTOM to 0.1125f)
        assertEquals(LightSettings(mode = LightMode.LAMP), load(bad))
    }

    @Test
    fun migratesEveryV11IndexWithCalibration() {
        for (index in 0..4) {
            val prefs = mapOf(
                PrefKeys.LEGACY_LIGHT to index,
                PrefKeys.CUSTOM to 0.02f,
                PrefKeys.CUSTOM_DATE to 5L,
            )
            val calibration = loadCalibration(prefs)
            assertEquals(Calibration.Valid(0.02f, 5L), calibration)
            val settings = load(prefs)
            val expected = when (index) {
                3 -> 0.0185
                4 -> 0.02
                else -> 0.015
            }
            assertEquals("index $index", expected, factor(prefs), 1e-6)
            // Kept and still selectable as a lamp; never applied to a window by itself.
            assertTrue(CUSTOM_LAMP in availableLamps(calibration))
            val window = activeLight(settings.copy(mode = LightMode.WINDOW), calibration)
            assertEquals(0.0185, window.factor, 1e-9)
        }
    }

    @Test
    fun savedChoiceWinsOverLegacyKey() {
        val prefs = mapOf(
            PrefKeys.MODE to "lamp",
            PrefKeys.LAMP to "fluorescent",
            PrefKeys.LEGACY_LIGHT to 3,
        )
        assertEquals(0.0135, factor(prefs), 1e-9)
        assertEquals(0.015, factor(mapOf(PrefKeys.MODE to "lamp", PrefKeys.LAMP to "gone")), 1e-9)
    }

    @Test
    fun calibrationMadeAtWindowStaysAtWindow() {
        val calibration = Calibration.Valid(0.03f, 1L, LightMode.WINDOW)
        val settings = afterCalibration(LightSettings(mode = LightMode.WINDOW))
        assertEquals(0.03, activeLight(settings, calibration).factor, 1e-6)
        val lamp = settings.copy(mode = LightMode.LAMP, lampId = CUSTOM_LAMP.id)
        assertEquals(0.015, activeLight(lamp, calibration).factor, 1e-9)
        assertFalse(CUSTOM_LAMP in availableLamps(calibration))
        val removed = afterCalibrationRemoved(settings)
        assertEquals(0.0185, activeLight(removed, Calibration.None).factor, 1e-9)
    }

    @Test
    fun calibrationMadeUnderLampStaysUnderLamp() {
        val calibration = Calibration.Valid(0.03f, 1L, LightMode.LAMP)
        val settings = afterCalibration(LightSettings(mode = LightMode.LAMP))
        assertEquals(0.03, activeLight(settings, calibration).factor, 1e-6)
        val window = settings.copy(mode = LightMode.WINDOW, windowCalibrated = true)
        assertEquals(0.0185, activeLight(window, calibration).factor, 1e-9)
    }

    @Test
    fun v11CalibrationCanBeMovedToWindow() {
        val moved = afterMovedToWindow(LightSettings(LightMode.LAMP, CUSTOM_LAMP.id))
        val calibration = Calibration.Valid(0.02f, null, LightMode.WINDOW)
        assertEquals(LightMode.WINDOW, moved.mode)
        assertEquals("white_led", moved.lampId)
        assertEquals(0.02, activeLight(moved, calibration).factor, 1e-6)
    }

    @Test
    fun manualHoursSurvivePlantChangeAndRestart() {
        val manual = Photoperiod().chosen(16)
        assertEquals(16, manual.hours(10))
        assertEquals(16, manual.hours(18))
        val stored = mapOf(
            PrefKeys.MODE to "lamp",
            PrefKeys.AUTO_HOURS to false,
            PrefKeys.HOURS to 16,
        )
        assertEquals(manual, loadPhotoperiod(stored, plantHours = 12))
        assertEquals(12, manual.copy(auto = true).hours(12))
    }

    @Test
    fun automaticHoursFollowThePlant() {
        val stored = mapOf(PrefKeys.MODE to "lamp", PrefKeys.HOURS to 12, PrefKeys.AUTO_HOURS to true)
        assertEquals(10, loadPhotoperiod(stored, plantHours = 10).hours(10))
        assertEquals(12, loadPhotoperiod(emptyMap<String, Any>(), plantHours = 12).hours(12))
    }

    @Test
    fun v11HandChangedHoursBecomeManual() {
        val changed = mapOf(PrefKeys.HOURS to 16, PrefKeys.AUTO_HOURS to true)
        assertEquals(Photoperiod(auto = false, manualHours = 16), loadPhotoperiod(changed, 12))
        val untouched = mapOf(PrefKeys.HOURS to 12)
        assertTrue(loadPhotoperiod(untouched, 12).auto)
    }

    @Test
    fun ppfdTargetKeepsTheDailyTotal() {
        assertEquals(150 to 300, ppfdRangeForHours(150, 300, plantHours = 12, hours = 12))
        assertEquals(113 to 225, ppfdRangeForHours(150, 300, plantHours = 12, hours = 16))
        assertEquals(300 to 600, ppfdRangeForHours(150, 300, plantHours = 12, hours = 6))
    }
}
