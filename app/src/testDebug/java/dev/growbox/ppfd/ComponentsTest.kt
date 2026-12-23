package dev.growbox.ppfd

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.model.LAMP_LIGHTS
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.model.LightVerdict
import dev.growbox.ppfd.ui.components.LampChips
import dev.growbox.ppfd.ui.components.LightModeSelector
import dev.growbox.ppfd.ui.components.MiniRangeBar
import dev.growbox.ppfd.ui.components.PpfdArcGauge
import dev.growbox.ppfd.ui.theme.PpfdMeterTheme
import dev.growbox.ppfd.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TALL_SCREEN)
class ComponentsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun pixels(tag: String, color: Color) =
        compose.onNodeWithTag(tag).pixelsOf(compose.activity, color)

    // Light theme colours the gauge uses.
    private val optimalText = Color(0xFF156532)
    private val dangerText = Color(0xFFB42318)
    private val optimalArc = Color(0xFF2B8A4E)

    private fun gauge(
        ppfd: Double?,
        verdict: LightVerdict,
        min: Int = 150,
        max: Int = 300,
        saturated: Boolean = false,
        hasSensor: Boolean = true,
    ) = compose.setContent {
        PpfdMeterTheme(ThemeMode.LIGHT) {
            PpfdArcGauge(
                ppfd = ppfd,
                minPpfd = min,
                maxPpfd = max,
                hasSensor = hasSensor,
                verdict = verdict,
                saturated = saturated,
                modifier = Modifier.width(360.dp).testTag("gauge"),
            )
        }
    }

    @Test
    fun gaugeShowsTheRoundedReadingVerdictAndScale() {
        gauge(ppfd = 200.6, verdict = LightVerdict.OPTIMAL)

        compose.onNodeWithText("201").assertIsDisplayed()
        compose.onNodeWithText("W sam raz").assertIsDisplayed()
        compose.onNodeWithText("Zakres optymalny: 150–300").assertIsDisplayed()
        compose.onNodeWithText("500+").assertIsDisplayed()
        assertTrue(pixels("gauge", optimalArc) > 0)
        assertTrue(pixels("gauge", optimalText) > 0)
    }

    @Test
    fun gaugeMarksATooBrightReadingInTheDangerColour() {
        gauge(ppfd = 900.0, verdict = LightVerdict.TOO_BRIGHT)

        compose.onNodeWithText("Za jasno").assertIsDisplayed()
        assertTrue(pixels("gauge", dangerText) > 0)
    }

    @Test
    fun gaugeDrawsNoMarkerWithoutAReading() {
        gauge(ppfd = null, verdict = LightVerdict.TOO_DARK)

        compose.onNodeWithText("--").assertIsDisplayed()
        compose.onNodeWithText("Czekam na odczyt").assertIsDisplayed()
        assertEquals(0, pixels("gauge", dangerText))
    }

    @Test
    fun gaugeWithoutASensorIgnoresTheNumber() {
        gauge(ppfd = 200.0, verdict = LightVerdict.OPTIMAL, hasSensor = false)

        compose.onNodeWithText("--").assertIsDisplayed()
        compose.onNodeWithText("Brak czujnika światła").assertIsDisplayed()
    }

    @Test
    fun gaugeGivesNoVerdictWhenSaturated() {
        gauge(ppfd = 200.0, verdict = LightVerdict.OPTIMAL, saturated = true)

        compose.onNodeWithText("Czujnik na maksimum").assertIsDisplayed()
        compose.onAllNodesWithText("W sam raz").assertCountEquals(0)
    }

    @Test
    fun gaugeNamesASingleOptimalValue() {
        gauge(ppfd = 200.0, verdict = LightVerdict.OPTIMAL, min = 300, max = 300)

        compose.onNodeWithText("Optymalnie: 300").assertIsDisplayed()
    }

    @Test
    fun rangeBarPaintsAWiderRangeWider() {
        compose.setContent {
            PpfdMeterTheme(ThemeMode.LIGHT) {
                androidx.compose.foundation.layout.Column {
                    MiniRangeBar(100, 200, Modifier.width(200.dp).testTag("narrow"))
                    MiniRangeBar(100, 900, Modifier.width(200.dp).testTag("wide"))
                }
            }
        }

        val narrow = pixels("narrow", optimalArc)
        val wide = pixels("wide", optimalArc)
        assertTrue("narrow=$narrow wide=$wide", narrow > 0 && wide > narrow * 3)
    }

    @Test
    fun lightModeSelectorMarksAndReportsTheChoice() {
        val chosen = mutableListOf<LightMode>()
        compose.setContent {
            PpfdMeterTheme(ThemeMode.LIGHT) { LightModeSelector(LightMode.WINDOW) { chosen += it } }
        }

        compose.onNodeWithText("Okno").assertIsSelected()
        compose.onNodeWithText("Lampa").assertIsNotSelected().performClick()

        assertEquals(listOf(LightMode.LAMP), chosen)
    }

    @Test
    fun lampChipsMarkAndReportTheLamp() {
        val chosen = mutableListOf<String>()
        compose.setContent {
            PpfdMeterTheme(ThemeMode.DARK) { LampChips(LAMP_LIGHTS, "hps") { chosen += it } }
        }

        compose.onNodeWithText("Sodowa (HPS)").assertIsSelected()
        compose.onNodeWithText("Świetlówka").assertIsNotSelected().performClick()

        assertEquals(listOf("fluorescent"), chosen)
    }
}
