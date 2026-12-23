package dev.growbox.ppfd.model

import kotlin.math.roundToInt

/** Hours of light per day: the plant's own while [auto], otherwise the user's. */
data class Photoperiod(val auto: Boolean = true, val manualHours: Int = 12) {
    fun hours(plantHours: Int): Int =
        (if (auto) plantHours else manualHours).coerceIn(MIN_HOURS, MAX_HOURS)

    fun chosen(hours: Int) = Photoperiod(auto = false, manualHours = hours.coerceIn(MIN_HOURS, MAX_HOURS))
}

/** PPFD range to show. [tooFewHours]: the daily total is out of reach, the range is the plant's. */
data class PpfdTarget(val minPpfd: Int, val maxPpfd: Int, val tooFewHours: Boolean = false)

/**
 * PPFD target for a lamp that runs [hours] a day, keeping the plant's daily light total. The
 * plant's range is meant for [plantHours]. More hours lower the range. Fewer hours raise only the
 * minimum: nothing says a plant tolerates more than its own maximum.
 */
fun ppfdTargetForHours(minPpfd: Int, maxPpfd: Int, plantHours: Int, hours: Int): PpfdTarget {
    val lit = hours.coerceIn(MIN_HOURS, MAX_HOURS)
    val scale = plantHours.toDouble() / lit
    return when {
        lit >= plantHours -> PpfdTarget((minPpfd * scale).roundToInt(), (maxPpfd * scale).roundToInt())
        minPpfd * plantHours > maxPpfd * lit -> PpfdTarget(minPpfd, maxPpfd, tooFewHours = true)
        else -> PpfdTarget((minPpfd * scale).roundToInt().coerceAtMost(maxPpfd), maxPpfd)
    }
}

/** "150–300", or one number when the range has closed to a point. */
fun ppfdRangeText(minPpfd: Int, maxPpfd: Int): String =
    if (minPpfd == maxPpfd) "$maxPpfd" else "$minPpfd–$maxPpfd"
