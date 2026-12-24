package dev.growbox.ppfd

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import dev.growbox.ppfd.model.LAMP_LIGHTS
import dev.growbox.ppfd.model.LightMode
import dev.growbox.ppfd.ui.components.LampChips
import dev.growbox.ppfd.ui.components.LightModeSelector
import dev.growbox.ppfd.ui.components.LightScale
import dev.growbox.ppfd.ui.components.MiniRangeBar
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

    // Light theme colour of the plant's range.
    private val optimalArc = Color(0xFF2B8A4E)

    @Test
    fun theScaleDrawsItsThreePartsAndSaysWhatItShows() {
        compose.setContent {
            PpfdMeterTheme(ThemeMode.LIGHT) { LightScale(0f, Modifier.width(300.dp).testTag("scale")) }
        }

        compose.onNodeWithContentDescription("Skala: ciemno, w sam raz, jasno. Znacznik: ciemno.").assertIsDisplayed()
        assertTrue(pixels("scale", optimalArc) > 0)
    }

    @Test
    @Config(qualifiers = TALL_SCREEN, fontScale = 2f)
    fun theScaleKeepsEveryWordAtALargeFont() {
        compose.setContent {
            PpfdMeterTheme(ThemeMode.DARK) { LightScale(1f, Modifier.width(300.dp)) }
        }

        compose.onNodeWithContentDescription("Skala: ciemno, w sam raz, jasno. Znacznik: jasno.").assertIsDisplayed()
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

        compose.onNodeWithText("✓ Okno").assertIsSelected()
        compose.onNodeWithText("Lampa").assertIsNotSelected().performClick()

        assertEquals(listOf(LightMode.LAMP), chosen)
    }

    @Test
    fun lampChipsMarkAndReportTheLamp() {
        val chosen = mutableListOf<String>()
        compose.setContent {
            PpfdMeterTheme(ThemeMode.DARK) { LampChips(LAMP_LIGHTS, "hps") { chosen += it } }
        }

        compose.onNodeWithText("✓ Sodowa (HPS)").assertIsSelected()
        compose.onNodeWithText("Świetlówka").assertIsNotSelected().performClick()

        assertEquals(listOf("fluorescent"), chosen)
    }
}
