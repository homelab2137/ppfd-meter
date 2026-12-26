package dev.growbox.ppfd

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import dev.growbox.ppfd.ui.screens.PlantDetailScreen
import dev.growbox.ppfd.ui.screens.PlantListScreen
import dev.growbox.ppfd.ui.screens.PlantPickerScreen
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.WINDOW_LIGHT
import dev.growbox.ppfd.ui.theme.PpfdMeterTheme
import dev.growbox.ppfd.ui.theme.ThemeMode
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h6000dp")
class PlantScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private val cannabis by lazy { PLANTS.first { it.hasStages } }
    private val monstera = findPlantById("monstera")!!

    private fun list(activeId: String = "monstera", stageId: String? = null) = compose.setContent {
        PpfdMeterTheme(ThemeMode.LIGHT) {
            PlantListScreen(
                activePlantId = activeId,
                activeStageId = stageId,
                onOpenDetail = { events += "detail ${it.id}" },
                onSelectStageForMeter = { plant, stage -> events += "meter ${plant.id} ${stage.id}" },
            )
        }
    }

    private fun detail(plant: Plant, stageId: String? = null) = compose.setContent {
        PpfdMeterTheme(ThemeMode.DARK) {
            PlantDetailScreen(
                plant = plant,
                initialStageId = stageId,
                onBack = { events += "back" },
                onApplyForMeter = { p, stage -> events += "apply ${p.id} ${stage?.id}" },
            )
        }
    }

    private fun absent(value: String) = compose.onAllNodesWithText(value).assertCountEquals(0)

    @Before
    fun readPages() = readAllPlantPages()

    @Test
    fun listMarksTheActivePlantAndOpensGuides() {
        list()

        compose.onNodeWithText(if (hasStagedGuide) "29 gatunków" else "28 gatunków").assertIsDisplayed()
        compose.onAllNodesWithText("Aktywna").assertCountEquals(1)
        compose.onNodeWithText("Monstera").performClick()
        if (hasStagedGuide) compose.onNodeWithText(cannabis.name).performClick()

        val staged = if (hasStagedGuide) listOf("detail ${cannabis.id}") else emptyList()
        assertEquals(listOf("detail monstera") + staged, events)
    }

    @Test
    fun aStageChipSendsThatStageToTheMeter() {
        assumeStagedGuide()
        list(activeId = cannabis.id, stageId = "clone")

        compose.onNodeWithText("Siewka · 100–250").performClick()

        assertEquals(listOf("meter ${cannabis.id} seedling"), events)
    }

    @Test
    fun searchNarrowsTheListAndCanBeCleared() {
        list()

        compose.onNode(hasSetTextAction()).performTextInput("monstera deli")
        compose.onNodeWithText("Monstera").assertIsDisplayed()
        absent("Sansewieria")
        compose.onNodeWithContentDescription("Wyczyść").performClick()

        compose.onNodeWithText("Sansewieria").assertIsDisplayed()
    }

    @Test
    fun searchWithoutMatchesSaysSo() {
        list()

        compose.onNode(hasSetTextAction()).performTextInput("zzzz")

        compose.onNodeWithText("Brak wyników").assertIsDisplayed()
        absent("Monstera")
    }

    @Test
    fun anEmptySearchCanBeClearedTogetherWithTheFilters() {
        list()
        compose.onNodeWithText("Mało światła").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("zzzz")

        compose.onNodeWithText("Wyczyść wyszukiwanie").performClick()

        absent("zzzz")
        compose.onNodeWithText("✓ Każde światło").assertIsDisplayed()
        compose.onNodeWithText("Monstera").assertIsDisplayed()
    }

    @Test
    fun categoryChipFiltersAndTogglesOff() {
        list()

        compose.onNodeWithText("Mało światła").performClick()
        absent("Monstera")
        compose.onNodeWithText("✓ Mało światła").performClick()
        compose.onNodeWithText("Monstera").assertIsDisplayed()

        compose.onNodeWithText("Średnie światło").performClick()
        compose.onNodeWithText("Każde światło").performClick()
        compose.onNodeWithText(PLANTS.first().name).assertIsDisplayed()
    }

    @Test
    fun detailShowsTheRequirementsOfAPlant() {
        detail(monstera)

        compose.onNodeWithText("Wymagania świetlne").assertIsDisplayed()
        compose.onNodeWithText("70–150").assertIsDisplayed()
        compose.onNodeWithText("Skala 0–650 µmol/m²/s").assertIsDisplayed()
        compose.onNodeWithText("Poradnik pielęgnacji").assertIsDisplayed()
        compose.onNodeWithText("Mierz światło dla tej rośliny").performClick()
        compose.onNodeWithContentDescription("Wstecz").performClick()

        assertEquals(listOf("apply monstera null", "back"), events)
    }

    @Test
    fun aPlantPageShowsItsSourcesAndOpensThem() {
        val opened = mutableListOf<String>()
        val handler = object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides handler) {
                PpfdMeterTheme(ThemeMode.LIGHT) { PlantDetailScreen(monstera, null, {}, { _, _ -> }) }
            }
        }

        absent("Szacunek przeliczony ze źródła")
        compose.onNodeWithText("Skąd te liczby").performClick()
        compose.onAllNodesWithText("Szacunek przeliczony ze źródła").assertCountEquals(2)
        compose.onAllNodesWithText("Źródło: extension.missouri.edu").onFirst().performClick()
        compose.onNodeWithText("Koty: trująca").assertIsDisplayed()
        compose.onNodeWithText("Psy: trująca").assertIsDisplayed()

        assertEquals(listOf(monstera.light.min.url), opened)
    }

    @Test
    fun aPlantWithoutSourcesSaysSo() {
        detail(findPlantById("zamiokulkas")!!)
        compose.onNodeWithText("Skąd te liczby").performClick()

        compose.onAllNodesWithText("Bez źródła: nie znaleźliśmy potwierdzenia tej liczby").assertCountEquals(2)
        compose.onNodeWithText("Koty: brak danych").assertIsDisplayed()
        compose.onNodeWithText("Psy: brak danych").assertIsDisplayed()
    }

    @Test
    fun theAloePageTellsAloeFromHaworthia() {
        detail(findPlantById("aloes")!!)

        compose.onNodeWithText("Aloes jest trujący dla kotów i psów, haworsja nie (ocena z osobnej strony ASPCA „Haworthia”).").assertIsDisplayed()
    }

    @Test
    fun detailStartsAtVegetationAndFollowsTheChosenStage() {
        assumeStagedGuide()
        detail(cannabis)

        compose.onNodeWithText("Mierz dla fazy: Wegetacja").assertIsDisplayed()
        compose.onNodeWithText("Porównanie wszystkich faz (bez CO₂)").assertIsDisplayed()
        // The picker chip has the name as text, the comparison table row describes itself.
        compose.onAllNodesWithText("Klon").onFirst().performClick()
        compose.onNodeWithText("Mierz dla fazy: Klon").assertIsDisplayed()

        compose.onNodeWithContentDescription("Mateczna, PPFD", substring = true).performClick()
        compose.onNodeWithText("Mierz dla fazy: Mateczna").performClick()

        assertEquals(listOf("apply ${cannabis.id} mother"), events)
    }

    @Test
    fun theSourcesAreFoldedSayTheirStateAndComeAfterCare() {
        detail(monstera)

        fun stateOf(title: String) = compose.onNodeWithText(title).fetchSemanticsNode()
            .config[SemanticsProperties.StateDescription]
        assertEquals("zwinięte", stateOf("Skąd te liczby"))
        assertEquals("zwinięte", stateOf("Skąd te porady"))
        absent("Źródło: hort.purdue.edu")
        val top = { title: String -> compose.onNodeWithText(title).fetchSemanticsNode().positionInRoot.y }
        listOf("Wymagania świetlne", "Czy jest trująca dla zwierząt", "Poradnik pielęgnacji", "Skąd te liczby")
            .map(top).zipWithNext().forEach { (above, below) -> assertTrue(above < below) }

        compose.onNodeWithText("Skąd te porady").performClick()

        assertEquals("rozwinięte", stateOf("Skąd te porady"))
        compose.onNodeWithText("Źródło: hort.purdue.edu").assertIsDisplayed()
        compose.onNodeWithText("Skąd te porady").performClick()
        absent("Źródło: hort.purdue.edu")
    }

    @Test
    fun searchFindsASynonym() {
        list()

        compose.onNode(hasSetTextAction()).performTextInput("drzewko szczęścia")

        compose.onNodeWithText("Grubosz jajowaty").assertIsDisplayed()
        absent("Monstera")
    }

    @Test
    fun thePickerFindsASynonym() {
        compose.setContent {
            PpfdMeterTheme(ThemeMode.LIGHT) {
                PlantPickerScreen(
                    "monstera", emptyList(), 0L, LightMode.WINDOW, WINDOW_LIGHT, emptyList(),
                    {}, {}, {}, {},
                )
            }
        }

        compose.onNode(hasSetTextAction()).performTextInput("woskownica")

        compose.onNodeWithText("Hoja różowa").assertIsDisplayed()
        absent("Monstera")
    }
}
