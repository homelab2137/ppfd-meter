package dev.growbox.ppfd

import android.content.Context
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A little over the time a long snackbar stays. */
private const val SNACKBAR_LONG_MS = 11_000L

/** Near the top of the catalogue, like Monstera, so a message at the bottom does not cover its card. */
private const val POTHOS = "Epipremnum (pothos)"

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = TALL_SCREEN)
class MyPlantsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences("ppfd", Context.MODE_PRIVATE)
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun readPages() = readAllPlantPages()

    @After
    fun close() {
        scenario?.close()
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    private fun restart() {
        scenario!!.close()
        launch()
    }

    private fun stored() = prefs.getString("owned_plants", null)

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun press(description: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }

    private fun toggle(description: String) = compose.onNodeWithContentDescription(description)

    private fun showMine(species: String) = press("Moje rośliny, $species")

    private fun shown(text: String) = compose.onNodeWithText(text, substring = true).assertIsDisplayed()

    private fun absent(text: String) = compose.onAllNodesWithText(text, substring = true).assertCountEquals(0)

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    private fun own(vararg entries: String) = prefs.edit { putString("owned_plants", entries.joinToString(",")) }

    @Test
    fun aPlantIsMarkedCountedRemovedAndRestored() {
        launch()
        tap("Rośliny")

        press("Mam tę roślinę: Monstera")
        assertEquals("monstera:1", stored())
        toggle("Monstera: 1 sztuka")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        press("Jedna sztuka więcej: Monstera")
        toggle("Monstera: 2 sztuki").assertIsDisplayed()
        assertEquals("monstera:2", stored())
        press("Jedna sztuka mniej: Monstera")
        press("Usuń z moich roślin: Monstera")
        assertEquals("", stored())
        shown("Usunięto: Monstera")

        tap("Cofnij")
        assertEquals("monstera:1", stored())
        toggle("Monstera: 1 sztuka").assertIsDisplayed()
    }

    @Test
    fun aRemovalOnThePlantPageCanBeUndoneThere() {
        own("monstera:1")
        launch()
        tap("Rośliny")
        tap("Monstera")
        shown("Mam w domu")

        press("Usuń z moich roślin: Monstera")
        assertEquals("", stored())
        tap("Cofnij")
        assertEquals("monstera:1", stored())

        press("Jedna sztuka więcej: Monstera")
        press("Wstecz")
        toggle("Monstera: 2 sztuki").assertIsDisplayed()
    }

    private fun openMine(vararg entries: String) {
        own(*entries)
        launch()
        tap("Rośliny")
    }

    private fun remove(name: String) = press("Usuń z moich roślin: $name")

    private fun owned() = stored().orEmpty().split(',').filter { it.isNotEmpty() }.toSet()

    @Test
    fun twoQuickRemovalsCanBothBeUndone() {
        openMine("monstera:1", "epipremnum:1")
        remove("Monstera")
        remove(POTHOS)

        shown("Usunięto: $POTHOS")
        tap("Cofnij")
        assertEquals(setOf("epipremnum:1"), owned())
        shown("Usunięto: Monstera")
        tap("Cofnij")
        assertEquals(setOf("monstera:1", "epipremnum:1"), owned())
        absent("Usunięto")
    }

    @Test
    fun threeQuickRemovalsAreUndoneNewestFirstWithTheirCounts() {
        openMine("monstera:2", "epipremnum:1", "filodendron:1")
        press("Jedna sztuka mniej: Monstera")
        remove("Monstera")
        remove(POTHOS)
        remove("Filodendron")
        assertEquals("", stored())

        for (name in listOf("Filodendron", POTHOS, "Monstera")) {
            shown("Usunięto: $name")
            tap("Cofnij")
        }
        assertEquals(setOf("monstera:1", "epipremnum:1", "filodendron:1"), owned())
        absent("Usunięto")
    }

    @Test
    fun anOlderRemovalIsOfferedOnceTheNewerMessageTimesOut() {
        openMine("monstera:1", "epipremnum:1")
        remove("Monstera")
        remove(POTHOS)

        compose.mainClock.advanceTimeBy(SNACKBAR_LONG_MS)
        compose.waitForIdle()

        shown("Usunięto: Monstera")
        tap("Cofnij")
        assertEquals(setOf("monstera:1"), owned())
        absent("Usunięto")
    }

    @Test
    fun addingAPlantBackByHandWithdrawsOnlyItsOwnUndo() {
        openMine("monstera:1", "epipremnum:1")
        remove("Monstera")
        remove(POTHOS)

        press("Mam tę roślinę: $POTHOS")
        shown("Usunięto: Monstera")
        tap("Cofnij")
        assertEquals(setOf("monstera:1", "epipremnum:1"), owned())
        absent("Usunięto")
    }

    @Test
    fun removingTheSamePlantAgainMovesItToTheFront() {
        openMine("monstera:1", "epipremnum:1")
        remove("Monstera")
        remove(POTHOS)
        press("Mam tę roślinę: Monstera")
        remove("Monstera")

        shown("Usunięto: Monstera")
        tap("Cofnij")
        shown("Usunięto: $POTHOS")
        tap("Cofnij")
        assertEquals(setOf("monstera:1", "epipremnum:1"), owned())
        absent("Usunięto")
    }

    @Test
    fun pendingUndosSurviveOtherScreensAndRecreation() {
        openMine("monstera:1", "epipremnum:1")
        remove("Monstera")
        remove(POTHOS)

        tap("Pomiar")
        tap("Ustawienia")
        shown("Usunięto: $POTHOS")
        scenario!!.recreate()
        compose.waitForIdle()

        shown("Usunięto: $POTHOS")
        tap("Cofnij")
        tap("Rośliny")
        tap(POTHOS)
        shown("Usunięto: Monstera")
        tap("Cofnij")
        assertEquals(setOf("monstera:1", "epipremnum:1"), owned())
    }

    @Test
    fun theCountSurvivesARestartAndStopsAtTheLimit() {
        own("monstera:98")
        launch()
        tap("Rośliny")
        press("Jedna sztuka więcej: Monstera")
        toggle("Jedna sztuka więcej: Monstera").assertIsNotEnabled()
        press("Jedna sztuka więcej: Monstera")
        shown("Poradnik roślin")

        restart()
        tap("Rośliny")

        toggle("Monstera: 99 sztuk").assertIsDisplayed()
    }

    @Test
    fun anUpdateFromTheLastVersionKeepsItsSettings() {
        prefs.edit {
            putString("plant_id", "epipremnum")
            putString("stage_id", "vegetative")
            putString("theme_mode", "dark")
            putString("light_mode", "lamp")
            putString("lamp", "led_white")
            putBoolean("auto_hours", false)
            putInt("hours", 14)
            putBoolean("intro_seen", true)
            putString("recent_plants", "epipremnum:1000")
        }
        val before = prefs.all.toMap()

        launch()
        tap("Rośliny")

        toggle("Moje rośliny, 0 gatunków").assertIsDisplayed()
        assertEquals(before, prefs.all.filterKeys { it in before })
        assertEquals(null, stored())
    }

    @Test
    fun badStoredValuesDoNotBreakTheApp() {
        prefs.edit { putInt("owned_plants", 7) }
        launch()
        tap("Rośliny")
        toggle("Moje rośliny, 0 gatunków").assertIsDisplayed()
        scenario!!.close()

        own("cannabis:3", "nieznana:2", "monstera:-1", "epipremnum:100000", "śmieć")
        launch()
        tap("Rośliny")
        showMine("1 gatunek")
        shown("99 sztuk")
        shown("Epipremnum")
        absent("Monstera")
    }

    @Test
    fun cannabisHasNoOwnershipControl() {
        assumeStagedGuide()
        launch()
        tap("Rośliny")
        tap("Konopie · fazy")
        compose.onAllNodesWithText("Mam tę roślinę").assertCountEquals(0)

        compose.onNodeWithText("Konopie (", substring = true).performClick()
        compose.waitForIdle()
        compose.onAllNodesWithText("Mam tę roślinę").assertCountEquals(0)
        absent("Mam w domu")
    }

    @Test
    fun myPlantsStartsEmptyWithAWayBack() {
        launch()
        tap("Rośliny")
        toggle("Wszystkie").assertIsSelected()

        showMine("0 gatunków")
        shown("Nie masz tu jeszcze roślin")
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)

        tap("Pokaż wszystkie")
        shown("Monstera")
    }

    @Test
    fun myPlantsWorksWithSearchAndFiltersAndKeepsThemAfterAPlantPage() {
        own("monstera:2", "epipremnum:1")
        launch()
        tap("Rośliny")
        showMine("2 gatunki")
        shown("3 sztuki")
        absent("Sansewieria")

        compose.onNode(hasSetTextAction()).performTextInput("monst")
        compose.waitForIdle()
        absent("Epipremnum")
        tap("Monstera")
        press("Wstecz")

        toggle("Moje rośliny, 2 gatunki").assertIsSelected()
        shown("monst")
        absent("Epipremnum")

        // Cannabis cannot be owned, so its filter is not offered here.
        absent("Konopie · fazy")
        tap("Dużo światła")
        shown("Żadna z Twoich roślin nie pasuje")
        tap("Wyczyść wyszukiwanie")
        shown("Epipremnum")
        absent("Sansewieria")
    }

    @Test
    fun thePickerListsOwnedPlantsFirstAndNoPlantTwice() {
        own("zamiokulkas:1", "monstera:2")
        prefs.edit { putString("recent_plants", "epipremnum:2000,monstera:1000") }
        launch()
        tap("Zmień")

        assertTrue(top("Moje rośliny") < top("Monstera"))
        assertTrue(top("Monstera") < top("Zamiokulkas"))
        assertTrue(top("Zamiokulkas") < top("Ostatnio mierzone"))
        assertTrue(top("Ostatnio mierzone") < top("Epipremnum (pothos)"))
        assertTrue(top("Epipremnum (pothos)") < top("Wszystkie"))
        shown("Mam: 2 · mierzona")
        for (name in listOf("Monstera", "Zamiokulkas", "Epipremnum (pothos)")) {
            compose.onAllNodesWithText(name).assertCountEquals(1)
        }

        compose.onNode(hasSetTextAction()).performTextInput("monstera")
        compose.waitForIdle()
        shown("Pasujące rośliny są wyżej.")
        absent("Brak wyników")
    }

    @Test
    @Config(qualifiers = "w320dp-h2400dp", fontScale = 2f)
    fun theControlsAreLargeEnoughOnANarrowScreenAtTwiceTheFontSize() {
        own("monstera:2")
        launch()
        tap("Rośliny")

        for (description in listOf(
            "Wszystkie",
            "Moje rośliny, 1 gatunek",
            "Mam tę roślinę: Sansewieria",
            "Jedna sztuka mniej: Monstera",
            "Jedna sztuka więcej: Monstera",
        )) {
            val node = toggle(description)
            node.assertHeightIsAtLeast(48.dp)
            node.assertWidthIsAtLeast(48.dp)
            val bounds = node.fetchSemanticsNode().boundsInRoot
            assertTrue("$description $bounds", bounds.left >= 0f && bounds.width > 0f)
        }
        compose.onAllNodesWithContentDescription("Monstera: 2 sztuki").assertCountEquals(1)
    }
}
