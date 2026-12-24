package dev.growbox.ppfd.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class RecentPlant(val plantId: String, val atMs: Long)

private const val MAX_RECENTS = 3
private const val JUST_NOW_MS = 2 * 60_000L

/** Recently measured plants, newest first, as stored: "id:time,id:time". */
fun parseRecents(stored: String?): List<RecentPlant> = stored.orEmpty().split(',').mapNotNull { entry ->
    val time = entry.substringAfter(':', "").toLongOrNull() ?: return@mapNotNull null
    RecentPlant(entry.substringBefore(':'), time)
}

fun addRecent(stored: String?, plantId: String, atMs: Long): String {
    val others = parseRecents(stored).filter { it.plantId != plantId }
    return (listOf(RecentPlant(plantId, atMs)) + others)
        .take(MAX_RECENTS)
        .joinToString(",") { "${it.plantId}:${it.atMs}" }
}

fun recentLabel(atMs: Long, nowMs: Long): String {
    fun day(time: Long, offset: Int = 0) = Calendar.getInstance().run {
        timeInMillis = time
        add(Calendar.DAY_OF_YEAR, offset)
        get(Calendar.YEAR) * 1000 + get(Calendar.DAY_OF_YEAR)
    }
    return when {
        nowMs - atMs in 0 until JUST_NOW_MS -> "przed chwilą"
        day(atMs) == day(nowMs) -> "dziś"
        day(atMs) == day(nowMs, -1) -> "wczoraj"
        else -> SimpleDateFormat("dd.MM", Locale.US).format(Date(atMs))
    }
}
