package app.pacinglab.core.analytics.recovery

import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Random

class IllnessSignsTest {
    private val first = LocalDate.of(2026, 3, 2)

    private fun night(date: LocalDate, hrv: Double, restingHr: Double, breathing: Double = 14.0): Night {
        val end = date.atTime(6, 30).toInstant(ZoneOffset.UTC)
        val asleep = Duration.ofMinutes(470)
        return Night(date, end.minus(asleep), end, asleep.toMillis(), emptyMap(), hrv, restingHr, breathing)
    }

    /**
     * Ordinary nights but for the days of [ill] (HRV down, resting heart rate up) and of [fresh] (the other way). Each
     * ill night is a little further out than the one before, because earlier ones widen the usual range.
     */
    private fun nights(days: Int, ill: Set<Int> = emptySet(), fresh: Set<Int> = emptySet()): List<Night> {
        val random = Random(7)
        return List(days) { i ->
            val date = first.plusDays(i.toLong())
            when (i) {
                in ill -> night(date, hrv = 60.0 - i, restingHr = 32.0 + i)
                in fresh -> night(date, hrv = 90.0, restingHr = 44.0)
                else -> night(date, hrv = 58.0 + random.nextInt(5), restingHr = 49.0 + random.nextInt(3))
            }
        }
    }

    private fun day(i: Int): LocalDate = first.plusDays(i.toLong())

    @Test
    fun `the first unwell morning waits, the second is an illness since the first`() {
        assertThat(IllnessSigns.since(nights(31, ill = setOf(30)), day(30))).isNull()
        assertThat(IllnessSigns.since(nights(32, ill = setOf(30, 31)), day(31))).isEqualTo(day(30))
    }

    @Test
    fun `an ordinary morning, or vitals out the healthy way, are none`() {
        assertThat(IllnessSigns.since(nights(33, ill = setOf(30, 31)), day(32))).isNull()
        assertThat(IllnessSigns.since(nights(32, fresh = setOf(30, 31)), day(31))).isNull()
        assertThat(IllnessSigns.mornings(nights(32, fresh = setOf(30, 31)), first)).isEmpty()
    }

    @Test
    fun `later nights do not make an earlier morning an illness`() {
        assertThat(IllnessSigns.since(nights(32, ill = setOf(30, 31)), day(30))).isNull()
    }

    @Test
    fun `signs back within a week belong to the same illness, later ones to a new one`() {
        assertThat(IllnessSigns.since(nights(38, ill = setOf(30, 31, 36, 37)), day(37))).isEqualTo(day(30))
        assertThat(IllnessSigns.since(nights(42, ill = setOf(30, 31, 40, 41)), day(41))).isEqualTo(day(40))
    }

    @Test
    fun `a lone unwell morning does not tie two illnesses together`() {
        assertThat(IllnessSigns.since(nights(43, ill = setOf(30, 31, 36, 41, 42)), day(42))).isEqualTo(day(41))
    }

    @Test
    fun `every morning of a run counts, also the one before the first day asked for`() {
        assertThat(IllnessSigns.mornings(nights(40, ill = setOf(30, 31, 32)), day(31)))
            .containsExactlyInAnyOrder(day(30), day(31), day(32))
    }
}
