package dev.growbox.ppfd

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.model.LAMP_LIGHTS
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.Measurement
import dev.growbox.ppfd.model.WINDOW_LIGHT
import dev.growbox.ppfd.ui.screens.MeterActions
import dev.growbox.ppfd.ui.screens.MeterScreen
import dev.growbox.ppfd.ui.screens.MeterState
import dev.growbox.ppfd.ui.theme.PpfdMeterTheme
import dev.growbox.ppfd.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = TALL_SCREEN)
class MeterScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun state(
        plantId: String = "monstera",
        stageId: String = "vegetative",
        hasSensor: Boolean = true,
        measurement: Measurement = Measurement.Idle,
        longWait: Boolean = false,
        canShowNow: Boolean = true,
        calibrationInvalid: Boolean = false,
        mode: LightMode = LightMode.WINDOW,
        hours: Int = 12,
        autoHours: Boolean = true,
        showInstructions: Boolean = false,
        detailsOpen: Boolean = false,
    ): MeterState {
        val plant = findPlantById(plantId)!!
        return MeterState(
            plant = plant,
            target = plant.resolveTarget(stageId),
            hasSensor = hasSensor,
            measurement = measurement,
            longWait = longWait,
            canShowNow = canShowNow,
            calibrationInvalid = calibrationInvalid,
            mode = mode,
            lightSource = if (mode == LightMode.LAMP) LAMP_LIGHTS.first() else WINDOW_LIGHT,
            lamps = LAMP_LIGHTS,
            hours = hours,
            autoHours = autoHours,
            showInstructions = showInstructions,
            detailsOpen = detailsOpen,
        )
    }

    private fun show(state: MeterState, theme: ThemeMode = ThemeMode.LIGHT) = compose.setContent {
        PpfdMeterTheme(theme) {
            MeterScreen(
                state = state,
                actions = MeterActions(
                    onMeasure = { events += "measure" },
                    onCancel = { events += "cancel" },
                    onShowNow = { events += "now" },
                    onShowInstructions = { events += "help" },
                    onToggleDetails = { events += "details" },
                    onSelectStage = { events += "stage ${it.id}" },
                    onSelectHours = { events += "hours $it" },
                    onUseAutoHours = { events += "auto" },
                    onSelectMode = { events += "mode ${it.key}" },
                    onSelectLamp = { events += "lamp $it" },
                    onChangePlant = { events += "change" },
                    onNextPlant = { events += "next" },
                    onOpenPlantDetail = { events += "detail" },
                    onOpenPlants = { events += "plants" },
                    onOpenCalibration = { events += "calibration" },
                ),
            )
        }
    }

    private fun held(lux: Float, saturated: Boolean = false, early: Boolean = false) =
        Measurement.Held(lux, saturated, early, 0)

    private fun text(value: String) = compose.onNodeWithText(value, substring = true)

    private fun absent(value: String) =
        compose.onAllNodesWithText(value, substring = true).assertCountEquals(0)

    private fun tap(value: String) = compose.onNodeWithText(value).performClick()

    @Test
    fun firstTimeInstructionsForAWindow() {
        show(state(showInstructions = true))

        text("Skąd pada światło?").assertIsDisplayed()
        text("Połóż telefon przy liściu, ekranem w stronę okna.").assertIsDisplayed()
        text("Nie zasłaniaj górnej części ekranu.").assertIsDisplayed()
        text("Dotknij „Mierz” i nie ruszaj telefonu.").assertIsDisplayed()
        text("Wybrana roślina").assertIsDisplayed()
        absent("Jak mierzyć")
        tap("Lampa")
        tap("Mierz")
        tap("Zmień")

        assertEquals(listOf("mode lamp", "measure", "change"), events)
    }

    @Test
    fun instructionsForALampOfferLampTypeAndHours() {
        show(state(showInstructions = true, mode = LightMode.LAMP))

        text("ekranem w stronę lampy.").assertIsDisplayed()
        absent("Nie zasłaniaj")
        tap("Świetlówka")
        text("Lampa świeci 12 h na dobę").performClick()
        tap("18 h")
        tap("✓ Auto")
        compose.onNodeWithContentDescription("Godzinę więcej").performClick()
        compose.onNodeWithContentDescription("Godzinę mniej").performClick()

        assertEquals(listOf("lamp fluorescent", "hours 18", "auto", "hours 13", "hours 11"), events)
    }

    @Test
    fun readyShowsThePlantAndTheRememberedLight() {
        show(state(mode = LightMode.LAMP, autoHours = false, hours = 14), ThemeMode.DARK)

        compose.onNodeWithText("Monstera").assertIsDisplayed()
        text("Pod lampą: biała LED").assertIsDisplayed()
        text("Ustawione ręcznie").assertIsDisplayed()
        compose.onNodeWithText("Mierz").assertHeightIsAtLeast(48.dp)
        tap("Jak mierzyć")

        assertEquals(listOf("help"), events)
    }

    @Test
    fun waitingCanBeCancelled() {
        show(state(measurement = Measurement.Waiting(0)))

        text("Czekam na stabilny odczyt").assertIsDisplayed()
        text("Trzymaj telefon nieruchomo przy liściu, ekranem w stronę okna.").assertIsDisplayed()
        absent("Pokaż odczyt teraz")
        tap("Anuluj")

        assertEquals(listOf("cancel"), events)
    }

    @Test
    fun aLongWaitOffersTheCurrentReading() {
        show(state(measurement = Measurement.Waiting(0), longWait = true))

        text("Światło się zmienia.").assertIsDisplayed()
        tap("Pokaż odczyt teraz")

        assertEquals(listOf("now"), events)
    }

    @Test
    fun aLongWaitWithoutAnyReadingOffersNothing() {
        show(state(measurement = Measurement.Waiting(0), longWait = true, canShowNow = false))

        absent("Pokaż odczyt teraz")
    }

    @Test
    fun theResultIsASentenceFirstAndIsAnnounced() {
        show(state(measurement = held(1_000f)))

        // Announced once, by the pane title: no live region and no second copy on the scale.
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Teraz za ciemno dla tej rośliny"))
            .assertExists()
        compose.onNodeWithText("Teraz za ciemno dla tej rośliny")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion))
        text("Przysuń ją bliżej okna").assertIsDisplayed()
        compose.onNodeWithContentDescription("Skala: ciemno, w sam raz, jasno. Znacznik: ciemno.").assertIsDisplayed()
        text("ciemno").assertExists()
        absent("µmol")
        absent("zanim się ustalił")
        tap("Następna roślina")
        tap("Zmierz jeszcze raz")
        tap("Szczegóły: liczby")

        assertEquals(listOf("next", "measure", "details"), events)
    }

    @Test
    fun detailsForAWindowGiveNoDailyTotal() {
        show(state(measurement = held(5_000f), detailsOpen = true))

        text("93 µmol/m²/s").assertIsDisplayed()
        text("70–150").assertIsDisplayed()
        text("5000 lx").assertIsDisplayed()
        text("nie liczymy").assertIsDisplayed()
        text("Orientacyjny zakres PPFD").assertIsDisplayed()
        text("Jak dbać o tę roślinę").performClick()

        assertEquals(listOf("detail"), events)
    }

    @Test
    fun detailsForALampGiveTheDailyTotalAndTheRecalculatedRange() {
        show(state(measurement = held(10_000f), mode = LightMode.LAMP, hours = 10, detailsOpen = true))

        text("150 µmol/m²/s").assertIsDisplayed()
        text("5,4 mol, cel ").assertIsDisplayed()
        text("Zakres przeliczony na 10 h świecenia.").assertIsDisplayed()
    }

    @Test
    fun anEarlyReadingSaysSo() {
        show(state(measurement = held(10_000f, early = true)))

        text("Odczyt zatrzymany, zanim się ustalił.").assertIsDisplayed()
    }

    @Test
    fun atTheSensorMaximumTheNumbersAreOnlyALowerBound() {
        show(state(measurement = held(5_000f, saturated = true), detailsOpen = true))

        text("Nie da się ocenić: czujnik jest na maksimum").assertIsDisplayed()
        text("co najmniej 93 µmol/m²/s").assertIsDisplayed()
        text("co najmniej 5000 lx").assertIsDisplayed()
        absent("w sam raz")
    }

    @Test
    fun cannabisShowsItsStageAboveTheResult() {
        assumeStagedGuide()
        show(state(plantId = "cannabis", stageId = "seedling", measurement = held(1_000f), mode = LightMode.LAMP, hours = 18))

        text("Konopie · Siewka").assertIsDisplayed()
        text("Za ciemno dla tej rośliny").assertIsDisplayed()
        tap("Klon")

        assertEquals(listOf("stage clone"), events)
    }

    @Test
    fun aPhoneWithoutASensorCanOnlyReadTheGuide() {
        show(state(hasSensor = false, showInstructions = true))

        text("Ten telefon nie ma czujnika światła").assertIsDisplayed()
        absent("Mierz")
        tap("Otwórz opisy roślin")

        assertEquals(listOf("plants"), events)
    }

    @Test
    fun aBrokenCalibrationLeadsToSettings() {
        show(state(calibrationInvalid = true))

        text("Zapisana kalibracja jest błędna i nie jest używana.").performClick()

        assertEquals(listOf("calibration"), events)
    }
}
