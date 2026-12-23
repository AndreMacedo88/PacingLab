package app.pacinglab.core.analytics.load

import java.time.LocalDate

/**
 * The athlete's usual range of weekly load: from 0.8 to 1.3 times the load of a usual week at the current
 * fitness (7 x fitness, the chronic load). The limits are those of the acute to chronic workload ratio
 * (Gabbett 2016), used here only to say what is usual: the ratio does not hold up as a predictor of injury
 * (Impellizzeri 2020), so the band is a description and no target. A lasting stay below it lets fitness fall.
 *
 * @property fitness fitness on the Monday the week starts.
 */
data class LoadBand(val weekStart: LocalDate, val fitness: Double, val low: Double, val high: Double)

object WeeklyTargets {
    const val LOW_RATIO = 0.8
    const val HIGH_RATIO = 1.3

    /** Fitness below this (a stress score of 5 a day) gives no band: there is no habit to build on. */
    const val MIN_FITNESS = 5.0

    /** The load band of each of [weeks] (Mondays), from the fitness model [series]; weeks before it have none. */
    fun loadBands(series: List<FormDay>, weeks: List<LocalDate>): Map<LocalDate, LoadBand> {
        val byDate = series.associateBy { it.date }
        return weeks.mapNotNull { monday ->
            // Fitness at the start of the week: the end of the Sunday before.
            val fitness = byDate[monday.minusDays(1)]?.fitness ?: return@mapNotNull null
            if (fitness < MIN_FITNESS) return@mapNotNull null
            monday to LoadBand(monday, fitness, LOW_RATIO * 7 * fitness, HIGH_RATIO * 7 * fitness)
        }.toMap()
    }
}
