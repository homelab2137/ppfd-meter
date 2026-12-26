package dev.growbox.ppfd

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Looper
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import java.time.Duration
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = TALL_SCREEN)
class MainActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences("ppfd", Context.MODE_PRIVATE)
    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var sensor: Sensor? = null
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun readPages() = readAllPlantPages()

    @After
    fun close() {
        scenario?.close()
    }

    private fun addSensor() {
        sensor = ShadowSensor.newInstance(Sensor.TYPE_LIGHT).also {
            shadowOf(it).setMaximumRange(50_000f)
            shadowOf(sensors).addSensor(it)
        }
    }

    private fun launch(withSensor: Boolean = true) {
        if (withSensor) addSensor()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    private fun emit(lux: Float) {
        val event = SensorEventBuilder.newBuilder().setSensor(sensor!!).setValues(floatArrayOf(lux)).build()
        shadowOf(sensors).sendSensorEventToListeners(event)
        compose.waitForIdle()
    }

    private fun pass(millis: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
        compose.waitForIdle()
    }

    private fun text(value: String) = compose.onNodeWithText(value, substring = true)

    private fun absent(value: String) =
        compose.onAllNodesWithText(value, substring = true).assertCountEquals(0)

    private fun tap(value: String) {
        compose.onNodeWithText(value).performClick()
        compose.waitForIdle()
    }

    /** Waits out one measurement of a steady light. */
    private fun measured(lux: Float = 5_000f) {
        launch()
        emit(lux)
        tap("Mierz")
        pass(2_500)
    }

    private fun back() {
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    /** The care guide is reached from the numbers under a result. */
    private fun openGuide() {
        if (compose.onAllNodesWithText("Jak dbać o tę roślinę").fetchSemanticsNodes().isEmpty()) {
            tap("Mierz")
            emit(10_000f)
            pass(2_500)
            tap("Szczegóły: liczby")
        }
        text("Jak dbać o tę roślinę").performClick()
        compose.waitForIdle()
    }

    @Test
    fun freshInstallOpensInWindowMode() {
        launch()

        compose.onNodeWithText("✓ Okno").assertIsSelected()
        compose.onNodeWithText("Monstera").assertIsDisplayed()
        absent("Fotoperiod")
        assertEquals("window", prefs.getString("light_mode", null))
        assertTrue(prefs.getBoolean("auto_hours", false))
        assertEquals(12, prefs.getInt("hours", 0))
    }

    @Test
    fun oldInstallWithoutASavedLightOpensInWindowMode() {
        prefs.edit().putInt("plant", 1).commit()
        launch()

        compose.onNodeWithText("✓ Okno").assertIsSelected()
        // The old plant index still picks the second plant.
        compose.onNodeWithText("Epipremnum (pothos)").assertIsDisplayed()
        assertEquals("window", prefs.getString("light_mode", null))
    }

    @Test
    fun oldPlantIndexOutOfRangeFallsBackToTheFirstPlant() {
        prefs.edit().putInt("plant", 99).commit()
        launch()

        compose.onNodeWithText("Monstera").assertIsDisplayed()
    }

    @Test
    fun oldLedPresetBecomesALampAndTheOldKeyIsDropped() {
        prefs.edit().putInt("light", 0).putInt("hours", 16).commit()
        launch()

        compose.onNodeWithText("✓ Lampa").assertIsSelected()
        compose.onNodeWithText("✓ Biała LED").assertIsSelected()
        // Hours that differed from the plant's were chosen by hand.
        text("Lampa świeci 16 h na dobę").assertIsDisplayed()
        text("Ustawione ręcznie").assertIsDisplayed()
        assertFalse(prefs.contains("light"))
        assertFalse(prefs.getBoolean("auto_hours", true))
    }

    @Test
    fun oldOwnCalibrationStaysSelectedForLamps() {
        prefs.edit().putInt("light", 4).putFloat("custom", 0.02f).commit()
        launch()

        compose.onNodeWithText("✓ Własna kalibracja").assertIsSelected()
    }

    @Test
    fun theSavedPlantIsShownAfterARestart() {
        prefs.edit().putString("plant_id", "sansewieria").commit()
        launch()

        compose.onNodeWithText("Sansewieria").assertIsDisplayed()
    }

    @Test
    fun unknownSavedPlantAndStageFallBack() {
        prefs.edit().putString("plant_id", "gone").putString("stage_id", "gone").commit()
        launch()

        compose.onNodeWithText("Monstera").assertIsDisplayed()
    }

    @Test
    fun darkThemeChoiceIsSavedAndDarkensTheSystemBars() {
        launch()
        tap("Ustawienia")
        tap("Ciemny")

        assertEquals("dark", prefs.getString("theme_mode", null))
        scenario!!.onActivity {
            assertFalse(WindowCompat.getInsetsController(it.window, it.window.decorView).isAppearanceLightStatusBars)
        }
        tap("Jasny")
        scenario!!.onActivity {
            assertTrue(WindowCompat.getInsetsController(it.window, it.window.decorView).isAppearanceLightStatusBars)
        }
    }

    @Test
    fun choicesMadeOnTheMeterAreSaved() {
        launch()
        tap("Lampa")
        tap("Świetlówka")
        text("Lampa świeci").performClick()
        tap("18 h")

        assertEquals("lamp", prefs.getString("light_mode", null))
        assertEquals("fluorescent", prefs.getString("lamp", null))
        assertEquals(18, prefs.getInt("hours", 0))
        assertFalse(prefs.getBoolean("auto_hours", true))

        tap("Auto")
        assertEquals(12, prefs.getInt("hours", 0))
        assertTrue(prefs.getBoolean("auto_hours", false))
    }

    @Test
    fun pickingACannabisStageShowsItOnTheMeterAndSavesIt() {
        assumeStagedGuide()
        launch()
        tap("Rośliny")
        tap("Siewka · 100–250")

        text("Konopie · Siewka").assertIsDisplayed()
        assertEquals("seedling", prefs.getString("stage_id", null))
        assertEquals(18, prefs.getInt("hours", 0))

        tap("Klon")
        text("Konopie · Klon").assertIsDisplayed()
        assertEquals("clone", prefs.getString("stage_id", null))
    }

    @Test
    fun aPlantGuideCanBeClosedOrAppliedToTheMeter() {
        launch()
        openGuide()
        compose.onNodeWithContentDescription("Wstecz").performClick()
        compose.waitForIdle()
        text("Światło roślin").assertIsDisplayed()

        openGuide()
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        text("Światło roślin").assertIsDisplayed()

        tap("Rośliny")
        tap("Sansewieria")
        tap("Mierz światło dla tej rośliny")

        compose.onNodeWithText("Sansewieria").assertIsDisplayed()
        assertEquals("sansewieria", prefs.getString("plant_id", null))
    }

    @Test
    fun instructionsShowOnceAndCanBeAskedForAgain() {
        launch()
        text("Skąd pada światło?").assertIsDisplayed()
        tap("Mierz")
        tap("Anuluj")

        absent("Skąd pada światło?")
        assertTrue(prefs.getBoolean("intro_seen", false))
        tap("Jak mierzyć")
        text("Skąd pada światło?").assertIsDisplayed()
        back()
        absent("Skąd pada światło?")
    }

    @Test
    fun aValueThatWasSteadyBeforeTheTapIsNotTaken() {
        launch()
        emit(5_000f)
        pass(5_000)

        tap("Mierz")
        pass(1_000)
        text("Czekam na stabilny odczyt").assertIsDisplayed()
        pass(1_500)
        text("Teraz światła jest w sam raz").assertIsDisplayed()
    }

    @Test
    fun liftingThePhoneDoesNotChangeTheAnswer() {
        measured()

        emit(100f)
        pass(5_000)

        text("Teraz światła jest w sam raz").assertIsDisplayed()
        tap("Zmierz jeszcze raz")
        pass(2_500)
        text("Teraz za ciemno dla tej rośliny").assertIsDisplayed()
    }

    @Test
    fun anUnsteadyLightOffersTheCurrentReadingAfterAWhile() {
        launch()
        tap("Mierz")
        absent("Pokaż odczyt teraz")
        repeat(18) {
            emit(if (it % 2 == 0) 2_000f else 20_000f)
            pass(500)
        }

        text("Światło się zmienia.").assertIsDisplayed()
        tap("Pokaż odczyt teraz")

        text("Odczyt zatrzymany, zanim się ustalił.").assertIsDisplayed()
    }

    @Test
    fun anotherPlantStartsOverAndTheLastOneIsListed() {
        measured()

        tap("Następna roślina")
        text("Która roślina?").assertIsDisplayed()
        text("Ostatnio mierzone").assertIsDisplayed()
        text("przed chwilą").assertIsDisplayed()
        // Closing keeps the answer that was on screen.
        tap("Zamknij")
        text("Teraz światła jest w sam raz").assertIsDisplayed()

        tap("Następna roślina")
        text("Dracaena trifasciata").performClick()

        compose.onNodeWithText("Sansewieria").assertIsDisplayed()
        absent("Teraz")
        compose.onNodeWithText("Mierz").assertIsDisplayed()
        assertEquals("sansewieria", prefs.getString("plant_id", null))
    }

    @Test
    fun thePickerCanSwitchBetweenWindowAndLamp() {
        measured()

        tap("Następna roślina")
        tap("Zmień na lampę")
        tap("Świetlówka")
        tap("Zmień na okno")
        back()

        // A window answer is not kept once the light was changed.
        absent("Teraz światła")
        text("Przy oknie").assertIsDisplayed()
        assertEquals("fluorescent", prefs.getString("lamp", null))
    }

    @Test
    fun lampTypeAndHoursRecalculateTheHeldReading() {
        prefs.edit().putString("light_mode", "lamp").commit()
        measured()
        text("Światła jest w sam raz").assertIsDisplayed()

        text("Lampa świeci").performClick()
        tap("10 h")
        text("Trochę za ciemno dla tej rośliny").assertIsDisplayed()
        tap("Auto")
        text("Światła jest w sam raz").assertIsDisplayed()
    }

    @Test
    fun aCannabisStageRecalculatesTheHeldReading() {
        assumeStagedGuide()
        prefs.edit().putString("plant_id", "cannabis").putString("stage_id", "seedling").commit()
        measured(10_000f)
        text("światła jest w sam raz").assertIsDisplayed()

        tap("Wcz. kwitnienie")
        text("za ciemno dla tej rośliny").assertIsDisplayed()
    }

    @Test
    fun rotationAndOtherTabsKeepTheAnswer() {
        measured()
        tap("Szczegóły: liczby")

        tap("Ustawienia")
        tap("Ciemny")
        tap("Pomiar")
        scenario!!.recreate()
        compose.waitForIdle()

        text("Teraz światła jest w sam raz").assertIsDisplayed()
        text("93 µmol/m²/s").assertIsDisplayed()
    }

    @Test
    fun rotationKeepsAMeasurementGoing() {
        launch()
        tap("Mierz")

        scenario!!.recreate()
        compose.waitForIdle()
        text("Czekam na stabilny odczyt").assertIsDisplayed()
        emit(5_000f)
        pass(2_500)

        text("Teraz światła jest w sam raz").assertIsDisplayed()
    }

    @Test
    fun leavingTheAppStopsAMeasurement() {
        launch()
        tap("Mierz")

        scenario!!.moveToState(Lifecycle.State.CREATED)
        scenario!!.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()

        absent("Czekam na stabilny odczyt")
        compose.onNodeWithText("Mierz").assertIsDisplayed()
    }

    @Test
    fun switchingTabsStopsAMeasurement() {
        launch()
        tap("Mierz")

        tap("Ustawienia")
        tap("Pomiar")

        absent("Czekam na stabilny odczyt")
    }

    @Test
    fun aShortAbsenceKeepsTheAnswerAndALongOneDropsIt() {
        measured()

        scenario!!.moveToState(Lifecycle.State.CREATED)
        pass(60_000)
        scenario!!.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        text("Teraz światła jest w sam raz").assertIsDisplayed()

        scenario!!.moveToState(Lifecycle.State.CREATED)
        pass(11 * 60_000)
        scenario!!.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        absent("Teraz światła")
        compose.onNodeWithText("Mierz").assertIsDisplayed()
    }

    @Test
    fun comingBackFromThePlantPageDropsAnAnswerOlderThanTenMinutes() {
        measured()
        tap("Szczegóły: liczby")

        openGuide()
        pass(60_000)
        back()
        text("Teraz światła jest w sam raz").assertExists()

        openGuide()
        pass(11 * 60_000)
        back()
        absent("Teraz światła")
    }

    @Test
    fun comingBackFromThePlantPickerDropsAnAnswerOlderThanTenMinutes() {
        measured()

        tap("Monstera")
        pass(60_000)
        back()
        text("Teraz światła jest w sam raz").assertExists()

        tap("Monstera")
        pass(11 * 60_000)
        back()
        absent("Teraz światła")
    }

    @Test
    fun aReadingAtTheSensorMaximumIsFlagged() {
        measured(50_000f)

        text("Czujnik jest na maksimum").assertIsDisplayed()
    }

    @Test
    fun theNoSensorScreenLeadsToThePlantGuide() {
        launch(withSensor = false)
        tap("Otwórz opisy roślin")

        text("Sansewieria").assertExists()
    }

    @Test
    fun aBrokenCalibrationOpensTheAdvancedSettings() {
        prefs.edit().putFloat("custom", -1f).commit()
        launch()
        text("Zapisana kalibracja jest błędna").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Usuń kalibrację").assertExists()
    }

    @Test
    fun calibrationIsSavedUsedAndRemoved() {
        launch()
        emit(10_000f)
        pass(2_500)
        tap("Ustawienia")
        text("Zaawansowane").performClick()
        compose.onNodeWithText("Wzorzec PPFD").performTextInput("200")
        tap("Kalibruj")
        tap("Zapisz")

        assertEquals(0.02f, prefs.getFloat("custom", 0f), 0.0001f)
        assertEquals("window", prefs.getString("custom_for", null))
        assertTrue(prefs.getBoolean("window_calibrated", false))
        compose.onNodeWithText("Zapisano kalibrację").assertIsDisplayed()
        tap("Pomiar")
        tap("Mierz")
        pass(2_500)
        tap("Szczegóły: liczby")
        text("200 µmol/m²/s").assertIsDisplayed()

        tap("Ustawienia")
        tap("Usuń kalibrację")
        tap("Usuń")

        assertFalse(prefs.contains("custom"))
        assertFalse(prefs.getBoolean("window_calibrated", true))
    }

    @Test
    fun anOldCalibrationCanBeReassignedToTheWindow() {
        prefs.edit().putFloat("custom", 0.02f).commit()
        launch()
        tap("Ustawienia")
        text("Zaawansowane").performClick()
        tap("To kalibracja z okna")

        assertEquals("window", prefs.getString("custom_for", null))
        assertEquals("window", prefs.getString("light_mode", null))
        assertTrue(prefs.getBoolean("window_calibrated", false))
    }
}
