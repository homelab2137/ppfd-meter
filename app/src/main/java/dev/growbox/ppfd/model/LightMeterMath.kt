package dev.growbox.ppfd.model

const val MIN_HOURS = 1
const val MAX_HOURS = 24

enum class LightVerdict(
    val label: String,
    val shortLabel: String,
) {
    TOO_DARK("Za ciemno", "Za ciemno"),
    SLIGHTLY_LOW("Trochę za mało światła", "Za mało"),
    OPTIMAL("W sam raz", "W sam raz"),
    SLIGHTLY_HIGH("Trochę za jasno", "Za jasno"),
    TOO_BRIGHT("Za jasno", "Za jasno"),
}

object LightMeterMath {
    fun calculatePpfd(lux: Double, factor: Double): Double =
        (lux.coerceAtLeast(0.0) * factor.coerceAtLeast(0.0))

    fun calculateDli(ppfd: Double, hours: Int): Double {
        val clampedHours = hours.coerceIn(MIN_HOURS, MAX_HOURS)
        return ppfd.coerceAtLeast(0.0) * 3600.0 * clampedHours / 1_000_000.0
    }

    fun evaluatePpfd(ppfd: Double, minPpfd: Int, maxPpfd: Int): LightVerdict = when {
        ppfd < minPpfd * 0.5 -> LightVerdict.TOO_DARK
        ppfd < minPpfd -> LightVerdict.SLIGHTLY_LOW
        ppfd <= maxPpfd -> LightVerdict.OPTIMAL
        ppfd <= maxPpfd * 1.3 -> LightVerdict.SLIGHTLY_HIGH
        else -> LightVerdict.TOO_BRIGHT
    }

    fun evaluateDli(dli: Double, minDli: Int, maxDli: Int): LightVerdict = when {
        dli < minDli * 0.5 -> LightVerdict.TOO_DARK
        dli < minDli -> LightVerdict.SLIGHTLY_LOW
        dli <= maxDli -> LightVerdict.OPTIMAL
        dli <= maxDli * 1.25 -> LightVerdict.SLIGHTLY_HIGH
        else -> LightVerdict.TOO_BRIGHT
    }

    fun gaugeScaleMax(maxPpfd: Int): Float {
        val raw = (maxPpfd * 1.6f).coerceAtLeast(250f)
        val step = if (raw >= 600f) 100f else 50f
        return (kotlin.math.ceil(raw / step) * step)
    }
}
