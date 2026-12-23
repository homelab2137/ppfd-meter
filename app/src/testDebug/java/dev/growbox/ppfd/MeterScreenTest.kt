package dev.growbox.ppfd

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.growbox.ppfd.model.LAMP_LIGHTS
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.WINDOW_LIGHT
import dev.growbox.ppfd.ui.screens.MeterScreen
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

    private val monstera = findPlantById("monstera")!!
    private val cannabis = PLANTS.first { it.hasStages }

    @Composable
    private fun Meter(
        plant: Plant,
        mode: LightMode,
        lux: Float?,
        hours: Int,
        autoHours: Boolean,
        hasSensor: Boolean,
        saturated: Boolean,
        calibrationInvalid: Boolean,
        isFrozen: Boolean,
        stageId: String?,
    ) {
        MeterScreen(
            plant = plant,
            target = plant.resolveTarget(stageId),
            hasSensor = hasSensor,
            lux = lux,
            saturated = saturated,
            calibrationInvalid = calibrationInvalid,
            mode = mode,
            lightSource = if (mode == LightMode.LAMP) LAMP_LIGHTS.first() else WINDOW_LIGHT,
            lamps = LAMP_LIGHTS,
            hours = hours,
            autoHours = autoHours,
            isFrozen = isFrozen,
            onToggleFreeze = { events += "freeze" },
            onSelectStage = { events += "stage ${it.id}" },
            onSelectHours = { events += "hours $it" },
            onUseAutoHours = { events += "auto" },
            onSelectMode = { events += "mode ${it.key}" },
            onSelectLamp = { events += "lamp $it" },
            onOpenPlantPicker = { events += "picker" },
            onOpenPlantDetail = { events += "detail" },
            onOpenSettings = { events += "settings" },
        )
    }

    private fun show(
        plant: Plant = monstera,
        mode: LightMode = LightMode.WINDOW,
        lux: Float? = 10_000f,
        hours: Int = 12,
        autoHours: Boolean = true,
        hasSensor: Boolean = true,
        saturated: Boolean = false,
        calibrationInvalid: Boolean = false,
        isFrozen: Boolean = false,
        stageId: String? = null,
    ) = compose.setContent {
        PpfdMeterTheme(ThemeMode.LIGHT) {
            Meter(plant, mode, lux, hours, autoHours, hasSensor, saturated, calibrationInvalid, isFrozen, stageId)
        }
    }

    private fun text(value: String) = compose.onNodeWithText(value, substring = true)

    private fun absent(value: String) =
        compose.onAllNodesWithText(value, substring = true).assertCountEquals(0)

    @Test
    fun windowJudgesTheMomentAndShowsNoDailyTotal() {
        show(mode = LightMode.WINDOW)

        compose.onNodeWithText("185").assertIsDisplayed()
        text("W sam raz").assertIsDisplayed()
        text("Zakres optymalny: 150–300").assertIsDisplayed()
        text("Ocena dotyczy światła w tej chwili").assertIsDisplayed()
        text("Pomiar na żywo").assertIsDisplayed()
        text("Światło dzienne · 10000 lx").assertIsDisplayed()
        text("czujnikiem do okna").assertIsDisplayed()
        absent("DLI")
        absent("Fotoperiod")
        absent("Biała LED")
    }

    @Test
    fun lampShowsDailyTotalItsTargetAndThePhotoperiod() {
        show(mode = LightMode.LAMP)

        compose.onNodeWithText("150").assertIsDisplayed()
        text("DLI (12 h)").assertIsDisplayed()
        compose.onNodeWithText("6.5").assertIsDisplayed()
        text("cel 6–13 mol").assertIsDisplayed()
        text("Fotoperiod").assertIsDisplayed()
        compose.onNodeWithText("auto").assertIsDisplayed()
        compose.onNodeWithText("Biała LED").assertIsSelected()
        text("czujnikiem do lampy").assertIsDisplayed()
        absent("Ocena dotyczy światła w tej chwili")
        absent("Za mało godzin")
    }

    @Test
    fun tooFewLampHoursAreWarnedAbout() {
        show(mode = LightMode.LAMP, hours = 4, autoHours = false)

        text("Za mało godzin świecenia dla tej rośliny. Wydłuż czas.").assertIsDisplayed()
        compose.onNodeWithText("ręcznie").assertIsDisplayed()
    }

    @Test
    fun windowNeverWarnsAboutHours() {
        show(mode = LightMode.WINDOW, hours = 4, autoHours = false)

        absent("Za mało godzin")
    }

    @Test
    fun hoursPickerSelectsAPresetAndCloses() {
        show(mode = LightMode.LAMP)

        compose.onNodeWithText("Fotoperiod").performClick()
        text("Godziny świecenia lampy").assertIsDisplayed()
        compose.onNodeWithText("16 h").performClick()

        assertEquals(listOf("hours 16"), events)
        absent("Godziny świecenia lampy")
    }

    @Test
    fun hoursPickerReturnsToAutomatic() {
        show(mode = LightMode.LAMP, autoHours = false)

        compose.onNodeWithText("Fotoperiod").performClick()
        compose.onNodeWithText("Auto").performClick()

        assertEquals(listOf("auto"), events)
        absent("Godziny świecenia lampy")
    }

    @Test
    fun saturatedSensorGivesNoVerdict() {
        show(mode = LightMode.LAMP, saturated = true)

        text("Czujnik na maksimum").assertIsDisplayed()
        text("Czujnik jest na maksimum. Prawdziwa wartość może być dużo wyższa.").assertIsDisplayed()
        absent("W sam raz")
    }

    @Test
    fun phoneWithoutSensorSaysSoAndOffersNoFreeze() {
        show(mode = LightMode.LAMP, hasSensor = false, lux = null)

        compose.onAllNodesWithText("Brak czujnika światła").assertCountEquals(2)
        text("brak czujnika").assertIsDisplayed()
        compose.onAllNodesWithText("--").assertCountEquals(2)
        absent("Zatrzymaj")
    }

    @Test
    fun beforeTheFirstReadingItWaits() {
        show(lux = null)

        compose.onAllNodesWithText("Czekam na odczyt").assertCountEquals(2)
        compose.onNodeWithText("--").assertIsDisplayed()
        text("-- lx").assertIsDisplayed()
        absent("Zatrzymaj")
    }

    @Test
    fun freezeButtonFollowsTheState() {
        show(isFrozen = true)

        text("Odczyt wstrzymany").assertIsDisplayed()
        compose.onNodeWithText("Wznów").performClick()

        assertEquals(listOf("freeze"), events)
    }

    @Test
    fun invalidCalibrationWarningLeadsToSettings() {
        show(calibrationInvalid = true)

        text("Zapisana kalibracja jest błędna").performClick()

        assertEquals(listOf("settings"), events)
    }

    @Test
    fun controlsReportWhatWasTapped() {
        show(mode = LightMode.LAMP)

        compose.onNodeWithText("Zatrzymaj").performClick()
        compose.onNodeWithText("Okno").performClick()
        compose.onNodeWithText("Sodowa (HPS)").performClick()
        compose.onNodeWithText("Zmień").performClick()
        compose.onNodeWithContentDescription("Ustawienia").performClick()
        compose.onNodeWithText("Pełny poradnik pielęgnacji").performClick()

        assertEquals(listOf("freeze", "mode window", "lamp hps", "picker", "settings", "detail"), events)
    }

    @Test
    fun cannabisShowsItsStageAndLetsItBeChanged() {
        show(plant = cannabis, stageId = "seedling", mode = LightMode.LAMP, hours = 18)

        text("Konopie · Siewka / kiełkowanie").assertIsDisplayed()
        text("Faza wzrostu (bez suplementacji CO₂)").assertIsDisplayed()
        text("Wskazówki · Siewka").assertIsDisplayed()
        text("Autoflower (odmiany automatyczne)").assertIsDisplayed()
        text("Pełny poradnik faz i pielęgnacji").assertIsDisplayed()
        compose.onNodeWithText("Klon").performClick()

        assertEquals(listOf("stage clone"), events)
    }
}
