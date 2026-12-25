package app.pacinglab.core.data.weather

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import app.pacinglab.core.analytics.weather.RunClosed
import app.pacinglab.core.analytics.weather.RunTimes
import app.pacinglab.core.data.repository.AlertnessRepository
import app.pacinglab.core.data.repository.NightRepository
import app.pacinglab.core.data.repository.WorkoutRepository
import app.pacinglab.core.data.testPreferences
import app.pacinglab.core.database.PacingLabDatabase
import app.pacinglab.core.database.store.DailyVitalsStore
import app.pacinglab.core.database.store.MeasurementStore
import app.pacinglab.core.database.store.ReactionTestStore
import app.pacinglab.core.database.store.WorkoutStore
import app.pacinglab.core.model.Coordinates
import app.pacinglab.core.model.DataSource
import app.pacinglab.core.model.RecordingMethod
import app.pacinglab.core.model.SleepSession
import app.pacinglab.core.model.Sport
import app.pacinglab.core.model.Workout
import app.pacinglab.core.model.WorkoutStreams
import app.pacinglab.core.model.WorkoutSummary
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class RunTimeRepositoryTest {
    // A Wednesday in November at a quarter past nine in Copenhagen; the forecast is dry until three in the afternoon.
    private val zone = ZoneOffset.ofHours(1)
    private val today = LocalDate.of(2026, 11, 18)
    private val now = at("09:15")
    private val clock = Clock.fixed(now, zone)

    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), PacingLabDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val preferences = testPreferences()
    private val measurements = MeasurementStore(database)
    private val workouts = WorkoutStore(database)
    private var place: Coordinates? = Coordinates(55.6761, 12.5683)
    private var online = true
    private val repository = nightRepository().let { nights ->
        RunTimeRepository(
            weather = WeatherRepository(service, location, NoCache, clock),
            nights = nights,
            workouts = WorkoutRepository(workouts, preferences),
            alertness = AlertnessRepository(measurements, nights, ReactionTestStore(database), preferences, clock),
            preferences = preferences,
            clock = clock,
        )
    }

    private val service: WeatherService
        get() = object : WeatherService {
            override suspend fun fetch(place: Coordinates): String = if (online) response() else throw IOException("offline")
        }

    private val location: ApproximateLocation
        get() = object : ApproximateLocation {
            override fun permitted() = place != null

            override suspend fun current() = place
        }

    private object NoCache : WeatherCache {
        override suspend fun read(): String? = null

        override suspend fun write(text: String) = Unit
    }

    private fun nightRepository() = NightRepository(measurements, DailyVitalsStore(database), preferences, scope, clock)

    @After
    fun tearDown() {
        // The shared nights must stop reading before their database closes.
        runBlocking { scope.coroutineContext[Job]!!.cancelAndJoin() }
        database.close()
    }

    private fun at(time: String, day: LocalDate = today): Instant = day.atTime(LocalTime.parse(time)).toInstant(zone)

    /** Three days from yesterday's midnight on, with rain that falls from 15:00 to 20:00 today. */
    private fun response(): String {
        val hours = (-24 until 60).map { at("00:00").epochSecond + it * 3600L }

        // The response gives rain with the end of its hour.
        fun row(name: String, value: (Long) -> Number) = "\"$name\": " + hours.map(value)
        val wet = at("16:00").epochSecond..at("20:00").epochSecond
        return """
            {"utc_offset_seconds": 3600,
             "current": {"time": ${now.epochSecond}, "temperature_2m": 8, "weather_code": 3, "wind_speed_10m": 3, "is_day": 1},
             "hourly": {"time": $hours,
               ${row("temperature_2m") { 8 }}, ${row("apparent_temperature") { 6 }}, ${row("dew_point_2m") { 5 }},
               ${row("precipitation") { if (it in wet) 1.5 else 0 }}, ${row("precipitation_probability") { if (it in wet) 90 else 0 }},
               ${row("weather_code") { if (it in wet) 61 else 3 }}, ${row("wind_speed_10m") { 3 }}, ${row("is_day") { 1 }}},
             "daily": {"time": [${at("00:00").epochSecond}],
               "sunrise": [${at("07:45").epochSecond}, ${at("07:47", today.plusDays(1)).epochSecond}],
               "sunset": [${at("16:00").epochSecond}, ${at("15:58", today.plusDays(1)).epochSecond}]}}
        """
    }

    private suspend fun ran(id: String, start: Instant, minutes: Long, sport: Sport = Sport.RUN) = workouts.save(
        Workout(
            id = "hc:$id",
            source = DataSource.HEALTH_CONNECT,
            sourceRecordId = id,
            origin = "watch",
            device = null,
            activity = "running",
            title = null,
            start = start,
            end = start.plus(Duration.ofMinutes(minutes)),
            zoneOffset = zone,
            lastModified = start,
            sport = sport,
            summary = WorkoutSummary(minutes * 60_000, null, 150, 170, hasRoute = false, hasSpeed = false),
            laps = emptyList(),
            segments = emptyList(),
            recordingMethod = RecordingMethod.ACTIVE,
        ),
        WorkoutStreams.EMPTY,
    )

    private suspend fun times(): RunTimes = (repository.observe().first() as RunTimeState.Ready).times

    @Test
    fun `without any data the forecast alone gives today's dry hours`() = runTest {
        val times = times()

        assertThat(times.length).isEqualTo(RunTimes.DEFAULT_LENGTH)
        assertThat(times.shown.date).isEqualTo(today)
        assertThat(times.shown.window).isEqualTo(at("09:15") to at("15:00"))
    }

    @Test
    fun `the length is that of recent runs until one is chosen`() = runTest {
        ran("a", at("17:00", today.minusDays(2)), minutes = 62)
        ran("b", at("17:00", today.minusDays(4)), minutes = 58)
        ran("gym", at("17:00", today.minusDays(3)), minutes = 120, sport = Sport.STRENGTH)
        assertThat(times().length).isEqualTo(Duration.ofMinutes(60))

        preferences.setRunLength(Duration.ofMinutes(90))

        assertThat(times().length).isEqualTo(Duration.ofMinutes(90))
    }

    @Test
    fun `after a run today the card looks at tomorrow, after a gym session it does not`() = runTest {
        ran("gym", at("07:00"), minutes = 60, sport = Sport.STRENGTH)
        assertThat(times().ranToday).isFalse()

        ran("run", at("08:00"), minutes = 40)

        assertThat(times().ranToday).isTrue()
        assertThat(times().shown.date).isEqualTo(today.plusDays(1))
    }

    @Test
    fun `working hours and daylight follow the settings`() = runTest {
        preferences.setSkipWork(true)
        preferences.setWorkingHours(LocalTime.of(9, 0), LocalTime.of(14, 30))

        val day = times().today
        assertThat(day.moments.filter { it.closed == RunClosed.WORK }.maxOf { it.end }).isEqualTo(at("14:30"))
        assertThat(day.slots.first().start).isEqualTo(at("14:30"))

        val dark = day.moments.first { it.start == at("18:00") }
        preferences.setPreferDaylight(false)
        val same = times().today.moments.first { it.start == at("18:00") }
        assertThat(dark.concerns.size - same.concerns.size).isEqualTo(1)
    }

    @Test
    fun `the day ends two hours before the usual time of falling asleep`() = runTest {
        // Asleep from 22:00 to 06:00 for three weeks.
        measurements.saveSleep(
            (0L..20L).map {
                val end = at("06:00", today.minusDays(it))
                SleepSession("s$it", end.minus(Duration.ofHours(8)), end, zone, "watch", emptyList())
            },
        )

        val day = times().today

        assertThat(day.moments.first().start).isEqualTo(at("07:00"))
        assertThat(day.moments.last().end).isEqualTo(at("20:00"))
    }

    @Test
    fun `without a forecast the reason is passed on`() = runTest {
        place = null
        assertThat(repository.observe().first()).isEqualTo(RunTimeState.NoForecast(WeatherState.NeedsLocation))

        place = Coordinates(55.6761, 12.5683)
        online = false
        assertThat(repository.observe().first()).isEqualTo(RunTimeState.NoForecast(WeatherState.NoConnection))
    }
}
