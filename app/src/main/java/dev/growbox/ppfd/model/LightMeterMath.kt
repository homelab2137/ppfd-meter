package dev.growbox.ppfd.model

/**
 * Light source preset with approximate PPFD-per-lux conversion factor
 * (µmol/m²/s per lx).
 */
data class LightSource(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val factor: Double,
    val isCustom: Boolean = false,
)

val LIGHT_SOURCES: List<LightSource> = listOf(
    LightSource(
        id = "white_led_full",
        label = "Biała LED, pełne spektrum (3500–5000 K)",
        shortLabel = "Biała LED (pełne spektrum)",
        description = "Panele quantum board, żarówki full-spectrum i większość nowoczesnych lamp do roślin.",
        factor = 0.0170,
    ),
    LightSource(
        id = "white_led_warm",
        label = "Biała LED, ciepła (2700–3000 K)",
        shortLabel = "Biała LED (ciepła)",
        description = "Ciepłe diody LED o większym udziale pasma czerwonego.",
        factor = 0.0150,
    ),
    LightSource(
        id = "white_led_cool",
        label = "Biała LED, zimna (6000 K+)",
        shortLabel = "Biała LED (zimna)",
        description = "Chłodne światło białe do rozsad, wegetacji i świetlówek LED.",
        factor = 0.0160,
    ),
    LightSource(
        id = "sunlight",
        label = "Światło dzienne (słońce)",
        shortLabel = "Światło dzienne",
        description = "Naturalne światło słoneczne na parapecie, balkonie lub w szklarni.",
        factor = 0.0185,
    ),
    LightSource(
        id = "custom",
        label = "Własna kalibracja",
        shortLabel = "Własna kalibracja",
        description = "Współczynnik wyznaczony na podstawie referencyjnego miernika PAR/PPFD.",
        factor = 0.0,
        isCustom = true,
    ),
)

const val DEFAULT_CUSTOM_FACTOR = 0.017f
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
    fun effectiveFactor(lightIdx: Int, customFactor: Float): Double {
        val source = LIGHT_SOURCES.getOrElse(lightIdx) { LIGHT_SOURCES[0] }
        return if (source.isCustom) {
            customFactor.toDouble().takeIf { it > 0.0 } ?: DEFAULT_CUSTOM_FACTOR.toDouble()
        } else {
            source.factor
        }
    }

    fun calculatePpfd(lux: Double, factor: Double): Double =
        (lux.coerceAtLeast(0.0) * factor.coerceAtLeast(0.0))

    fun calculateDli(ppfd: Double, hours: Int): Double {
        val clampedHours = hours.coerceIn(MIN_HOURS, MAX_HOURS)
        return ppfd.coerceAtLeast(0.0) * 3600.0 * clampedHours / 1_000_000.0
    }

    fun smoothLux(previous: Float, rawLux: Float): Float {
        val clamped = rawLux.coerceAtLeast(0f)
        return if (previous <= 0f) clamped else previous * 0.8f + clamped * 0.2f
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

    fun calibrateFactor(referencePpfd: Double, measuredLux: Double): Double? {
        if (!referencePpfd.isFinite() || !measuredLux.isFinite()) return null
        if (referencePpfd <= 0.0 || measuredLux < 1.0) return null
        val factor = referencePpfd / measuredLux
        if (!factor.isFinite() || factor <= 0.0) return null
        return factor
    }

    fun gaugeScaleMax(maxPpfd: Int): Float {
        val raw = (maxPpfd * 1.6f).coerceAtLeast(250f)
        val step = if (raw >= 600f) 100f else 50f
        return (kotlin.math.ceil(raw / step) * step)
    }
}
