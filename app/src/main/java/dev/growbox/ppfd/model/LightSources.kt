package dev.growbox.ppfd.model

/** Where the light comes from. The user picks this on the meter screen. */
enum class LightMode(val key: String, val label: String) {
    WINDOW("window", "Okno"),
    LAMP("lamp", "Lampa"),
    ;

    companion object {
        fun fromKey(key: String?): LightMode? = entries.firstOrNull { it.key == key }
    }
}

/**
 * A light with its approximate PPFD-per-lux conversion factor (µmol/m²/s per lx). The factors
 * belong to a light spectrum only; the error of the phone's own sensor comes on top.
 */
data class LightSource(
    val id: String,
    val label: String,
    val description: String,
    val factor: Double,
    val isCustom: Boolean = false,
)

/*
 * Sources:
 * [Apogee] Apogee Instruments, "Conversion: PPFD to Lux",
 *   https://www.apogeeinstruments.com/conversion-ppfd-to-lux/
 * [Sharakshane] A. Sharakshane, "An easy estimate of the PPFD for a plant illuminated with white
 *   LEDs: 1000 lx = 15 µmol/s/m²", 2018, https://doi.org/10.1101/289280 (preprint, not peer
 *   reviewed; computed from 205 white LED spectra).
 */

val WINDOW_LIGHT = LightSource(
    id = "window",
    label = "Światło dzienne",
    description = "Parapet, balkon, szklarnia.",
    // [Apogee] "Sunlight". Window glass and coatings may shift it a little, so indoors this is
    // an estimate.
    factor = 0.0185,
)

val LAMP_LIGHTS: List<LightSource> = listOf(
    LightSource(
        id = "white_led",
        label = "Biała LED",
        description = "Żarówki i panele LED o białym świetle, ciepłym lub zimnym.",
        // [Sharakshane]: 0.015 for white LEDs of any colour temperature; its table spans
        // 0.0135–0.0157 (3000–5000 K, CRI 70–90). An estimate.
        factor = 0.0150,
    ),
    LightSource(
        id = "fluorescent",
        label = "Świetlówka",
        description = "Świetlówki liniowe i kompaktowe.",
        // [Apogee] "Cool White Fluorescent Lamps". For other colour temperatures an estimate.
        factor = 0.0135,
    ),
    LightSource(
        id = "hps",
        label = "Sodowa (HPS)",
        description = "Wysokoprężna lampa sodowa, pomarańczowe światło.",
        // [Apogee] "Mogul Base High Pressure Sodium Lamps".
        factor = 0.0122,
    ),
    LightSource(
        id = "metal_halide",
        label = "Metalohalogenkowa",
        description = "Lampa MH o białym świetle.",
        // [Apogee] "Metal Halide".
        factor = 0.0141,
    ),
)

/** The user's own calibration, offered as a lamp when it was made under one. */
val CUSTOM_LAMP = LightSource(
    id = "custom",
    label = "Własna kalibracja",
    description = "Współczynnik z porównania z miernikiem PAR/PPFD.",
    factor = 0.0,
    isCustom = true,
)

data class LightSettings(
    val mode: LightMode = LightMode.WINDOW,
    val lampId: String = LAMP_LIGHTS.first().id,
    /** Only meaningful while the calibration was made at a window. */
    val windowCalibrated: Boolean = false,
)

fun availableLamps(calibration: Calibration): List<LightSource> =
    if (calibration is Calibration.Valid && calibration.mode == LightMode.LAMP) {
        LAMP_LIGHTS + CUSTOM_LAMP
    } else {
        LAMP_LIGHTS
    }

/** The light the meter converts with. A calibration is only used for the mode it belongs to. */
fun activeLight(settings: LightSettings, calibration: Calibration): LightSource {
    val saved = calibration as? Calibration.Valid
    return when (settings.mode) {
        LightMode.WINDOW ->
            if (settings.windowCalibrated && saved?.mode == LightMode.WINDOW) {
                WINDOW_LIGHT.copy(
                    label = "Okno (kalibracja)",
                    factor = saved.factor.toDouble(),
                    isCustom = true,
                )
            } else {
                WINDOW_LIGHT
            }
        LightMode.LAMP -> {
            val lamps = availableLamps(calibration)
            val lamp = lamps.firstOrNull { it.id == settings.lampId } ?: lamps.first()
            if (lamp.isCustom && saved != null) lamp.copy(factor = saved.factor.toDouble()) else lamp
        }
    }
}

/** A new calibration belongs to the current mode and is switched on for it. */
fun afterCalibration(settings: LightSettings): LightSettings = when (settings.mode) {
    LightMode.WINDOW -> settings.copy(
        windowCalibrated = true,
        lampId = if (settings.lampId == CUSTOM_LAMP.id) LAMP_LIGHTS.first().id else settings.lampId,
    )
    LightMode.LAMP -> settings.copy(lampId = CUSTOM_LAMP.id, windowCalibrated = false)
}

fun afterCalibrationRemoved(settings: LightSettings): LightSettings = settings.copy(
    lampId = if (settings.lampId == CUSTOM_LAMP.id) LAMP_LIGHTS.first().id else settings.lampId,
    windowCalibrated = false,
)

/** The user says a v1.1 calibration was made at a window. */
fun afterMovedToWindow(settings: LightSettings): LightSettings =
    afterCalibration(settings.copy(mode = LightMode.WINDOW))
