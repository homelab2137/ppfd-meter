package dev.growbox.ppfd.model

import dev.growbox.ppfd.Plant
import dev.growbox.ppfd.PlantCategory
import dev.growbox.ppfd.findPlantById

/** The most plants of one species that can be noted. */
const val MAX_OWNED = 99

/** Staged plants are never recorded as owned. */
fun canOwn(plant: Plant): Boolean = plant.category != PlantCategory.STAGED

/**
 * How many plants of each species the user has, as stored: "id:count,id:count". Damaged entries,
 * unknown ids, staged plants and counts below 1 are skipped; larger counts are cut to [MAX_OWNED].
 */
fun parseOwned(stored: String?): Map<String, Int> = stored.orEmpty().split(',').mapNotNull { entry ->
    val id = entry.substringBefore(':')
    val count = entry.substringAfter(':', "").toIntOrNull() ?: return@mapNotNull null
    if (count < 1 || findPlantById(id)?.let(::canOwn) != true) return@mapNotNull null
    id to count.coerceAtMost(MAX_OWNED)
}.toMap()

fun formatOwned(owned: Map<String, Int>): String = owned.entries.joinToString(",") { "${it.key}:${it.value}" }

/** [owned] with this many of one species; zero removes it. */
fun withCount(owned: Map<String, Int>, plant: Plant, count: Int): Map<String, Int> = when {
    !canOwn(plant) -> owned
    count < 1 -> owned - plant.id
    else -> owned + (plant.id to count.coerceAtMost(MAX_OWNED))
}
