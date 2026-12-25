package app.pacinglab.core.analytics.weather

import app.pacinglab.core.analytics.recovery.SleepTiming
import app.pacinglab.core.analytics.recovery.SleepWindow
import app.pacinglab.core.model.SunTimes
import app.pacinglab.core.model.WeatherCondition
import app.pacinglab.core.model.WeatherReading
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsOnly
import assertk.assertions.isCloseTo
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class RunTimesTest {
    // A Tuesday in December in Copenhagen, up at 07:00 and asleep by 23:00.
    private val zone = ZoneOffset.ofHours(1)
    private val date = LocalDate.of(2026, 12, 8)
    private val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    private fun at(time: String, day: LocalDate = date): Instant = day.atTime(LocalTime.parse(time)).toInstant(zone)

    private fun clock(time: Instant): String = time.atOffset(zone).toLocalTime().toString()

    /** Two dry, calm and mild days from midnight, changed hour by hour by [change], which gets the hours since then. */
    private fun forecast(change: (Int, WeatherReading) -> WeatherReading = { _, r -> r }): List<WeatherReading> = (0 until 48).map { h ->
        change(
            h,
            WeatherReading(
                time = at("00:00").plusSeconds(h * 3600L),
                condition = WeatherCondition.CLOUDY,
                temperature = 8.0,
                apparentTemperature = 6.0,
                dewPoint = 5.0,
                windSpeed = 3.0,
                windGusts = 6.0,
                precipitation = 0.0,
                precipitationChance = 0,
                daylight = h % 24 in 8..15,
                groundTemperature = 6.0,
                snowDepth = 0.0,
            ),
        )
    }

    private val sun = listOf(date, date.plusDays(1)).map { SunTimes(at("08:30", it), at("15:40", it)) }

    private fun times(
        readings: List<WeatherReading> = forecast(),
        minutes: Long = 45,
        now: String = "06:30",
        work: Pair<LocalTime, LocalTime>? = null,
        preferDaylight: Boolean = true,
        ranToday: Boolean = false,
        sharpest: LocalTime? = null,
    ): RunTimes = RunTimes.of(
        readings = readings,
        sun = sun,
        length = Duration.ofMinutes(minutes),
        now = at(now),
        zone = zone,
        today = RunDayBounds.of(date, null, weekend, null, zone),
        tomorrow = RunDayBounds.of(date.plusDays(1), null, weekend, null, zone),
        work = work,
        preferDaylight = preferDaylight,
        ranToday = ranToday,
        sharpest = sharpest,
    )

    private fun RunDay.hours(): Pair<String, String>? = window?.let { (from, to) -> clock(from) to clock(to) }

    @Test
    fun `a calm dry day leaves any time in daylight`() {
        val day = times().shown

        assertThat(day.date).isEqualTo(date)
        assertThat(day.best!!.level).isEqualTo(RunLevel.GOOD)
        assertThat(day.anyTime).isTrue()
        // Light from half an hour before sunrise to half an hour after sunset.
        assertThat(day.hours()).isEqualTo("08:00" to "16:00")
        // The day runs from an hour after waking to two hours before falling asleep.
        assertThat(clock(day.moments.first().start)).isEqualTo("08:00")
        assertThat(clock(day.moments.last().end)).isEqualTo("21:00")
    }

    @Test
    fun `the length decides which gap in the rain will do`() {
        // Dry from 10 to 11 and from 13 to 15; rain otherwise, lightest at noon.
        val showers = forecast { h, r ->
            when (h) {
                10, 13, 14 -> r
                12 -> r.copy(condition = WeatherCondition.RAIN, precipitation = 0.4, precipitationChance = 50)
                else -> r.copy(condition = WeatherCondition.RAIN, precipitation = 1.6, precipitationChance = 80)
            }
        }

        val short = times(showers, minutes = 60).today
        assertThat(short.best!!.level).isEqualTo(RunLevel.GOOD)
        assertThat(short.slots.filter { it.level == RunLevel.GOOD }.map { clock(it.start) })
            .containsExactly("10:00", "13:00", "13:15", "13:30", "13:45", "14:00")

        assertThat(times(showers, minutes = 120).today.hours()).isEqualTo("13:00" to "15:00")

        val long = times(showers, minutes = 180).today
        assertThat(long.hours()).isEqualTo("12:00" to "15:00")
        assertThat(long.best!!.concerns).containsOnly(RunConcern.RAIN to RunLevel.FAIR)
        assertThat(long.best.rain).isCloseTo(0.4, 1e-9)
        assertThat(long.anyTime).isFalse()
    }

    @Test
    fun `a slot is as bad as its worst quarter on each condition`() {
        val gusty = forecast { h, r -> if (h == 12) r.copy(windSpeed = 8.4, windGusts = 17.2) else r }
        val day = times(gusty, minutes = 60).today

        val across = day.slots.single { clock(it.start) == "11:15" }
        assertThat(across.concerns).containsOnly(RunConcern.WIND to RunLevel.POOR)
        assertThat(across.windSpeed).isEqualTo(8.4)
        assertThat(day.slots.single { clock(it.start) == "11:00" }.level).isEqualTo(RunLevel.GOOD)
        assertThat(day.best!!.level).isEqualTo(RunLevel.GOOD)
    }

    @Test
    fun `wind is judged in the whole metres per second shown`() {
        fun level(speed: Double) =
            times(forecast { _, r -> r.copy(windSpeed = speed, windGusts = null) }).today.best!!.concerns[RunConcern.WIND]

        assertThat(level(6.4)).isNull()
        assertThat(level(6.5)).isEqualTo(RunLevel.FAIR)
        assertThat(level(10.4)).isEqualTo(RunLevel.FAIR)
        assertThat(level(10.5)).isEqualTo(RunLevel.POOR)
    }

    @Test
    fun `no run covers thunder or the half hour after it`() {
        val storm = forecast { h, r -> if (h == 12) r.copy(condition = WeatherCondition.THUNDERSTORM) else r }
        val day = times(storm, minutes = 30).today

        assertThat(day.moments.filter { it.closed == RunClosed.THUNDER }.map { clock(it.start) })
            .containsExactly("12:00", "12:15", "12:30", "12:45", "13:00", "13:15")
        assertThat(day.slots.none { it.end > at("12:00") && it.start < at("13:30") }).isTrue()
    }

    @Test
    fun `frozen ground is icy after rain and white after snow`() {
        fun concerns(falling: WeatherCondition, ground: Double) = times(
            forecast { h, r ->
                val night = if (h == 3) r.copy(condition = falling, precipitation = 1.0) else r
                night.copy(groundTemperature = ground)
            },
        ).today.moments.first { clock(it.start) == "10:00" }.concerns

        assertThat(concerns(WeatherCondition.RAIN, -0.5)).containsOnly(RunConcern.ICE to RunLevel.POOR)
        assertThat(concerns(WeatherCondition.RAIN, 0.5)).isEmpty()
        assertThat(concerns(WeatherCondition.SNOW, -0.5)).containsOnly(RunConcern.SNOW to RunLevel.FAIR)
        assertThat(concerns(WeatherCondition.CLOUDY, -0.5)).containsOnly(RunConcern.ICE to RunLevel.POOR)
    }

    @Test
    fun `heat sends a summer run to the cool of the morning`() {
        // 14 degrees at night, 21 at eight, 30 in the afternoon: WBGT from 21 at eight to 27.
        val summer = forecast { h, r ->
            val warmth = 14.0 + 16.0 * (1 - kotlin.math.abs(h % 24 - 15) / 12.0).coerceAtLeast(0.0)
            r.copy(temperature = warmth, apparentTemperature = warmth, dewPoint = 13.0)
        }
        val day = times(summer, preferDaylight = false).today

        assertThat(clock(day.best!!.start)).isEqualTo("08:00")
        assertThat(day.best.concerns[RunConcern.HEAT]).isEqualTo(RunLevel.FAIR)
        assertThat(day.moments.first { clock(it.start) == "15:00" }.concerns[RunConcern.HEAT]).isEqualTo(RunLevel.POOR)
    }

    @Test
    fun `working hours count on working days only`() {
        val work = LocalTime.of(8, 0) to LocalTime.of(16, 0)
        val day = times(work = work).today

        assertThat(clock(day.slots.first().start)).isEqualTo("16:00")
        // Every time left is dark, so the dark decides nothing; those before 19:00 leave four hours before sleep.
        assertThat(day.best!!.concerns).containsOnly(RunConcern.DARK to RunLevel.FAIR)
        assertThat(day.hours()).isEqualTo("16:00" to "19:00")

        val bounds = RunDayBounds.of(LocalDate.of(2026, 12, 12), null, weekend, null, zone)
        assertThat(bounds.working).isFalse()
    }

    @Test
    fun `near bedtime is fair and the dark is good to those who do not mind it`() {
        val late = times(now = "18:50", preferDaylight = false).today

        assertThat(late.best!!.concerns).containsOnly(RunConcern.BEDTIME to RunLevel.FAIR)
        assertThat(clock(late.slots.last().end)).isEqualTo("21:00")
        assertThat(times(now = "16:05", preferDaylight = false).today.best!!.level).isEqualTo(RunLevel.GOOD)
    }

    @Test
    fun `tomorrow is shown once today is over or has had its run`() {
        val evening = times(now = "20:20")
        assertThat(evening.today.best).isNull()
        assertThat(evening.shown.date).isEqualTo(date.plusDays(1))

        assertThat(times(ranToday = true).shown.date).isEqualTo(date.plusDays(1))
        assertThat(times(now = "20:05").shown.date).isEqualTo(date)
    }

    @Test
    fun `a better tomorrow is named next to today`() {
        val wetToday = forecast { h, r -> if (h < 24) r.copy(condition = WeatherCondition.RAIN, precipitation = 2.0) else r }
        val times = times(wetToday)

        assertThat(times.shown.date).isEqualTo(date)
        assertThat(times.shown.best!!.level).isEqualTo(RunLevel.POOR)
        assertThat(times.betterTomorrow).isNotNull()
        assertThat(times().betterTomorrow).isNull()
        assertThat(times(wetToday, ranToday = true).betterTomorrow).isNull()
    }

    @Test
    fun `the sharpest hours only break ties`() {
        val afternoon = LocalTime.of(17, 30)

        // On a day without a difference, the last run that ends in the light.
        assertThat(clock(times(sharpest = afternoon).today.best!!.end)).isEqualTo("16:00")
        // A windier afternoon costs more than the hour is worth; one quarter of an hour of it makes no difference.
        val windy = forecast { h, r -> if (h >= 12) r.copy(windSpeed = 6.0) else r }
        assertThat(clock(times(windy, sharpest = afternoon).today.best!!.end)).isEqualTo("12:15")
    }

    @Test
    fun `the day follows the usual sleep before workdays and free days, and last night`() {
        val timing = SleepTiming(
            work = SleepWindow(nights = 20, onset = 10 * 60 + 30, wake = 18 * 60 + 30),
            free = SleepWindow(nights = 8, onset = 12 * 60 + 20, wake = 21 * 60),
            chronotype = null,
            socialJetlagMinutes = null,
        )
        // Friday: up at 06:30 as on workdays, asleep at 00:20 as before free days.
        val friday = RunDayBounds.of(LocalDate.of(2026, 12, 11), timing, weekend, null, zone)

        assertThat(friday.wake).isEqualTo(at("06:30", LocalDate.of(2026, 12, 11)))
        assertThat(friday.asleep).isEqualTo(at("00:20", LocalDate.of(2026, 12, 12)))
    }

    @Test
    fun `the usual length is the median of the last ten runs to the quarter`() {
        fun minutes(vararg values: Long) = values.map(Duration::ofMinutes)

        assertThat(RunTimes.usualLength(emptyList())).isEqualTo(Duration.ofMinutes(45))
        assertThat(RunTimes.usualLength(minutes(52, 38, 65))).isEqualTo(Duration.ofMinutes(45))
        assertThat(RunTimes.usualLength(minutes(60, 60, 60, 60, 60, 60, 60, 60, 60, 60, 15, 15, 15))).isEqualTo(Duration.ofMinutes(60))
        assertThat(RunTimes.usualLength(minutes(4))).isEqualTo(Duration.ofMinutes(15))
        assertThat(RunTimes.usualLength(minutes(290))).isEqualTo(Duration.ofHours(3))
    }

    @Test
    fun `wind costs what Pugh measured`() {
        // Running at 6 m/s through still air costs 7.5 %; wind of that speed at the runner adds as much on a loop.
        assertThat(RunTimes.windCost(10.0)).isCloseTo(7.5, 1e-9)
        assertThat(RunTimes.warmthCost(20.0)).isCloseTo(1.75, 1e-9)
        assertThat(RunTimes.warmthCost(10.0)).isEqualTo(0.0)
        assertThat(RunTimes.warmthCost(4.5)).isCloseTo(1.05, 1e-9)
    }

    @Test
    fun `no run that fits is on a better level than the best, and the window holds it`() = runTest {
        checkAll(200, Arb.list(Arb.int(0..30), 48..48), Arb.list(Arb.int(0..14), 48..48), Arb.int(1..12)) { rain, wind, quarters ->
            val random = forecast { h, r ->
                r.copy(
                    precipitation = (rain[h] - 15).coerceAtLeast(0) / 10.0,
                    precipitationChance = rain[h] * 3,
                    windSpeed = wind[h].toDouble(),
                )
            }
            val day = times(random, minutes = quarters * 15L).today
            val best = checkNotNull(day.best)
            val (from, to) = checkNotNull(day.window)

            assertThat(day.slots.all { it.level >= best.level }).isTrue()
            assertThat(day.slots.all { Duration.between(it.start, it.end) == Duration.ofMinutes(quarters * 15L) }).isTrue()
            assertThat(from <= best.start && best.end <= to).isTrue()
            assertThat(day.slots.filter { it.start >= from && it.end <= to }.all { it.level == best.level }).isTrue()
        }
    }
}
