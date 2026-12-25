package app.pacinglab.feature.today

import app.pacinglab.core.analytics.weather.RunDayBounds
import app.pacinglab.core.analytics.weather.RunTimes
import app.pacinglab.core.data.weather.RunTimeState
import app.pacinglab.core.model.SunTimes
import app.pacinglab.core.model.WeatherCondition
import app.pacinglab.core.model.WeatherReading
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** Made-up forecasts judged for a run, for screenshots. */
internal object SampleRunTimes {
    // A Wednesday in November in Copenhagen (UTC+1), sun from 07:45 to 16:00.
    val zone = ZoneOffset.ofHours(1)
    private val date = LocalDate.of(2026, 11, 18)

    private fun at(time: String, day: LocalDate = date): Instant = day.atTime(LocalTime.parse(time)).toInstant(zone)

    /** Two days of cloud and light wind, changed hour by hour by [change], which gets the hours since midnight. */
    fun ready(
        minutes: Long,
        now: String = "07:10",
        work: Pair<LocalTime, LocalTime>? = null,
        ranToday: Boolean = false,
        outdated: Boolean = false,
        change: (Int, WeatherReading) -> WeatherReading = { _, r -> r },
    ): RunTimeState.Ready {
        val readings = (0 until 48).map { h ->
            change(
                h,
                WeatherReading(
                    time = at("00:00").plusSeconds(h * 3600L),
                    condition = WeatherCondition.CLOUDY,
                    temperature = 8.0,
                    apparentTemperature = 6.0,
                    dewPoint = 5.0,
                    windSpeed = 4.0,
                    windGusts = 8.0,
                    precipitation = 0.0,
                    precipitationChance = 0,
                    daylight = h % 24 in 8..15,
                    groundTemperature = 6.0,
                    snowDepth = 0.0,
                ),
            )
        }
        val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        val times = RunTimes.of(
            readings = readings,
            sun = listOf(date, date.plusDays(1)).map { SunTimes(at("07:45", it), at("16:00", it)) },
            length = Duration.ofMinutes(minutes),
            now = at(now),
            zone = zone,
            today = RunDayBounds.of(date, null, weekend, null, zone),
            tomorrow = RunDayBounds.of(date.plusDays(1), null, weekend, null, zone),
            work = work,
            ranToday = ranToday,
            sharpest = LocalTime.of(17, 0),
        )
        return RunTimeState.Ready(times, outdated, at("05:40"))
    }

    fun WeatherReading.wet(mm: Double, chance: Int) = copy(
        condition = WeatherCondition.RAIN,
        precipitation = mm,
        precipitationChance = chance,
    )
}
