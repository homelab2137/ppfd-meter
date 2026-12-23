package dev.growbox.ppfd.model

/** Preference keys. "light" is the v1.1 preset index and is only read to migrate it. */
object PrefKeys {
    const val LEGACY_LIGHT = "light"
    const val MODE = "light_mode"
    const val LAMP = "lamp"
    const val WINDOW_CALIBRATED = "window_calibrated"
    const val CUSTOM = "custom"
    const val CUSTOM_DATE = "custom_date"
    const val CUSTOM_FOR = "custom_for"
    const val HOURS = "hours"
    const val AUTO_HOURS = "auto_hours"
}

private const val LEGACY_SUNLIGHT = 3
private const val LEGACY_CUSTOM = 4

fun loadCalibration(prefs: Map<String, *>): Calibration = Calibration.fromStored(
    factor = prefs[PrefKeys.CUSTOM] as? Float,
    savedAtMs = prefs[PrefKeys.CUSTOM_DATE] as? Long,
    madeFor = LightMode.fromKey(prefs[PrefKeys.CUSTOM_FOR] as? String),
)

/**
 * Reads the light choice, migrating the v1.1 index: 0–2 were white LEDs, 3 sunlight and 4 the
 * own calibration. Without any saved choice the light is a window.
 */
fun loadLightSettings(prefs: Map<String, *>, calibration: Calibration): LightSettings {
    val mode = LightMode.fromKey(prefs[PrefKeys.MODE] as? String)
    if (mode != null) {
        return LightSettings(
            mode = mode,
            lampId = prefs[PrefKeys.LAMP] as? String ?: LAMP_LIGHTS.first().id,
            windowCalibrated = prefs[PrefKeys.WINDOW_CALIBRATED] as? Boolean ?: false,
        )
    }
    val legacy = prefs[PrefKeys.LEGACY_LIGHT] as? Int ?: return LightSettings()
    return when {
        legacy == LEGACY_SUNLIGHT -> LightSettings(mode = LightMode.WINDOW)
        legacy == LEGACY_CUSTOM && calibration is Calibration.Valid ->
            LightSettings(mode = LightMode.LAMP, lampId = CUSTOM_LAMP.id)
        // The white LED presets, and "own calibration" without a usable one (v1.1 showed LED).
        else -> LightSettings(mode = LightMode.LAMP)
    }
}

/**
 * Reads the photoperiod. v1.1 let the user change hours while "automatic" stayed on; hours that
 * differ from the plant's were therefore chosen by hand and are kept as manual.
 */
fun loadPhotoperiod(prefs: Map<String, *>, plantHours: Int): Photoperiod {
    val saved = (prefs[PrefKeys.HOURS] as? Int)?.coerceIn(MIN_HOURS, MAX_HOURS)
    val auto = prefs[PrefKeys.AUTO_HOURS] as? Boolean ?: true
    val legacy = prefs[PrefKeys.MODE] == null
    return when {
        saved == null -> Photoperiod(auto = auto, manualHours = plantHours)
        legacy && auto && saved != plantHours -> Photoperiod(auto = false, manualHours = saved)
        else -> Photoperiod(auto = auto, manualHours = saved)
    }
}
