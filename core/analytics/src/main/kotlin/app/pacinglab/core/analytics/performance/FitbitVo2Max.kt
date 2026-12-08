package app.pacinglab.core.analytics.performance

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.sqrt

/** Fitbit's cardio fitness value of one day with the variance it reports for it (Google Health API). */
data class FitbitDailyVo2Max(val date: LocalDate, val value: Double, val variance: Double)

/**
 * Google Health's cardio fitness score, as its own app shows it, drawn as a [Vo2MaxTrend] so that it sits on the
 * VO2max card like PacingLab's line.
 *
 * The daily value is the state of Fitbit's own Kalman filter: on days without a run the value holds and its
 * variance grows by [PROCESS_VARIANCE_PER_DAY] (exactly, in the owner's 2025-2026 data); the day after a run the
 * value moves and the variance drops. The API keeps only some of the days, so the days between are filled the same
 * way.
 */
object FitbitVo2Max {
    const val PROCESS_VARIANCE_PER_DAY = 0.05

    /** The score on every day from the first value to [until], with its uncertainty; null without values by then. */
    fun trend(days: List<FitbitDailyVo2Max>, until: LocalDate): Vo2MaxTrend? {
        val known = days.filter { !it.date.isAfter(until) && it.value.isFinite() && it.variance >= 0 }.sortedBy { it.date }
        if (known.isEmpty()) return null
        val byDate = known.associateBy { it.date }
        var last = known.first()
        return filled(known.first().date, until) { date ->
            byDate[date]?.let { last = it }
            Vo2MaxDay(date, last.value, sqrt(last.variance + PROCESS_VARIANCE_PER_DAY * ChronoUnit.DAYS.between(last.date, date)))
        }
    }

    /**
     * Without the daily series: Fitbit's value after each run ([points], as Health Connect has them; each is
     * already the filter's estimate after that run), held until the next one. Health Connect carries no
     * uncertainty, so the days have none.
     */
    fun held(points: List<Vo2MaxPoint>, until: LocalDate): Vo2MaxTrend? {
        val known = points.filter { !it.date.isAfter(until) && it.value.isFinite() }.sortedBy { it.date }
        if (known.isEmpty()) return null
        val byDate = known.groupBy { it.date }.mapValues { (_, day) -> day.last().value }
        var last = byDate.getValue(known.first().date)
        return filled(known.first().date, until) { date ->
            byDate[date]?.let { last = it }
            Vo2MaxDay(date, last, 0.0)
        }
    }

    private fun filled(from: LocalDate, until: LocalDate, day: (LocalDate) -> Vo2MaxDay): Vo2MaxTrend {
        val days = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(until) }.map(day).toList()
        return Vo2MaxTrend(days, days.last(), emptyMap())
    }
}
