package app.pacinglab.core.analytics.recovery

import java.time.LocalDate

/**
 * Mornings that look like an illness: two or more vitals outside their range the way an infection moves them
 * ([Vitals.illness]) on two or more mornings in a row. An illness lasts days, while a single such morning comes up
 * by chance or after a hard day (each vital leaves its range on a fifth of nights). Counting any two vitals
 * outside on a single morning ([Vitals.alert]) picked about a quarter of ordinary nights, and picked them by the
 * very signals that training moves.
 */
object IllnessSigns {
    /** Signs that come back within this many days belong to the same illness. */
    const val SAME_ILLNESS_DAYS = 7L

    /** How far back the start of an illness is looked for. */
    private const val LOOK_BACK_DAYS = 60L

    /**
     * The mornings from the day before [from] on that look like an illness, every morning of a run. The latest
     * morning waits for the next to join a run.
     */
    fun mornings(nights: List<Night>, from: LocalDate): Set<LocalDate> {
        val first = from.minusDays(1)
        val unwell = nights.map { it.date }.filter { it >= first && Vitals.of(nights, it)?.illness == true }.toSet()
        return unwell.filter { it.minusDays(1) in unwell || it.plusDays(1) in unwell }.toSet()
    }

    /** The first morning of the illness that [morning] is part of; null when [morning] does not look like one. */
    fun since(nights: List<Night>, morning: LocalDate): LocalDate? {
        val known = nights.filter { it.date <= morning }
        val mornings = mornings(known, morning.minusDays(LOOK_BACK_DAYS))
        if (morning !in mornings) return null
        return mornings.sortedDescending().reduce { since, earlier ->
            if (earlier >= since.minusDays(SAME_ILLNESS_DAYS)) earlier else since
        }
    }
}
