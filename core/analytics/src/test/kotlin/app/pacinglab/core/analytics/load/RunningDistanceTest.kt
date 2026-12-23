package app.pacinglab.core.analytics.load

import app.pacinglab.core.model.Sport
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class RunningDistanceTest {
    private val monday = LocalDate.of(2026, 11, 16)

    /** A run of [minutes] that starts at [startMinute] of the day. */
    private fun run(date: LocalDate, km: Double, startMinute: Long = 600, minutes: Long = 40, sport: Sport = Sport.RUN) = WorkoutLoad(
        workoutId = "$date-$startMinute",
        date = date,
        durationMillis = minutes * 60_000,
        scores = null,
        sport = sport,
        distanceMeters = km * 1_000,
        end = Instant.parse("${date}T00:00:00Z").plusSeconds((startMinute + minutes) * 60),
    )

    @Test
    fun `a run is held against the longest of the 30 days before it`() {
        val loads = listOf(
            run(monday.minusDays(31), 20.0),
            run(monday.minusDays(30), 10.0),
            run(monday.minusDays(7), 8.0),
            run(monday, 11.5),
            run(monday.plusDays(2), 12.0),
        )

        val checks = RunningDistance.checks(RunningDistance.outings(loads))

        assertThat(checks.map { it.longestBeforeKm }).containsExactly(null, 20.0, 20.0, 10.0, 11.5)
        assertThat(checks.map { it.above }).containsExactly(false, false, false, true, false)
        assertThat(checks[3].increase!!).isCloseTo(0.15, 1e-9)
    }

    @Test
    fun `ten percent more is still within the limit`() {
        val checks = RunningDistance.checks(RunningDistance.outings(listOf(run(monday.minusDays(7), 10.0), run(monday, 11.0))))

        assertThat(checks.last().above).isFalse()
    }

    @Test
    fun `recordings less than 15 minutes apart are one run`() {
        val warmUp = run(monday, 2.0, startMinute = 600, minutes = 12)
        val reps = run(monday, 5.0, startMinute = 626, minutes = 30)
        val evening = run(monday, 4.0, startMinute = 671, minutes = 25)

        val outings = RunningDistance.outings(listOf(evening, reps, warmUp))

        assertThat(outings.map { it.km }).containsExactly(7.0, 4.0)
    }

    @Test
    fun `weeks hold their distance, longest run and the largest jump`() {
        val loads = listOf(
            run(monday.minusDays(10), 8.0),
            run(monday.minusDays(6), 10.0),
            run(monday, 6.0),
            run(monday.plusDays(1), 12.0),
            run(monday.plusDays(3), 15.0),
            run(monday.plusDays(3), 30.0, startMinute = 900, sport = Sport.RIDE),
        )

        val running = RunningDistance.of(loads, until = monday.plusDays(4), count = 3)

        assertThat(running.weeks).hasSize(3)
        val (week, before, earlier) = running.weeks
        assertThat(week.km).isCloseTo(33.0, 1e-9)
        assertThat(week.longestKm!!).isCloseTo(15.0, 1e-9)
        // 15 after 12 is the larger step (25 %) than 12 after 10 (20 %).
        assertThat(week.spike).isNotNull()
        assertThat(week.spike!!.run.date).isEqualTo(monday.plusDays(3))
        assertThat(before.spike!!.increase!!).isCloseTo(0.25, 1e-9)
        assertThat(earlier.km).isCloseTo(8.0, 1e-9)
        assertThat(earlier.spike).isNull()
        assertThat(earlier.compared).isFalse()
        assertThat(before.compared).isTrue()
        assertThat(running.longestKm!!).isCloseTo(15.0, 1e-9)
        assertThat(running.limitKm!!).isCloseTo(16.5, 1e-9)
    }

    @Test
    fun `after a month without running there is no limit`() {
        val running = RunningDistance.of(listOf(run(monday.minusDays(45), 12.0)), until = monday, count = 1)

        assertThat(running.longestKm).isNull()
        assertThat(running.limitKm).isNull()
        assertThat(running.weeks.single().longestKm).isNull()
    }
}
