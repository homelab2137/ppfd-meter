package dev.growbox.ppfd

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
import dev.growbox.ppfd.ui.theme.PpfdMeterTheme
import dev.growbox.ppfd.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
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
    private val cannabis = PLANTS.first { it.hasStages }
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

    @Test
    fun listMarksTheActivePlantAndOpensGuides() {
        list()

        compose.onNodeWithText("${PLANTS.size} gatunków").assertIsDisplayed()
        compose.onAllNodesWithText("Aktywna").assertCountEquals(1)
        compose.onNodeWithText("Monstera").performClick()
        compose.onNodeWithText(cannabis.name).performClick()

        assertEquals(listOf("detail monstera", "detail ${cannabis.id}"), events)
    }

    @Test
    fun aStageChipSendsThatStageToTheMeter() {
        list(activeId = cannabis.id, stageId = "clone")

        compose.onNodeWithText("Siewka · 100–300").performClick()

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
    fun categoryChipFiltersAndTogglesOff() {
        list()

        compose.onNodeWithText("Mało światła").performClick()
        absent("Monstera")
        compose.onNodeWithText("✓ Mało światła").performClick()
        compose.onNodeWithText("Monstera").assertIsDisplayed()

        compose.onNodeWithText("Doniczkowe").performClick()
        compose.onNodeWithText("Wszystkie").performClick()
        compose.onNodeWithText(cannabis.name).assertIsDisplayed()
    }

    @Test
    fun detailShowsTheRequirementsOfAPlant() {
        detail(monstera)

        compose.onNodeWithText("Wymagania świetlne").assertIsDisplayed()
        compose.onNodeWithText("150–300").assertIsDisplayed()
        compose.onNodeWithText("Skala 0–650 µmol/m²/s").assertIsDisplayed()
        compose.onNodeWithText("Poradnik pielęgnacji").assertIsDisplayed()
        compose.onNodeWithText("Mierz światło dla tej rośliny").performClick()
        compose.onNodeWithContentDescription("Wstecz").performClick()

        assertEquals(listOf("apply monstera null", "back"), events)
    }

    @Test
    fun detailStartsAtVegetationAndFollowsTheChosenStage() {
        detail(cannabis)

        compose.onNodeWithText("Mierz dla fazy: Wegetacja").assertIsDisplayed()
        compose.onNodeWithText("Porównanie wszystkich faz (bez CO₂)").assertIsDisplayed()
        // The picker chip comes first, the comparison table row second.
        compose.onAllNodesWithText("Klon").onFirst().performClick()
        compose.onNodeWithText("Mierz dla fazy: Klon").assertIsDisplayed()

        compose.onAllNodesWithText("Mateczna")[1].performClick()
        compose.onNodeWithText("Mierz dla fazy: Mateczna").performClick()

        assertEquals(listOf("apply ${cannabis.id} mother"), events)
    }
}
