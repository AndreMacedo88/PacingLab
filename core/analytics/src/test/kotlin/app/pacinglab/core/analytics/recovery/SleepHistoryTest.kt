package app.pacinglab.core.analytics.recovery

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEmpty
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import kotlin.random.Random

class SleepHistoryTest {
    private val first = LocalDate.of(2026, 1, 10)
    private val random = Random(7)

    /** 150 days of nights between 5 and 9 hours long, with every eighth night or so missing and one gap of three weeks. */
    private val nights = (0L until 150L).filter { it !in 60L..80L && random.nextInt(8) > 0 }.map { day ->
        val date = first.plusDays(day)
        val end = Instant.parse("${date}T05:00:00Z").plusSeconds(random.nextLong(4 * 3600L))
        val asleep = 5 * 3_600_000L + random.nextLong(4 * 3_600_000L)
        Night(date, end.minusMillis(asleep), end, asleep, emptyMap(), null, null, null, SleepContinuity(random.nextLong(3_600_000L), 1))
    }

    @Test
    fun `every morning's values are those worked out from the whole history`() {
        val history = SleepHistory.of(nights.shuffled(random))

        assertThat(history.nights).isEqualTo(nights)
        assertThat(history.needs).isEqualTo(nights.associate { it.date to SleepScore.need(nights, it.date) })
        assertThat(history.debts).isNotEmpty()
        assertThat(history.debts).isEqualTo(
            nights.mapNotNull { night -> SleepDebt.of(nights, history.needs, night.date)?.let { night.date to it } }.toMap(),
        )
        assertThat(history.health).isNotEmpty()
        assertThat(history.health).isEqualTo(
            nights.mapNotNull { night -> SleepHealth.of(nights, history.needs, night.date)?.let { night.date to it } }.toMap(),
        )
    }
}
