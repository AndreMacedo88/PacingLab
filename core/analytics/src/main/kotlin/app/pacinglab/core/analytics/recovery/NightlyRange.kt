package app.pacinglab.core.analytics.recovery

import app.pacinglab.core.model.RangeStanding
import java.time.LocalDate
import kotlin.math.floor

/**
 * A value measured once a night, compared night by night with the athlete's own usual range.
 *
 * @property step the resolution the value is shown at (whole beats, tenths of a breath); ranges and
 *   values are compared at this resolution, so that a value shown equal to the end of its range is
 *   never called outside it.
 */
enum class NightlyMetric(val windowDays: Long, val minHalfWidth: Double, val step: Double, val value: (Night) -> Double?) {
    HRV(60, 0.0, 1.0, { it.hrvMs }),
    RESTING_HR(30, 2.0, 1.0, { it.restingHr }),
    BREATHING_RATE(30, 0.5, 0.1, { it.respiratoryRate }),
    SLEEPING_HR(30, 2.0, 1.0, { it.sleepingHeartRate?.lowest }),

    /** Average SpO2 in per cent; from the Google Health API only. */
    OXYGEN_SATURATION(30, 0.5, 0.1, { it.oxygenSaturation }),

    /** Skin temperature relative to the watch app's baseline, in degrees Celsius; from the Google Health API only. */
    SKIN_TEMPERATURE(30, 0.2, 0.1, { it.skinTemperature }),
    ;

    /** [value] at the resolution it is shown at, rounding halves up as the display does. */
    fun rounded(value: Double): Double = Math.round(value / step) / (1.0 / step)
}

/**
 * The range a single night's value usually falls in: the 10th to 90th percentile of the athlete's own
 * nights in the [NightlyMetric.windowDays] days before, placed so that four new nights in five fall inside
 * ([limitForNext]).
 * Values move in steps (whole beats, tenths of a breath), so the range is at least
 * [NightlyMetric.minHalfWidth] either side of the median.
 *
 * Single nights are noisy. Readiness judges HRV on its 7-day average against a much narrower band (the
 * smallest worthwhile change), which suits a trend but would flag one normal night in three.
 */
data class NightlyRange(val low: Double, val high: Double, val nights: Int, val metric: NightlyMetric? = null) {
    /** Where [value] falls, compared at the metric's display resolution. */
    fun standing(value: Double): RangeStanding {
        val shown = metric?.rounded(value) ?: value
        return when {
            shown < low -> RangeStanding.BELOW
            shown > high -> RangeStanding.ABOVE
            else -> RangeStanding.IN_RANGE
        }
    }

    companion object {
        /** Nights needed before a range is shown. */
        const val MIN_NIGHTS = 14

        private const val LOW_QUANTILE = 0.1
        private const val HIGH_QUANTILE = 0.9

        /** The range for the night of [date], from the nights before it; null with fewer than [MIN_NIGHTS]. */
        fun of(nights: List<Night>, metric: NightlyMetric, date: LocalDate): NightlyRange? {
            val values = valuesBefore(nights, metric, date).sorted()
            if (values.size < MIN_NIGHTS) return null
            val median = quantile(values, 0.5)
            return NightlyRange(
                low = metric.rounded(minOf(limitForNext(values, LOW_QUANTILE), median - metric.minHalfWidth)),
                high = metric.rounded(maxOf(limitForNext(values, HIGH_QUANTILE), median + metric.minHalfWidth)),
                nights = values.size,
                metric = metric,
            )
        }

        /**
         * How many nights the range for the night of [date] draws on: the nights before it in the window, not
         * the night itself. The range shows once this reaches [MIN_NIGHTS].
         */
        fun nightsBefore(nights: List<Night>, metric: NightlyMetric, date: LocalDate): Int = valuesBefore(nights, metric, date).size

        private fun valuesBefore(nights: List<Night>, metric: NightlyMetric, date: LocalDate): List<Double> {
            val from = date.minusDays(metric.windowDays)
            return nights.filter { it.date < date && it.date >= from }.mapNotNull(metric.value)
        }

        /** Linear interpolation between the closest ranks of [sorted]. */
        internal fun quantile(sorted: List<Double>, q: Double): Double = at(sorted, q * (sorted.size - 1))

        /**
         * The value that the next one falls below with probability [q], given [sorted] earlier ones. A new value is
         * as likely to land in any of the n + 1 gaps between, below and above n earlier ones, so it takes rank
         * q (n + 1). A plain [quantile] describes the earlier values and lies further in: a range between its 10th and
         * 90th percentiles holds only 70 % of new nights with 14 to go by, 74 % with 30 and 78 % with 60.
         */
        internal fun limitForNext(sorted: List<Double>, q: Double): Double =
            at(sorted, (q * (sorted.size + 1) - 1).coerceIn(0.0, sorted.size - 1.0))

        private fun at(sorted: List<Double>, position: Double): Double {
            val below = floor(position).toInt()
            val above = minOf(below + 1, sorted.size - 1)
            return sorted[below] + (sorted[above] - sorted[below]) * (position - below)
        }
    }
}
