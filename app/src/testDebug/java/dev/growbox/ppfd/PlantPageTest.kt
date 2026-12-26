package dev.growbox.ppfd

import android.content.Context
import android.content.Intent
import androidx.activity.ComponentDialog
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import dev.growbox.ppfd.model.PlantPages
import dev.growbox.ppfd.ui.components.decodePhoto
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = TALL_SCREEN)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlantPageTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var scenario: ActivityScenario<MainActivity>? = null

    private val monstera = PlantPages.get(context, "monstera")!!
    private val cover = "Zdjęcie: ${monstera.photos.first().title}"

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

    private fun tap(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun openCatalogue() {
        launch()
        compose.onNodeWithText("Rośliny").performClick()
        compose.waitForIdle()
    }

    private fun openMonstera() {
        openCatalogue()
        compose.onNodeWithText("Monstera deliciosa").performClick()
        compose.waitForIdle()
    }

    private fun openCover() {
        compose.onNodeWithContentDescription(cover).performClick()
        compose.waitForIdle()
    }

    private fun count(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    @Test
    fun thePageHasEverySectionFoldedUnderAHeading() {
        openMonstera()

        val titles = listOf(
            "Zdjęcia (6)", "Jak wygląda", "Skąd pochodzi i gdzie rośnie", "Historia uprawy",
            "Ciekawostki", "Odmiany", "Źródła opisu", "Autorzy zdjęć i licencje",
        )
        titles.forEach {
            compose.onNodeWithText(it).assert(isHeading).assertHeightIsAtLeast(48.dp)
        }
        val first = monstera.sections.values.first().first().text
        assertEquals(0, count(first))
        tap("Jak wygląda")
        compose.onNodeWithText(first).performScrollTo().assertIsDisplayed()
        // What the page had before stays.
        listOf("Wymagania świetlne", "Poradnik pielęgnacji", "Czy jest trująca dla zwierząt")
            .forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        compose.onNodeWithContentDescription("Mam tę roślinę: Monstera").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aChosenCoverOpensThatPhotoAndNamesIt() {
        val anthurium = PlantPages.get(context, "anturium")!!
        val index = anthurium.coverIndex
        assertTrue("$index", index > 0)
        context.getSharedPreferences("ppfd", Context.MODE_PRIVATE).edit { putString("owned_plants", "anturium:1") }
        openCatalogue()
        compose.onNodeWithContentDescription("Moje rośliny, 1 gatunek").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(PLANTS.single { it.id == "anturium" }.latin).performClick()
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Zdjęcie: ${anthurium.photos[index].title}").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("${index + 1} z ${anthurium.photos.size}").assertIsDisplayed()
    }

    @Test
    fun aVarietyWithAPhotoShowsIt() {
        openMonstera()
        val thai = monstera.photos.single { it.variety != null }
        val description = "Zdjęcie: ${thai.title}"
        compose.onAllNodesWithContentDescription(description).assertCountEquals(0)
        tap("Odmiany")
        compose.onAllNodesWithContentDescription(description).assertCountEquals(1)
    }

    @Test
    fun aPhotoOpensEnlargedAndTheButtonClosesIt() {
        openMonstera()
        openCover()
        compose.onNodeWithText("1 z 6").assertIsDisplayed()
        compose.onNodeWithText("Następne").performScrollTo().performClick()
        compose.onNodeWithText("2 z 6").assertIsDisplayed()
        compose.onNodeWithText("Poprzednie").performScrollTo().performClick()
        compose.onNodeWithText("Poprzednie").performClick()
        compose.onNodeWithText("6 z 6").assertIsDisplayed()

        tap("Zamknij")
        assertEquals(0, count("6 z 6"))
    }

    @Test
    fun backClosesThePhotoAndStaysOnThePage() {
        openMonstera()
        openCover()
        scenario!!.onActivity { (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(0, count("1 z 6"))
        compose.onNodeWithContentDescription(cover).assertIsDisplayed()
    }

    @Test
    fun creditsNameEveryPhotoAndItsLinksOpenTheBrowser() {
        openMonstera()
        tap("Autorzy zdjęć i licencje")
        monstera.photos.forEach {
            compose.onNodeWithText("${it.title}. Fot. ${it.author}, ${it.licence}").performScrollTo().assertIsDisplayed()
        }
        val photo = monstera.photos.first()
        listOf(
            "Licencja ${photo.licence}: ${photo.title}" to photo.licenceUrl,
            "Strona źródłowa: ${photo.title}" to photo.sourcePage,
        ).forEach { (link, url) ->
            compose.onNodeWithContentDescription(link).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
            scenario!!.onActivity {
                val intent = shadowOf(it).nextStartedActivity
                assertEquals(Intent.ACTION_VIEW, intent.action)
                assertEquals(url, intent.dataString)
            }
        }
    }

    @Test
    fun cannabisHasNoPhotosOrLongerRead() {
        assumeStagedGuide()
        assertNull(PlantPages.get(context, "cannabis"))
        openCatalogue()
        // The catalogue pictures say nothing to a screen reader; the names are beside them.
        compose.onAllNodesWithContentDescription("Zdjęcie", substring = true).assertCountEquals(0)
        compose.onNodeWithText("Konopie (", substring = true, useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Skąd te liczby").performScrollTo().assertIsDisplayed()
        listOf("Jak wygląda", "Odmiany", "Źródła opisu").forEach { assertEquals(0, count(it)) }
    }

    @Test
    fun theCannabisFilterIsNotOfferedAmongOwnPlants() {
        assumeStagedGuide()
        context.getSharedPreferences("ppfd", Context.MODE_PRIVATE).edit { putString("owned_plants", "monstera:1") }
        openCatalogue()
        compose.onNodeWithText("Konopie · fazy").performClick()
        compose.onNodeWithContentDescription("Moje rośliny, 1 gatunek").performClick()
        compose.waitForIdle()

        assertEquals(0, count("Konopie · fazy"))
        compose.onNodeWithText("Każde światło", substring = true).assertIsSelected()
        compose.onNodeWithText("Monstera deliciosa").assertIsDisplayed()

        compose.onNodeWithContentDescription("Wszystkie").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Konopie · fazy").assertIsDisplayed()
        compose.onNodeWithText("Każde światło", substring = true).assertIsSelected()
    }

    @Test
    fun aPhotoIsDecodedNoLargerThanShown() {
        val photo = monstera.photos.first()
        val bitmap = decodePhoto(context.assets, photo.file, 150, 150)!!
        assertTrue("${bitmap.width}x${bitmap.height}", bitmap.width in 150..152 || bitmap.height in 150..152)
        assertEquals(photo.width.toFloat() / photo.height, bitmap.width.toFloat() / bitmap.height, 0.02f)
        assertNull(decodePhoto(context.assets, "missing.webp", 150, 150))
    }
}
