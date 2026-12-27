package dev.growbox.ppfd

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import dev.growbox.ppfd.model.Calibration
import dev.growbox.ppfd.model.CalibrationCheck
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.LightSettings
import dev.growbox.ppfd.ui.screens.PRIVACY_POLICY_URL
import dev.growbox.ppfd.ui.screens.SettingsScreen
import dev.growbox.ppfd.ui.theme.PpfdMeterTheme
import dev.growbox.ppfd.ui.theme.ThemeMode
import java.util.Calendar
import java.util.GregorianCalendar
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = TALL_SCREEN)
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private val ready = CalibrationCheck.Ready(referencePpfd = 200.0, lux = 10_000f, factor = 0.02)
    private val savedAt = GregorianCalendar(2026, Calendar.MARCH, 5, 12, 0).timeInMillis

    private fun show(
        light: LightSettings = LightSettings(),
        calibration: Calibration = Calibration.None,
        lux: Float? = 10_000f,
        hasSensor: Boolean = true,
        hours: Int = 12,
        check: CalibrationCheck = ready,
        advanced: Boolean = true,
    ) = compose.setContent {
        PpfdMeterTheme(ThemeMode.LIGHT) {
            SettingsScreen(
                themeMode = ThemeMode.SYSTEM,
                light = light,
                calibration = calibration,
                hours = hours,
                autoHours = true,
                lux = lux,
                hasSensor = hasSensor,
                advancedOpen = advanced,
                onToggleAdvanced = { events += "advanced" },
                onSelectTheme = { events += "theme ${it.key}" },
                onSelectMode = { events += "mode ${it.key}" },
                onSelectLamp = { events += "lamp $it" },
                onSetWindowCalibrated = { events += "windowCalibrated $it" },
                onMoveCalibrationToWindow = { events += "move" },
                onChangeHours = { events += "hours $it" },
                onUseAutoHours = { events += "auto" },
                onCheckCalibration = { events += "check $it"; check },
                onSaveCalibration = { events += "save $it" },
                onResetCalibration = { events += "reset" },
                onShowMessage = { events += "message $it" },
            )
        }
    }

    private fun text(value: String) = compose.onNodeWithText(value, substring = true)

    private fun absent(value: String) =
        compose.onAllNodesWithText(value, substring = true).assertCountEquals(0)

    /** The selectable row of a light source. */
    private fun radio(label: String) = compose.onNode(isSelectable() and hasText(label))

    private fun calibrate(reference: String) {
        compose.onNodeWithText("Wzorzec PPFD").performTextInput(reference)
        compose.onNodeWithText("Kalibruj").performClick()
    }

    @Test
    fun savingOverACalibrationSaysWhichOneIsReplaced() {
        show(calibration = Calibration.Valid(0.018f, savedAt, LightMode.LAMP))

        calibrate("200")

        text("Zapisać kalibrację?").assertIsDisplayed()
        text("Zastąpi obecną kalibrację (dla: Lampa).").assertIsDisplayed()
        text("Będzie działać tylko dla: Okno.").assertIsDisplayed()
        compose.onNodeWithText("Zapisz").performClick()

        assertEquals(listOf("check 200.0", "save 0.02", "message Zapisano kalibrację"), events)
        absent("Zapisać kalibrację?")
    }

    @Test
    fun firstCalibrationHasNoReplacementNoteAndCanBeCancelled() {
        show()

        calibrate("200,5")

        text("Miernik: 200 PPFD").assertIsDisplayed()
        absent("Zastąpi")
        compose.onNodeWithText("Anuluj").performClick()

        assertEquals(listOf("check 200.5"), events)
        absent("Zapisać kalibrację?")
    }

    @Test
    fun rejectedCalibrationShowsTheReason() {
        show(check = CalibrationCheck.Rejected("Za ciemno"))

        calibrate("abc")

        assertEquals(listOf("check null", "message Za ciemno"), events)
        absent("Zapisać kalibrację?")
    }

    @Test
    fun removingACalibrationAsksFirst() {
        show(calibration = Calibration.Valid(0.02f, savedAt, LightMode.WINDOW))

        text("Zapisany współczynnik: 0,0200 PPFD/lx. Data: 05.03.2026.").assertIsDisplayed()
        text("Działa tylko dla: Okno.").assertIsDisplayed()
        compose.onNodeWithText("Usuń kalibrację").performClick()
        compose.onNodeWithText("Anuluj").performClick()
        assertEquals(emptyList<String>(), events)

        compose.onNodeWithText("Usuń kalibrację").performClick()
        text("Zapisany współczynnik zostanie usunięty.").assertIsDisplayed()
        compose.onNodeWithText("Usuń").performClick()

        assertEquals(listOf("reset", "message Usunięto kalibrację"), events)
    }

    @Test
    fun oldCalibrationCanBeMovedToTheWindow() {
        show(calibration = Calibration.Valid(0.02f, null, null))

        text("Data: nieznana.").assertIsDisplayed()
        text("Ze starszej wersji").assertIsDisplayed()
        compose.onNodeWithText("To kalibracja z okna").performClick()

        assertEquals(listOf("move", "message Kalibracja przypisana do okna"), events)
    }

    @Test
    fun invalidCalibrationIsExplainedAndRemovable() {
        show(calibration = Calibration.Invalid)

        text("Zapisana kalibracja jest błędna i nie jest używana.").assertIsDisplayed()
        text("Usuń kalibrację").assertIsDisplayed()
    }

    @Test
    fun windowOffersItsOwnCalibrationNextToDaylight() {
        show(
            light = LightSettings(mode = LightMode.WINDOW, windowCalibrated = true),
            calibration = Calibration.Valid(0.02f, savedAt, LightMode.WINDOW),
        )

        compose.onNodeWithText("200 PPFD").assertIsDisplayed()
        absent("DLI")
        absent("Sodowa")
        compose.onNodeWithText("Światło dzienne").performClick()
        radio("Własna kalibracja").assertIsSelected()
        compose.onNodeWithText("Własna kalibracja", substring = true).performClick()

        assertEquals(listOf("windowCalibrated false", "windowCalibrated true"), events)
    }

    @Test
    fun lampListShowsFactorsAndTheDailyTotal() {
        show(
            light = LightSettings(mode = LightMode.LAMP, lampId = "custom"),
            calibration = Calibration.Valid(0.02f, savedAt, LightMode.LAMP),
        )

        text("200 PPFD · DLI 8,6").assertIsDisplayed()
        text("0,0122").assertIsDisplayed()
        compose.onNodeWithText("0,0200").assertIsDisplayed()
        radio("Własna kalibracja").assertIsSelected()
        compose.onNodeWithText("Sodowa (HPS)").performClick()
        compose.onNodeWithText("Okno").performClick()

        assertEquals(listOf("lamp hps", "mode window"), events)
    }

    @Test
    fun themeAndHoursControlsReportTheChoice() {
        show()

        compose.onNodeWithText("Ciemny").performClick()
        compose.onNodeWithText("Zmień godziny").performClick()
        compose.onNodeWithText("18 h").performClick()
        compose.onNodeWithText("+").performClick()
        compose.onNodeWithText("−").performClick()
        compose.onNodeWithText("✓ Auto").performClick()

        assertEquals(listOf("theme dark", "hours 18", "hours 13", "hours 11", "auto"), events)
    }

    @Test
    fun hourButtonsStopAtTheLimits() {
        show(hours = 24)
        compose.onNodeWithText("Zmień godziny").performClick()

        compose.onNodeWithText("+").assertIsNotEnabled()
    }

    @Test
    fun withoutASensorCalibrationIsUnavailable() {
        show(hasSensor = false, lux = null)

        text("brak czujnika").assertIsDisplayed()
        text("Ten telefon nie ma czujnika światła").assertIsDisplayed()
        compose.onNodeWithText("Kalibruj").assertIsNotEnabled()
        compose.onNodeWithText("Wzorzec PPFD").assertIsNotEnabled()
    }

    @Test
    fun withoutAReadingNothingIsConverted() {
        show(lux = null)

        text("-- lx").assertIsDisplayed()
        compose.onNodeWithText("--").assertIsDisplayed()
        text("Brak kalibracji.").assertIsDisplayed()
    }

    @Test
    fun calibrationAndFactorsStayCollapsedUntilAskedFor() {
        show(advanced = false)

        text("Dopasowane do rośliny: 12 h na dobę.").assertIsDisplayed()
        text("Wynik to szacunek").assertIsDisplayed()
        absent("Kalibruj")
        absent("0,0185")
        text("Zaawansowane").performClick()

        assertEquals(listOf("advanced"), events)
    }

    private fun showWithUriHandler(handler: UriHandler) = compose.setContent {
        CompositionLocalProvider(LocalUriHandler provides handler) {
            PpfdMeterTheme(ThemeMode.LIGHT) {
                SettingsScreen(
                    themeMode = ThemeMode.SYSTEM,
                    light = LightSettings(),
                    calibration = Calibration.None,
                    hours = 12,
                    autoHours = true,
                    lux = 10_000f,
                    hasSensor = true,
                    advancedOpen = false,
                    onToggleAdvanced = {},
                    onSelectTheme = {},
                    onSelectMode = {},
                    onSelectLamp = {},
                    onSetWindowCalibrated = {},
                    onMoveCalibrationToWindow = {},
                    onChangeHours = {},
                    onUseAutoHours = {},
                    onCheckCalibration = { ready },
                    onSaveCalibration = {},
                    onResetCalibration = {},
                    onShowMessage = {},
                )
            }
        }
    }

    @Test
    fun thePrivacyPolicyOpensInTheBrowser() {
        val opened = mutableListOf<String>()
        showWithUriHandler(object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        })

        text("Polityka prywatności").performClick()

        assertEquals(listOf("https://dunaj-sobera.com/swiatlo-roslin/prywatnosc"), opened)
        assertEquals(PRIVACY_POLICY_URL, opened.single())
    }

    @Test
    fun withoutABrowserThePrivacyPolicyDoesNotCrash() {
        showWithUriHandler(object : UriHandler {
            override fun openUri(uri: String) {
                throw IllegalStateException("no browser")
            }
        })

        text("Polityka prywatności").performClick()

        text("Ustawienia").assertIsDisplayed()
        text("Polityka prywatności").assertIsDisplayed()
    }
}
