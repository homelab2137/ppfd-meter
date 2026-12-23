package dev.growbox.ppfd.model

import kotlin.math.roundToInt

/** Hours of light per day: the plant's own while [auto], otherwise the user's. */
data class Photoperiod(val auto: Boolean = true, val manualHours: Int = 12) {
    fun hours(plantHours: Int): Int =
        (if (auto) plantHours else manualHours).coerceIn(MIN_HOURS, MAX_HOURS)

    fun chosen(hours: Int) = Photoperiod(auto = false, manualHours = hours.coerceIn(MIN_HOURS, MAX_HOURS))
}

/**
 * PPFD range for a lamp that runs [hours] a day, keeping the plant's daily light total: fewer
 * hours need stronger light. The plant's range is meant for [plantHours].
 */
fun ppfdRangeForHours(minPpfd: Int, maxPpfd: Int, plantHours: Int, hours: Int): Pair<Int, Int> {
    val scale = plantHours.toDouble() / hours.coerceIn(MIN_HOURS, MAX_HOURS)
    return (minPpfd * scale).roundToInt() to (maxPpfd * scale).roundToInt()
}
