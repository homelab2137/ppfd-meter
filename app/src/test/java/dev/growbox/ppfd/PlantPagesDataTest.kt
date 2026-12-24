package dev.growbox.ppfd

import android.graphics.BitmapFactory
import dev.growbox.ppfd.model.PageSection
import dev.growbox.ppfd.model.PlantPage
import dev.growbox.ppfd.model.parsePlantPage
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The one format of the bundled plant pages, checked for every species. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlantPagesDataTest {
    // Unit tests run in the module directory.
    private val dir = File("src/main/assets/plants")
    private val photoDir = File(dir, "photos")
    private val raw = dir.listFiles { file -> file.extension == "json" }!!
        .associate { it.nameWithoutExtension to it.readText() }
    private val pages: Map<String, PlantPage> = raw.mapValues { parsePlantPage(it.value) }

    private fun assertWeb(url: String) = assertTrue(url, Regex("https?://\\S+").matches(url))

    private fun keys(json: JSONObject) = json.keys().asSequence().toSet()

    @Test
    fun everyHousePlantHasAPageAndEveryPageAPlant() {
        assertEquals(PLANTS.filter { !it.hasStages }.map { it.id }.toSet(), pages.keys)
        pages.forEach { (name, page) -> assertEquals(name, page.id) }
    }

    @Test
    fun nothingButTheAgreedFieldsShips() {
        // The quotes and the evidence gathered while writing stay out of the app.
        raw.values.forEach { text ->
            val root = JSONObject(text)
            assertEquals(setOf("id", "sections", "photos"), keys(root) - "cover")
            root.optJSONObject("cover")?.let { assertEquals(setOf("file", "x", "y"), keys(it)) }
            val sections = root.getJSONObject("sections")
            assertEquals(PageSection.entries.map { it.key }.toSet(), keys(sections))
            PageSection.entries.forEach { section ->
                val entries = sections.getJSONArray(section.key)
                for (i in 0 until entries.length()) {
                    val extra = keys(entries.getJSONObject(i)) - setOf("text", "sources", "photo")
                    assertTrue("$extra", extra.isEmpty())
                }
            }
            val photos = root.getJSONArray("photos")
            for (i in 0 until photos.length()) {
                val extra = keys(photos.getJSONObject(i)) - setOf(
                    "file", "caption", "author", "licence", "licenceUrl", "sourcePage", "width", "height", "variety",
                )
                assertTrue("$extra", extra.isEmpty())
            }
        }
    }

    @Test
    fun everyEntryHasTextAndASource() {
        pages.values.forEach { page ->
            page.sections.values.flatten().forEach { entry ->
                assertTrue(entry.text.isNotBlank())
                assertTrue(entry.text, "bez zdjęcia" !in entry.text)
                assertTrue(entry.text, entry.sources.isNotEmpty())
                entry.sources.forEach(::assertWeb)
                entry.photo?.let { file -> assertNotNull(file, page.photos.find { it.file == file }) }
            }
        }
    }

    @Test
    fun everyPhotoIsCreditedAndItsFileIsUsedOnce() {
        val photos = pages.values.flatMap { it.photos }
        photos.forEach { photo ->
            listOf(photo.caption, photo.author, photo.licence).forEach { assertTrue(photo.file, it.isNotBlank()) }
            assertWeb(photo.licenceUrl)
            assertWeb(photo.sourcePage)
            val file = File(photoDir, photo.file)
            assertTrue(photo.file, file.isFile)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            assertEquals(photo.file, photo.width to photo.height, bounds.outWidth to bounds.outHeight)
            assertTrue(photo.file, maxOf(photo.width, photo.height) <= 960)
        }
        assertEquals(photoDir.list()!!.sorted(), photos.map { it.file }.sorted())
    }

    @Test
    fun aChosenCoverIsOneOfThePlantsOwnPhotos() {
        pages.values.forEach { page ->
            val cover = page.coverChoice ?: return@forEach
            assertNotNull(cover.file, page.photos.find { it.file == cover.file })
            assertEquals(cover.file, page.photos[page.coverIndex].file)
            assertTrue(cover.file, cover.x in 0f..1f && cover.y in 0f..1f)
        }
    }

    @Test
    fun noRawApiAddressShips() {
        // Every link the app can show, from the code and from the bundled files, is a page for people.
        val shipped = File("src/main").walk().filter { it.extension in setOf("kt", "json", "xml") }
        val urls = shipped.flatMap { file ->
            Regex("""https?://[^\s"'<>]+""").findAll(file.readText()).map { it.value }
        }.filterNot { it.startsWith("http://schemas.android.com/") }.toList()
        assertTrue("${urls.size}", urls.size > 100)
        val raw = Regex("""//api\.|/api/|/webservices/|\.(json|xml)([?#]|$)|[?&]format=(json|xml)""")
        assertEquals(emptyList<String>(), urls.filter { raw.containsMatchIn(it) })
    }

    @Test
    fun noEntryListsASourceTwice() {
        pages.values.flatMap { page -> page.sections.values.flatten() }.forEach { entry ->
            assertEquals(entry.text, entry.sources.distinct(), entry.sources)
        }
    }

    @Test
    fun theRepositoryCreditsEveryPhoto() {
        val credits = File("../PHOTO_CREDITS.md").readText()
        pages.values.flatMap { it.photos }.forEach { photo ->
            val line = credits.lines().single { it.startsWith("- `${photo.file}`:") }
            assertTrue(line, photo.author in line && photo.licence in line)
        }
    }
}
