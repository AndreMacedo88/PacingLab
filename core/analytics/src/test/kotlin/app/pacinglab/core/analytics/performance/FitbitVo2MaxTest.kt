package app.pacinglab.core.analytics.performance

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.math.sqrt

class FitbitVo2MaxTest {
    private val start = LocalDate.of(2026, 9, 1)

    @Test
    fun `the score holds between the days the API kept, its variance growing`() {
        val daily = listOf(
            FitbitDailyVo2Max(start, 52.0, 1.0),
            FitbitDailyVo2Max(start.plusDays(4), 53.0, 0.5),
        )

        val trend = FitbitVo2Max.trend(daily, until = start.plusDays(10))!!

        assertThat(trend.days.map { it.value }).containsExactly(52.0, 52.0, 52.0, 52.0, 53.0, 53.0, 53.0, 53.0, 53.0, 53.0, 53.0)
        assertThat(trend.days[3].sd).isCloseTo(sqrt(1.0 + 3 * 0.05), 1e-12)
        assertThat(trend.current.date).isEqualTo(start.plusDays(10))
        assertThat(trend.current.sd).isCloseTo(sqrt(0.5 + 6 * 0.05), 1e-12)
        assertThat(trend.change(4)!!).isCloseTo(0.0, 1e-12)
    }

    @Test
    fun `days after the last one asked for are left out`() {
        val daily = listOf(FitbitDailyVo2Max(start.plusDays(5), 52.0, 1.0))

        assertThat(FitbitVo2Max.trend(daily, until = start)).isNull()
    }

    @Test
    fun `without the daily series each run's value holds until the next, with no uncertainty`() {
        val points = listOf(
            Vo2MaxPoint(start, 54.0, Vo2MaxSource.FITBIT),
            Vo2MaxPoint(start.plusDays(2), 55.0, Vo2MaxSource.FITBIT),
        )

        val trend = FitbitVo2Max.held(points, until = start.plusDays(3))!!

        assertThat(trend.days.map { it.value }).containsExactly(54.0, 54.0, 55.0, 55.0)
        assertThat(trend.current.sd).isEqualTo(0.0)
    }
}
