package dev.growbox.ppfd.model

/** After this long without a stable reading the user may take the current one. */
const val LONG_WAIT_MS = 8_000L

/** A result older than this is not shown again after the user has been away. */
const val RESULT_MAX_AGE_MS = 10 * 60_000L

/** Where one measurement stands. All times are monotonic milliseconds. */
sealed interface Measurement {
    data object Idle : Measurement

    data class Waiting(val sinceMs: Long) : Measurement

    /**
     * A reading that no longer follows the sensor. It belongs to the plant and the kind of light
     * that were chosen when it was taken. [early]: taken by hand before it settled.
     */
    data class Held(
        val lux: Float,
        val saturated: Boolean,
        val early: Boolean,
        val atMs: Long,
    ) : Measurement {
        fun isCurrent(nowMs: Long): Boolean = nowMs - atMs in 0..RESULT_MAX_AGE_MS
    }
}
