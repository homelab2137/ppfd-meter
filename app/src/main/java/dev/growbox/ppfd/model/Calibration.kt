package dev.growbox.ppfd.model

/**
 * Plausible PPFD-per-lux factors. White LEDs and daylight sit around 0.012–0.020. The lower
 * bound of 0.008 leaves room for a phone sensor that reads up to about 1.5–2 times high. Red/blue
 * grow lamps produce few lux per photon and phone sensors often read low behind the cover glass,
 * so the upper bound is about four times the daylight value. Anything outside points to a wrong
 * reference, a covered sensor or a stale reading.
 */
const val MIN_CALIBRATION_FACTOR = 0.008
const val MAX_CALIBRATION_FACTOR = 0.08

/**
 * Below this a reference meter reads under about 20 µmol/m²/s, where its 1 µmol resolution and
 * the phone sensor's offset make the factor too rough to trust.
 */
const val MIN_CALIBRATION_LUX = 1_000f

/** A reading this close to the sensor's maximum range is treated as clipped. */
private const val SATURATION_SHARE = 0.98f

fun isSaturated(lux: Float, maximumRange: Float): Boolean =
    maximumRange > 0f && lux >= maximumRange * SATURATION_SHARE

/**
 * Some phones report a [Sensor.maximumRange][android.hardware.Sensor.getMaximumRange] below the
 * values the sensor then returns. One reading clearly above it proves the number wrong, and from
 * then on it is not used.
 */
class SensorRange(private val reported: Float) {
    private var trusted = true

    /** The range to compare readings with, or 0 when there is none to trust. */
    val maximum: Float get() = if (trusted) reported else 0f

    fun observe(lux: Float) {
        if (reported > 0f && lux > reported * UNTRUSTED_SHARE) trusted = false
    }

    private companion object {
        const val UNTRUSTED_SHARE = 1.05f
    }
}

fun isPlausibleFactor(factor: Double): Boolean =
    // The stored value is a Float, so allow its rounding at both ends.
    factor >= MIN_CALIBRATION_FACTOR - 1e-7 && factor <= MAX_CALIBRATION_FACTOR + 1e-7

/** What the preferences say about the user's own calibration. */
sealed interface Calibration {
    data object None : Calibration

    /** A factor saved by an older version that must not be used. */
    data object Invalid : Calibration

    /**
     * [savedAtMs] is null for calibrations saved before the date was recorded. [madeFor] is the
     * light the calibration was made under; null for v1.1 calibrations, which did not record it.
     */
    data class Valid(
        val factor: Float,
        val savedAtMs: Long?,
        val madeFor: LightMode? = null,
    ) : Calibration {
        /** A v1.1 calibration stays with lamps, where the user can still pick or reassign it. */
        val mode: LightMode get() = madeFor ?: LightMode.LAMP
    }

    companion object {
        fun fromStored(factor: Float?, savedAtMs: Long?, madeFor: LightMode? = null): Calibration =
            when {
                factor == null -> None
                !isPlausibleFactor(factor.toDouble()) -> Invalid
                else -> Valid(factor, savedAtMs, madeFor)
            }
    }
}

/** Warning for the save dialog: only one calibration is kept. Null when there is none to lose. */
fun replacedCalibrationNote(current: Calibration): String? = (current as? Calibration.Valid)?.let {
    "Zastąpi obecną kalibrację (dla: ${it.mode.label})."
}

sealed interface CalibrationCheck {
    data class Ready(val referencePpfd: Double, val lux: Float, val factor: Double) : CalibrationCheck
    data class Rejected(val message: String) : CalibrationCheck
}

fun checkCalibration(
    referencePpfd: Double?,
    reading: LiveReading,
    nowMs: Long,
    maximumRange: Float,
    isFrozen: Boolean,
): CalibrationCheck {
    fun reject(message: String) = CalibrationCheck.Rejected(message)

    if (referencePpfd == null || !referencePpfd.isFinite() || referencePpfd <= 0.0) {
        return reject("Wpisz odczyt z miernika (liczbę większą od zera).")
    }
    if (isFrozen) return reject("Odczyt jest wstrzymany. Wznów pomiar.")
    val latest = reading.latest() ?: return reject("Brak odczytu z czujnika. Poczekaj chwilę.")
    if (isSaturated(latest, maximumRange)) {
        return reject("Czujnik jest na maksimum. Zmniejsz ilość światła.")
    }
    val lux = reading.stableLux(nowMs)
        ?: return reject("Odczyt się zmienia. Przytrzymaj telefon nieruchomo przez 2 sekundy.")
    if (lux < MIN_CALIBRATION_LUX) {
        return reject("Za ciemno do kalibracji. Potrzeba co najmniej ${MIN_CALIBRATION_LUX.toInt()} lx.")
    }
    val factor = referencePpfd / lux
    if (!isPlausibleFactor(factor)) {
        return reject("Wynik nie pasuje do czujnika. Sprawdź odczyt miernika i ustawienie telefonu.")
    }
    return CalibrationCheck.Ready(referencePpfd, lux, factor)
}
