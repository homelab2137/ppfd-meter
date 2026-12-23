package dev.growbox.ppfd.model

import kotlin.math.abs
import kotlin.math.max

/**
 * Smooths the light sensor over time, not over events.
 *
 * `TYPE_LIGHT` reports only when the value changes, so the last event stays true until the next
 * one arrives. The samples are therefore treated as a held signal and averaged over the last
 * [windowMs]: a single event after a change is fully settled [windowMs] later, and a noisy
 * sensor is averaged out. All times are monotonic milliseconds.
 */
class LiveReading(
    private val windowMs: Long = 1_000L,
    private val stableMs: Long = 2_000L,
) {
    private class Sample(val timeMs: Long, val lux: Float)

    private val samples = ArrayDeque<Sample>()
    private var shown: Float? = null

    /** Forgets everything. Until the next event there is no reading. */
    fun reset() {
        samples.clear()
        shown = null
    }

    /**
     * Drops the history but keeps the newest sample. Only valid while the sensor listener stayed
     * registered, because then the newest event is still the current light level.
     */
    fun restartFromLatest(nowMs: Long) {
        val latest = latest()
        reset()
        if (latest != null) onEvent(latest, nowMs)
    }

    fun onEvent(lux: Float, nowMs: Long) {
        if (!lux.isFinite()) return
        samples.addLast(Sample(nowMs, lux.coerceAtLeast(0f)))
        prune(nowMs)
    }

    fun latest(): Float? = samples.lastOrNull()?.lux

    /** Value to show, or null when no event arrived since the last reset. */
    fun value(nowMs: Long): Float? {
        val last = samples.lastOrNull() ?: return null
        val mean = mean(nowMs, windowMs)
        val previous = shown
        val settled = nowMs - last.timeMs >= windowMs
        // Small wobbles of a noisy sensor do not move the number.
        if (previous == null || settled || abs(mean - previous) > max(previous * DEADBAND, 1f)) {
            shown = mean
        }
        return shown
    }

    /**
     * Mean light level if it has been known and steady for [stableMs], otherwise null.
     * A steady light sends no new events, so the age of the last event does not matter.
     */
    fun stableLux(nowMs: Long): Float? {
        prune(nowMs)
        val first = samples.firstOrNull() ?: return null
        if (nowMs - first.timeMs < stableMs) return null
        val lowest = samples.minOf { it.lux }
        val highest = samples.maxOf { it.lux }
        if (highest - lowest > highest * STABLE_SPREAD) return null
        return mean(nowMs, stableMs)
    }

    /** Time-weighted mean of the held signal over the last [spanMs]. */
    private fun mean(nowMs: Long, spanMs: Long): Float {
        val from = nowMs - spanMs
        var sum = 0.0
        var duration = 0L
        for (i in samples.indices) {
            val start = max(samples[i].timeMs, from)
            val end = if (i == samples.lastIndex) nowMs else samples[i + 1].timeMs
            if (end <= start) continue
            sum += samples[i].lux.toDouble() * (end - start)
            duration += end - start
        }
        return if (duration == 0L) samples.last().lux else (sum / duration).toFloat()
    }

    /** Removes old samples, keeping the one that was still held at the start of the history. */
    private fun prune(nowMs: Long) {
        val from = nowMs - max(windowMs, stableMs)
        while (samples.size > 1 && samples[1].timeMs <= from) samples.removeFirst()
    }

    private companion object {
        const val DEADBAND = 0.02f
        const val STABLE_SPREAD = 0.10f
    }
}
