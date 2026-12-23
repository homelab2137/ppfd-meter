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

    private fun launch() {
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

    @Test
    fun freshInstallOpensInWindowMode() {
        launch()

        compose.onNodeWithText("Okno").assertIsSelected()
        text("Monstera deliciosa").assertIsDisplayed()
        absent("Fotoperiod")
        assertEquals("window", prefs.getString("light_mode", null))
        assertTrue(prefs.getBoolean("auto_hours", false))
        assertEquals(12, prefs.getInt("hours", 0))
    }

    @Test
    fun oldInstallWithoutASavedLightOpensInWindowMode() {
        prefs.edit().putInt("plant", 1).commit()
        launch()

        compose.onNodeWithText("Okno").assertIsSelected()
        // The old plant index still picks the second plant.
        text("Epipremnum aureum").assertIsDisplayed()
        assertEquals("window", prefs.getString("light_mode", null))
    }

    @Test
    fun oldPlantIndexOutOfRangeFallsBackToTheFirstPlant() {
        prefs.edit().putInt("plant", 99).commit()
        launch()

        text("Monstera deliciosa").assertIsDisplayed()
    }

    @Test
    fun oldLedPresetBecomesALampAndTheOldKeyIsDropped() {
        prefs.edit().putInt("light", 0).putInt("hours", 16).commit()
        launch()

        compose.onNodeWithText("Lampa").assertIsSelected()
        compose.onNodeWithText("Biała LED").assertIsSelected()
        // Hours that differed from the plant's were chosen by hand.
        compose.onNodeWithText("16 h").assertIsDisplayed()
        compose.onNodeWithText("ręcznie").assertIsDisplayed()
        assertFalse(prefs.contains("light"))
        assertFalse(prefs.getBoolean("auto_hours", true))
    }

    @Test
    fun oldOwnCalibrationStaysSelectedForLamps() {
        prefs.edit().putInt("light", 4).putFloat("custom", 0.02f).commit()
        launch()

        compose.onNodeWithText("Własna kalibracja").assertIsSelected()
    }

    @Test
    fun theSavedPlantIsShownAfterARestart() {
        prefs.edit().putString("plant_id", "sansewieria").commit()
        launch()

        text("Dracaena trifasciata").assertIsDisplayed()
    }

    @Test
    fun unknownSavedPlantAndStageFallBack() {
        prefs.edit().putString("plant_id", "gone").putString("stage_id", "gone").commit()
        launch()

        text("Monstera deliciosa").assertIsDisplayed()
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
        tap("Fotoperiod")
        tap("18 h")

        assertEquals("lamp", prefs.getString("light_mode", null))
        assertEquals("fluorescent", prefs.getString("lamp", null))
        assertEquals(18, prefs.getInt("hours", 0))
        assertFalse(prefs.getBoolean("auto_hours", true))

        tap("Fotoperiod")
        tap("Auto")
        assertEquals(12, prefs.getInt("hours", 0))
        assertTrue(prefs.getBoolean("auto_hours", false))
    }

    @Test
    fun pickingACannabisStageShowsItOnTheMeterAndSavesIt() {
        launch()
        tap("Rośliny")
        tap("Siewka · 100–300")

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
        tap("Pełny poradnik pielęgnacji")
        compose.onNodeWithContentDescription("Wstecz").performClick()
        compose.waitForIdle()
        text("Światło roślin").assertIsDisplayed()

        tap("Pełny poradnik pielęgnacji")
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        text("Światło roślin").assertIsDisplayed()

        tap("Rośliny")
        tap("Sansewieria")
        tap("Mierz światło dla tej rośliny")

        text("Dracaena trifasciata").assertIsDisplayed()
        assertEquals("sansewieria", prefs.getString("plant_id", null))
    }

    @Test
    fun liveReadingCanBeHeldAndResumed() {
        addSensor()
        launch()
        emit(10_000f)
        compose.onNodeWithText("185").assertIsDisplayed()

        tap("Zatrzymaj")
        emit(20_000f)
        pass(1_500)
        compose.onNodeWithText("185").assertIsDisplayed()

        tap("Wznów")
        compose.onNodeWithText("370").assertIsDisplayed()
    }

    @Test
    fun leavingTheAppForgetsTheReading() {
        addSensor()
        launch()
        emit(10_000f)

        scenario!!.moveToState(Lifecycle.State.STARTED)
        scenario!!.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()

        text("-- lx").assertIsDisplayed()
    }

    @Test
    fun aReadingAtTheSensorMaximumIsFlagged() {
        addSensor()
        launch()
        emit(50_000f)

        text("Czujnik jest na maksimum").assertIsDisplayed()
    }

    @Test
    fun calibrationIsSavedUsedAndRemoved() {
        addSensor()
        launch()
        emit(10_000f)
        pass(2_500)
        tap("Ustawienia")
        compose.onNodeWithText("Wzorzec PPFD").performTextInput("200")
        tap("Kalibruj")
        tap("Zapisz")

        assertEquals(0.02f, prefs.getFloat("custom", 0f), 0.0001f)
        assertEquals("window", prefs.getString("custom_for", null))
        assertTrue(prefs.getBoolean("window_calibrated", false))
        compose.onNodeWithText("Zapisano kalibrację").assertIsDisplayed()
        tap("Pomiar")
        text("Okno (kalibracja)").assertIsDisplayed()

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
        tap("To kalibracja z okna")

        assertEquals("window", prefs.getString("custom_for", null))
        assertEquals("window", prefs.getString("light_mode", null))
        assertTrue(prefs.getBoolean("window_calibrated", false))
    }
}
