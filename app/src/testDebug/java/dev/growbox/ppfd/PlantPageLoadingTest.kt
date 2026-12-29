package dev.growbox.ppfd

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import dev.growbox.ppfd.model.PlantPages
import dev.growbox.ppfd.ui.components.rememberPlantPage
import dev.growbox.ppfd.ui.screens.PlantDetailScreen
import dev.growbox.ppfd.ui.theme.PpfdMeterTheme
import dev.growbox.ppfd.ui.theme.ThemeMode
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = TALL_SCREEN)
class PlantPageLoadingTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun forget() = PlantPages.clear()

    @After
    fun forgetAgain() = PlantPages.clear()

    @Test
    fun aPageIsReadOffTheMainThreadAndKept() {
        var reader: Thread? = null
        val watched = object : ContextWrapper(context) {
            override fun getAssets(): AssetManager {
                reader = Thread.currentThread()
                return super.getAssets()
            }
        }
        assertNull(PlantPages.cached("monstera"))

        val loaded = runBlocking { PlantPages.load(watched, "monstera") }

        assertNotNull(loaded.page)
        assertNotSame(Thread.currentThread(), reader)
        reader = null
        assertSame(loaded, runBlocking { PlantPages.load(watched, "monstera") })
        assertSame(loaded, PlantPages.cached("monstera"))
        assertNull(reader)
    }

    @Test
    fun aMissingOrBrokenFileGivesNoPageAndIsNotReadAgain() {
        assertNull(PlantPages.read("missing") { null }.page)
        assertNull(PlantPages.read("broken") { "{" }.page)
        assertNull(PlantPages.read("incomplete") { "{\"id\":\"x\"}" }.page)
        assertNull(PlantPages.read("unreadable") { throw IOException() }.page)
        assertNull(PlantPages.read("broken") { error("read twice") }.page)
    }

    @Test
    fun switchingPlantsNeverShowsThePreviousPage() {
        PlantPages.get(context, "monstera")
        var id by mutableStateOf("monstera")
        compose.setContent {
            val loaded = rememberPlantPage(id)
            Text(if (loaded == null) "wait" else "page ${loaded.page?.id}")
        }
        compose.onNodeWithText("page monstera").assertExists()

        // Holding the lock keeps the next read from finishing.
        synchronized(PlantPages) {
            id = "aloes"
            compose.waitForIdle()
            compose.onNodeWithText("wait").assertExists()
            // Left again before it was read.
            id = "monstera"
            compose.waitForIdle()
            compose.onNodeWithText("page monstera").assertExists()
            id = "hoja"
            compose.waitForIdle()
            compose.onNodeWithText("wait").assertExists()
        }

        // The cache fills on the reading thread before the screen has the page, so wait for the screen.
        compose.waitUntil(60_000) { compose.onAllNodesWithText("page hoja").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("page hoja").assertExists()
        assertEquals("aloes", PlantPages.get(context, "aloes")?.id)
    }

    @Test
    fun aPlantPageKeepsItsNameAndButtonsAndHoldsTheBodyBackUntilItIsRead() {
        val monstera = findPlantById("monstera")!!
        synchronized(PlantPages) {
            compose.setContent {
                PpfdMeterTheme(themeMode = ThemeMode.LIGHT) {
                    PlantDetailScreen(monstera, null, onBack = {}, onApplyForMeter = { _, _ -> })
                }
            }
            compose.onNodeWithText("Monstera").assertIsDisplayed()
            compose.onNodeWithText("Mierz światło dla tej rośliny").assertIsDisplayed()
            compose.onNodeWithText("Wymagania świetlne").assertDoesNotExist()
        }

        compose.waitUntil(60_000) {
            compose.onAllNodesWithText("Wymagania świetlne").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Wymagania świetlne").assertIsDisplayed()
        compose.onNodeWithContentDescription("Zdjęcie: ", substring = true).assertIsDisplayed()
    }
}
