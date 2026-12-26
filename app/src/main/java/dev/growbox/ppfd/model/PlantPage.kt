package dev.growbox.ppfd.model

import android.content.Context
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** The longer read about one species and its photos, bundled in `assets/plants`. */
data class PlantPage(
    val id: String,
    val sections: Map<PageSection, List<PageEntry>>,
    val photos: List<PlantPhoto>,
    val coverChoice: PhotoCover? = null,
) {
    /** Which photo stands for the species: the chosen one, else the first. */
    val coverIndex: Int get() = photos.indexOfFirst { it.file == coverChoice?.file }.coerceAtLeast(0)

    /** Every page the texts rest on, each listed once. */
    val sources: List<String> get() = sections.values.flatten().flatMap { it.sources }.distinct()
}

/** In the order of the plant page. */
enum class PageSection(val key: String, val title: String) {
    APPEARANCE("appearance", "Jak wygląda"),
    ORIGIN("origin", "Skąd pochodzi i gdzie rośnie"),
    HISTORY("history", "Historia uprawy"),
    CURIOSITIES("curiosities", "Ciekawostki"),
    VARIETIES("varieties", "Odmiany"),
}

/** [photo] is the file name of the picture showing this variety, where there is one. */
data class PageEntry(val text: String, val sources: List<String>, val photo: String? = null)

/**
 * The photo shown at the top of a page and in the catalogue, and what to keep when it is cropped:
 * [x] and [y] say which share of the cut-off width and height goes from the left and the top.
 */
data class PhotoCover(val file: String, val x: Float = 0.5f, val y: Float = 0.5f)

data class PlantPhoto(
    val file: String,
    val caption: String,
    val author: String,
    val licence: String,
    val licenceUrl: String,
    val sourcePage: String,
    val width: Int,
    val height: Int,
    val variety: String? = null,
) {
    /** The caption, with the variety's name added where the caption does not already say it. */
    val title: String
        get() = if (variety == null || caption.contains(variety)) caption else "$caption (‘$variety’)"
}

const val PHOTO_DIR = "plants/photos"

fun parsePlantPage(json: String): PlantPage {
    val root = JSONObject(json)
    val sections = root.getJSONObject("sections")
    return PlantPage(
        id = root.getString("id"),
        sections = PageSection.entries.associateWith { section ->
            sections.getJSONArray(section.key).objects().map { entry ->
                val urls = entry.getJSONArray("sources")
                PageEntry(
                    text = entry.getString("text"),
                    sources = List(urls.length()) { urls.getString(it) },
                    photo = entry.optionalString("photo"),
                )
            }
        },
        photos = root.getJSONArray("photos").objects().map {
            PlantPhoto(
                file = it.getString("file"),
                caption = it.getString("caption"),
                author = it.getString("author"),
                licence = it.getString("licence"),
                licenceUrl = it.getString("licenceUrl"),
                sourcePage = it.getString("sourcePage"),
                width = it.getInt("width"),
                height = it.getInt("height"),
                variety = it.optionalString("variety"),
            )
        },
        coverChoice = root.optJSONObject("cover")?.let {
            PhotoCover(it.getString("file"), it.getDouble("x").toFloat(), it.getDouble("y").toFloat())
        },
    )
}

private fun JSONArray.objects() = List(length()) { getJSONObject(it) }

private fun JSONObject.optionalString(key: String) = if (has(key)) getString(key) else null

/** A page that has been looked for; [page] is null where the species has none that can be read. */
class LoadedPage(val page: PlantPage?)

/** Pages are small, so each is read when first asked for and kept. A species may have none. */
object PlantPages {
    private val read = ConcurrentHashMap<String, LoadedPage>()

    /** What has been read already, without touching the assets or waiting for a read in progress. */
    fun cached(id: String): LoadedPage? = read[id]

    /** Reads on a background thread unless the page is already here. */
    suspend fun load(context: Context, id: String): LoadedPage =
        cached(id) ?: withContext(Dispatchers.IO) { read(id) { asset(context, id) } }

    /** Blocks while reading; the screens use [load]. */
    fun get(context: Context, id: String): PlantPage? = read(id) { asset(context, id) }.page

    /** A missing or broken file gives a page-less result, which is kept like any other. */
    @Synchronized
    internal fun read(id: String, source: () -> String?): LoadedPage = read[id]
        ?: LoadedPage(runCatching { source()?.let(::parsePlantPage) }.getOrNull()).also { read[id] = it }

    /** For tests that need a page not read yet. */
    internal fun clear() = read.clear()

    private fun asset(context: Context, id: String): String? =
        if ("$id.json" in context.assets.list("plants").orEmpty()) {
            context.assets.open("plants/$id.json").bufferedReader().use { it.readText() }
        } else {
            null
        }
}
