package dev.growbox.ppfd

import android.content.Context
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Looper
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import java.time.Duration
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = TALL_SCREEN)
class NavigationTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences("ppfd", Context.MODE_PRIVATE)
    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor = ShadowSensor.newInstance(Sensor.TYPE_LIGHT)
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun readPages() = readAllPlantPages()

    @After
    fun close() {
        scenario?.close()
    }

    private fun addSensor() {
        shadowOf(sensor).setMaximumRange(50_000f)
        shadowOf(sensors).addSensor(sensor)
    }

    private fun launch() {
        addSensor()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    private fun tap(value: String) {
        compose.onNodeWithText(value).performClick()
        compose.waitForIdle()
    }

    private fun shown(value: String) = compose.onNodeWithText(value, substring = true).assertIsDisplayed()

    private fun absent(value: String) =
        compose.onAllNodesWithText(value, substring = true).assertCountEquals(0)

    private fun type(value: String) {
        compose.onNode(hasSetTextAction()).performTextInput(value)
        compose.waitForIdle()
    }

    /** Returns true when this Back closed the app. */
    private fun back(): Boolean {
        var finishing = false
        scenario!!.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
            finishing = it.isFinishing
        }
        if (!finishing) compose.waitForIdle()
        return finishing
    }

    private fun pass(millis: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
        compose.waitForIdle()
    }

    private fun measure() {
        tap("Mierz")
        val event = SensorEventBuilder.newBuilder().setSensor(sensor).setValues(floatArrayOf(5_000f)).build()
        shadowOf(sensors).sendSensorEventToListeners(event)
        pass(2_500)
        shown("światła jest w sam raz")
    }

    @Test
    fun backLeadsFromTheOtherTabsToTheMeterAndThenOut() {
        launch()
        for (tab in listOf("Rośliny", "Ustawienia")) {
            tap(tab)
            assertFalse(back())
            shown("Światło roślin")
        }

        assertTrue(back())
    }

    @Test
    fun backFromAPlantPageReturnsToWhereItWasOpened() {
        launch()
        tap("Rośliny")
        tap("Monstera")
        back()
        shown("Poradnik roślin")

        tap("Pomiar")
        measure()
        tap("Szczegóły: liczby")
        tap("Jak dbać o tę roślinę")
        back()

        shown("światła jest w sam raz")
        shown("Jak dbać o tę roślinę")
    }

    @Test
    fun backClosesThePickerFirst() {
        launch()
        tap("Zmień")
        shown("Która roślina?")

        assertFalse(back())

        absent("Która roślina?")
    }

    @Test
    fun thePickerStartsEmptyAfterItWasLeftThroughATab() {
        launch()
        tap("Zmień")
        type("zzzz")
        tap("Ustawienia")
        tap("Pomiar")

        tap("Zmień")

        absent("zzzz")
    }

    @Test
    fun anEmptySearchInThePickerCanBeCleared() {
        launch()
        tap("Zmień")
        tap("Mało światła")
        type("zzzz")
        shown("Brak wyników")

        tap("Wyczyść wyszukiwanie")

        absent("Brak wyników")
        absent("zzzz")
        shown("✓ Każde światło")
    }

    @Test
    fun filterAndSearchSurviveAPlantPageATabSwitchAndRecreation() {
        launch()
        tap("Rośliny")
        tap("Mało światła")
        type("skrzydlokwiat")

        compose.onNodeWithText("Skrzydłokwiat").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Wstecz").performClick()
        compose.waitForIdle()
        shown("skrzydlokwiat")
        shown("✓ Mało światła")

        tap("Ustawienia")
        tap("Rośliny")
        shown("skrzydlokwiat")

        scenario!!.recreate()
        compose.waitForIdle()
        shown("skrzydlokwiat")
        shown("✓ Mało światła")
    }

    @Test
    fun everyCategorySurvivesAPlantPageATabSwitchAndRecreation() {
        launch()
        tap("Rośliny")
        for (category in USED_CATEGORIES) {
            val chosen = "✓ ${category.label}"
            tap(category.label)

            compose.onNodeWithText(PLANTS.first { it.category == category }.name).performClick()
            compose.waitForIdle()
            back()
            shown(chosen)

            tap("Ustawienia")
            tap("Rośliny")
            shown(chosen)

            scenario!!.recreate()
            compose.waitForIdle()
            shown(chosen)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h800dp")
    fun theListPositionSurvivesAPlantPage() {
        launch()
        tap("Rośliny")
        val last = PLANTS.last().name
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(last))
        compose.waitForIdle()
        absent("Poradnik roślin")

        tap(last)
        back()

        shown(last)
        absent("Poradnik roślin")
    }

    @Test
    fun changingTheThemeInTheAppKeepsTheScreen() {
        launch()
        tap("Ustawienia")

        tap("Ciemny")
        tap("Jasny")

        shown("Wygląd aplikacji")
    }

    @Test
    fun aSystemThemeChangeKeepsThePlantPageAndItsStage() {
        assumeStagedGuide()
        addSensor()
        // Only the controller can deliver a configuration change the way the system does.
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        compose.waitForIdle()
        tap("Rośliny")
        compose.onNodeWithText(PLANTS.first { it.hasStages }.name).performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Klon")[0].performClick()

        RuntimeEnvironment.setQualifiers("+night")
        val night = Configuration(activity.resources.configuration)
        controller.configurationChange(night)
        compose.waitForIdle()

        assertSame(activity, controller.get())
        assertEquals(
            Configuration.UI_MODE_NIGHT_YES,
            activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK,
        )
        shown("Mierz dla fazy: Klon")
        controller.close()
    }

    @Test
    fun anOldResultIsGoneAfterSwitchingTabsAndAFreshOneStays() {
        launch()
        measure()
        tap("Ustawienia")
        pass(60_000)
        tap("Pomiar")
        shown("światła jest w sam raz")

        tap("Rośliny")
        pass(11 * 60_000)
        back()

        absent("światła jest w sam raz")
        compose.onNodeWithText("Mierz").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h2400dp")
    fun valuesSavedByVersion12ShowWithACommaOnAnEnglishPhone() {
        prefs.edit()
            .putString("light_mode", "window")
            .putBoolean("window_calibrated", true)
            .putFloat("custom", 0.02f)
            .putString("custom_for", "window")
            .commit()
        launch()
        tap("Ustawienia")
        compose.onNodeWithText("Zaawansowane", substring = true).performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Zapisany współczynnik: 0,0200", substring = true).assertExists()
        assertEquals(0.02f, prefs.getFloat("custom", 0f), 0f)
    }
}
