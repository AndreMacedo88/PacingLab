package app.pacinglab.core.analytics.recovery

import java.time.LocalDate

/**
 * Every night with its sleep score and need, and every morning's sleep health and sleep debt, computed
 * once so that every screen shows the same values.
 *
 * @property nights oldest first.
 */
data class SleepHistory(
    val nights: List<Night>,
    val scores: Map<LocalDate, SleepScore>,
    val needs: Map<LocalDate, Long>,
    val health: Map<LocalDate, SleepHealth> = emptyMap(),
    val debts: Map<LocalDate, SleepDebt> = emptyMap(),
) {
    companion object {
        val EMPTY = SleepHistory(emptyList(), emptyMap(), emptyMap())

        /** The history of [nights]; with [fixedNeedMillis], every night is judged against that need. */
        fun of(nights: List<Night>, fixedNeedMillis: Long? = null): SleepHistory {
            val sorted = nights.sortedBy { it.date }
            val needs = sorted.withRecent(SleepScore.NEED_WINDOW_DAYS + 1) { night, recent ->
                night.date to (fixedNeedMillis ?: SleepScore.need(recent, night.date))
            }.toMap()
            return SleepHistory(
                nights = sorted,
                scores = sorted.associate { it.date to SleepScore.of(it, needs.getValue(it.date)) },
                needs = needs,
                health = SleepHealth.all(sorted, needs),
                debts = SleepDebt.all(sorted, needs),
            )
        }
    }
}

/**
 * Each night of a list in date order with the nights of the [days] days up to and including it, so that working out
 * a moving window stays quick however long the history grows. A morning has one night, so [days] entries hold them all.
 */
internal fun <T> List<Night>.withRecent(days: Long, transform: (night: Night, recent: List<Night>) -> T): List<T> =
    mapIndexed { i, night -> transform(night, subList(maxOf(0, i + 1 - days.toInt()), i + 1)) }
