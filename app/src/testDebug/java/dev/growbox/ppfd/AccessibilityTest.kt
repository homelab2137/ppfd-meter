package dev.growbox.ppfd

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Looper
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.content.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import java.time.Duration
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor

/** A narrow phone, tall enough that a whole screen is composed at twice the font size. */
private const val NARROW = "w360dp-h6000dp-xhdpi"

/**
 * Every screen on a 360 dp phone: no word cut in two, nothing cut off, 48 dp touch targets, and
 * what a screen reader is told. Native graphics, so text is measured like on a phone.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = NARROW)
class AccessibilityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private lateinit var sensor: Sensor
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun readPages() = readAllPlantPages()

    @After
    fun close() {
        scenario?.close()
    }

    private fun launch(plant: String = "monstera", stage: String = "vegetative") {
        context.getSharedPreferences("ppfd", Context.MODE_PRIVATE).edit {
            putString("plant_id", plant)
            putString("stage_id", stage)
        }
        sensor = ShadowSensor.newInstance(Sensor.TYPE_LIGHT)
        shadowOf(sensor).setMaximumRange(50_000f)
        shadowOf(sensors).addSensor(sensor)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    private fun emit(lux: Float) {
        val event = SensorEventBuilder.newBuilder().setSensor(sensor).setValues(floatArrayOf(lux)).build()
        shadowOf(sensors).sendSensorEventToListeners(event)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        compose.waitForIdle()
    }

    private fun measure(lux: Float = 3_000f) {
        tap("Mierz")
        repeat(10) { emit(lux) }
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun nodes(): List<SemanticsNode> =
        compose.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()

    private fun SemanticsNode.words() = config.getOrNull(SemanticsProperties.Text)?.joinToString()

    private fun checkScreen(screen: String) {
        val problems = mutableListOf<String>()
        nodes().forEach { node ->
            val layouts = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
            layouts.forEach { problems += textProblems(it) }
        }
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).fetchSemanticsNodes()
            .forEach { node ->
                val minimum = with(node.layoutInfo.density) { 48 * density }
                // Touch bounds are clipped by a scrolling parent, the size of the node is not.
                val touch = node.touchBoundsInRoot
                val width = maxOf(touch.width, node.size.width.toFloat())
                val height = maxOf(touch.height, node.size.height.toFloat())
                if (width < minimum - 1 || height < minimum - 1) {
                    val name = node.config.getOrNull(SemanticsProperties.Text)
                        ?: node.config.getOrNull(SemanticsProperties.ContentDescription)
                    problems += "small target $name: $width x $height"
                }
            }
        assertEquals(screen, emptyList<String>(), problems)
    }

    private fun textProblems(layout: TextLayoutResult): List<String> {
        val text = layout.layoutInput.text.text
        val found = mutableListOf<String>()
        // The one-line teaser on a plant card is cut on purpose; the plant page has the whole text.
        val teaser = text.startsWith("DLI ") && " h · " in text && layout.layoutInput.maxLines == 1
        for (line in 0 until layout.lineCount) {
            if (layout.isLineEllipsized(line) && !teaser) found += "ellipsized: $text"
            if (line == layout.lineCount - 1) continue
            val end = layout.getLineEnd(line)
            val inWord = end in 1 until text.length &&
                text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
            // A web address is longer than the screen is wide and has to wrap somewhere.
            val address = (text.startsWith("Źródło: ") && '.' in text) || (' ' !in text && '/' in text)
            if (inWord && !address) found += "word broken at $end: $text"
        }
        if (layout.multiParagraph.didExceedMaxLines && !teaser) found += "cut off: $text"
        return found
    }

    private fun walkThroughTheApp() {
        launch()
        checkScreen("first run")
        tap("Lampa")
        compose.onAllNodesWithText("Zmień")[1].performClick()
        checkScreen("lamp instructions with the hours editor")
        tap("Okno")
        measure()
        tap("Szczegóły: liczby")
        checkScreen("result with details")
        tap("Następna roślina")
        checkScreen("plant picker")
        tap("Rośliny")
        checkScreen("plant list")
        tap("Ustawienia")
        checkScreen("settings")
        tap("Zmień godziny")
        tap("Zaawansowane")
        checkScreen("advanced settings")
        tap("Lampa")
        checkScreen("lamp factors")
    }

    @Test
    fun everyScreenFitsAtTheNormalFontSize() = walkThroughTheApp()

    @Test
    @Config(qualifiers = NARROW, fontScale = 1.3f)
    fun everyScreenFitsAtALargerFont() = walkThroughTheApp()

    @Test
    @Config(qualifiers = NARROW, fontScale = 2f)
    fun everyScreenFitsAtTwiceTheFontSize() = walkThroughTheApp()

    private fun plantPages() {
        if (hasStagedGuide) {
            launch("cannabis", "mother")
            checkScreen("cannabis measure tab")
            tap("Rośliny")
            // The title itself: the middle of the card is a stage choice at a large font.
            compose.onNodeWithText("Konopie (", substring = true, useUnmergedTree = true).performClick()
            compose.waitForIdle()
            checkScreen("cannabis page")
            compose.onNodeWithContentDescription("Wstecz").performClick()
        } else {
            launch()
            tap("Rośliny")
        }
        tap("Monstera")
        tap("Skąd te liczby")
        tap("Skąd te porady")
        listOf("Zdjęcia (6)", "Jak wygląda", "Odmiany", "Źródła opisu", "Autorzy zdjęć i licencje").forEach { tap(it) }
        checkScreen("house plant page")
        compose.onAllNodesWithContentDescription("Zdjęcie: ", substring = true)[0].performScrollTo().performClick()
        compose.waitForIdle()
        checkScreen("enlarged photo")
    }

    @Test
    fun plantPagesFitAtTheNormalFontSize() = plantPages()

    @Test
    @Config(qualifiers = NARROW, fontScale = 1.3f)
    fun plantPagesFitAtALargerFont() = plantPages()

    @Test
    @Config(qualifiers = NARROW, fontScale = 2f)
    fun plantPagesFitAtTwiceTheFontSize() = plantPages()

    @Test
    @Config(qualifiers = NARROW, fontScale = 2f)
    fun atALargeFontTheThemeChoicesStandOneUnderAnother() {
        launch()
        tap("Ustawienia")

        val tops = listOf("✓ System", "Jasny", "Ciemny").map {
            compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.top
        }
        assertEquals(tops.sorted().distinct(), tops)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun theChosenStageIsBroughtIntoView() {
        assumeStagedGuide()
        launch("cannabis", "mother")

        compose.onNodeWithText("Mateczna").assertIsDisplayed().assertIsSelected()
        val chip = compose.onNodeWithText("Mateczna").fetchSemanticsNode().boundsInRoot
        val width = nodes().first().boundsInRoot.width
        assertTrue("chip=$chip width=$width", chip.width > 100f && chip.right <= width)
    }

    private fun radio(name: String) =
        compose.onNodeWithContentDescription(name, useUnmergedTree = false)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))

    @Test
    fun choicesAreRadioButtonsNamedWithoutTheCheckMark() {
        launch()
        radio("Okno").assertIsSelected()
        tap("Lampa")
        radio("Biała LED").assertIsSelected()
        tap("Rośliny")
        radio("Wszystkie").assertIsSelected()
        tap("Ustawienia")
        radio("System").assertIsSelected()
        tap("Zmień godziny")
        compose.onNodeWithText("✓ Auto").performScrollTo()
        radio("Auto").assertIsSelected()
    }

    @Test
    fun stageChipsAndLampRowsAreRadioButtons() {
        if (hasStagedGuide) {
            launch("cannabis", "vegetative")
            compose.onNodeWithText("Wegetacja")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
                .assertIsSelected()
        } else {
            launch()
        }
        tap("Ustawienia")
        tap("Zaawansowane")
        tap("Lampa")

        val rows = compose.onAllNodesWithText("Świetlówka")
        rows[0].assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
    }

    @Test
    fun aNewLiveReadingDoesNotAnnounceTheResultAgain() {
        launch()
        measure()
        val titles = { nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.PaneTitle) } }
        val before = titles()
        assertEquals(1, before.size)

        emit(40_000f)

        assertEquals(before, titles())
        assertTrue(nodes().none { it.words() == before.single() && SemanticsProperties.LiveRegion in it.config })
    }

    @Test
    fun tabsAreNamedOnce() {
        launch()

        val tab = compose.onNodeWithText("Ustawienia").fetchSemanticsNode()
        assertEquals(null, tab.config.getOrNull(SemanticsProperties.ContentDescription))
    }
}
