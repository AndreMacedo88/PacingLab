package app.pacinglab.core.analytics.load

import app.pacinglab.core.model.Sport
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** One run as the athlete ran it, joined from its recordings when only a short pause lies between them. */
data class Outing(val date: LocalDate, val km: Double, internal val end: Instant? = null)

/**
 * A run against the longest one of the [RunningDistance.WINDOW_DAYS] days before it.
 *
 * @property longestBeforeKm null without a run in those days: there is nothing to compare with.
 */
data class RunCheck(val run: Outing, val longestBeforeKm: Double?) {
    /** How much longer the run was than the longest before it, as a share of that one; negative when shorter. */
    val increase: Double? get() = longestBeforeKm?.let { run.km / it - 1 }

    /** True when the run was more than [RunningDistance.MAX_INCREASE] longer than any in the days before. */
    val above: Boolean get() = longestBeforeKm != null && run.km > longestBeforeKm * (1 + RunningDistance.MAX_INCREASE)
}

/**
 * The running of a calendar week (Monday to Sunday).
 *
 * @property longestKm its longest run; null in a week without running.
 * @property spike the run that went furthest beyond the longest of the days before it, among those that were
 *   more than [RunningDistance.MAX_INCREASE] longer; null when none was.
 * @property compared whether any run of the week had one before it to be compared with.
 */
data class RunningWeek(val weekStart: LocalDate, val km: Double, val longestKm: Double?, val spike: RunCheck?, val compared: Boolean)

/**
 * Running distance: the weeks, and the longest run that the next one is held against.
 *
 * @property weeks newest first.
 * @property longestKm the longest run of the last [RunningDistance.WINDOW_DAYS] days, today included.
 */
data class RunningDistance(val weeks: List<RunningWeek>, val longestKm: Double?) {
    /** The distance up to which the next run is no more than [MAX_INCREASE] longer than the longest recent one. */
    val limitKm: Double? get() = longestKm?.let { it * (1 + MAX_INCREASE) }

    /**
     * What a single run may add is the one distance rule with good evidence: among 5,205 runners followed over
     * 588,071 sessions, runs more than 10 % longer than the longest of the 30 days before came with 1.5 to 2.3
     * times the rate of overuse injuries, whereas the change from week to week was not linked to them (Schuster
     * Brandt Frandsen 2025). It is an observation, not a trial, so the check marks runs and forbids nothing.
     */
    companion object {
        const val WINDOW_DAYS = 30L
        const val MAX_INCREASE = 0.1

        /** Recordings with less than this between them are one run, as in the study. */
        val MAX_PAUSE: Duration = Duration.ofMinutes(15)

        /** The last [count] weeks up to the one holding [until], and the longest recent run, from the runs in [loads]. */
        fun of(loads: List<WorkoutLoad>, until: LocalDate, count: Int): RunningDistance {
            val checks = checks(outings(loads).filter { it.date <= until })
            val lastMonday = until.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val byWeek = checks.groupBy { it.run.date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
            return RunningDistance(
                weeks = List(count) { i ->
                    val monday = lastMonday.minusWeeks(i.toLong())
                    val week = byWeek[monday].orEmpty()
                    RunningWeek(
                        weekStart = monday,
                        km = week.sumOf { it.run.km },
                        longestKm = week.maxOfOrNull { it.run.km },
                        spike = week.filter { it.above }.maxByOrNull { it.increase!! },
                        compared = week.any { it.longestBeforeKm != null },
                    )
                },
                longestKm = checks.filter { it.run.date > until.minusDays(WINDOW_DAYS) }.maxOfOrNull { it.run.km },
            )
        }

        /** The runs with a distance in [loads], oldest first, those with only a short pause between them joined. */
        fun outings(loads: List<WorkoutLoad>): List<Outing> {
            val runs = loads.filter { it.sport == Sport.RUN && (it.distanceMeters ?: 0.0) > 0 }
                .sortedWith(compareBy({ it.date }, { it.end ?: Instant.MIN }))
            val outings = mutableListOf<Outing>()
            for (run in runs) {
                val km = run.distanceMeters!! / 1_000
                val before = outings.lastOrNull()
                val start = run.end?.minusMillis(run.durationMillis)
                if (before?.end != null && start != null && Duration.between(before.end, start) < MAX_PAUSE) {
                    outings[outings.lastIndex] = before.copy(km = before.km + km, end = maxOf(before.end, run.end))
                } else {
                    outings += Outing(run.date, km, run.end)
                }
            }
            return outings
        }

        /** Each of [outings] (oldest first) against the longest of the [WINDOW_DAYS] days before it. */
        fun checks(outings: List<Outing>): List<RunCheck> = outings.mapIndexed { i, run ->
            val from = run.date.minusDays(WINDOW_DAYS)
            RunCheck(run, outings.subList(0, i).filter { it.date >= from }.maxOfOrNull { it.km })
        }
    }
}
