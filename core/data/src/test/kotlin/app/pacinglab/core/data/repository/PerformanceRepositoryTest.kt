package app.pacinglab.core.data.repository

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import app.pacinglab.core.analytics.performance.DanielsGilbert
import app.pacinglab.core.analytics.performance.RaceDistance
import app.pacinglab.core.analytics.performance.RacePredictions
import app.pacinglab.core.analytics.performance.Vo2MaxSource
import app.pacinglab.core.data.testPreferences
import app.pacinglab.core.data.testScope
import app.pacinglab.core.data.weather.PastWeatherService
import app.pacinglab.core.data.weather.SessionWeatherRepository
import app.pacinglab.core.database.PacingLabDatabase
import app.pacinglab.core.database.store.DailyVitalsStore
import app.pacinglab.core.database.store.EffortStore
import app.pacinglab.core.database.store.ExcludedWorkoutStore
import app.pacinglab.core.database.store.MeasurementStore
import app.pacinglab.core.database.store.PhysiologyStore
import app.pacinglab.core.database.store.RaceResultStore
import app.pacinglab.core.database.store.SessionWeatherStore
import app.pacinglab.core.database.store.WorkoutStore
import app.pacinglab.core.model.Coordinates
import app.pacinglab.core.model.DailyVitals
import app.pacinglab.core.model.DataSource
import app.pacinglab.core.model.HeartRateSeries
import app.pacinglab.core.model.Measurement
import app.pacinglab.core.model.MeasurementKind
import app.pacinglab.core.model.PhysiologyEntry
import app.pacinglab.core.model.RaceResult
import app.pacinglab.core.model.RecordingMethod
import app.pacinglab.core.model.Route
import app.pacinglab.core.model.SampleSeries
import app.pacinglab.core.model.Sport
import app.pacinglab.core.model.Workout
import app.pacinglab.core.model.WorkoutStreams
import app.pacinglab.core.model.WorkoutSummary
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isCloseTo
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class PerformanceRepositoryTest {
    private val cest = ZoneOffset.ofHours(2)
    private val now = Instant.parse("2026-10-21T10:00:00Z")
    private lateinit var database: PacingLabDatabase
    private lateinit var workouts: WorkoutStore
    private lateinit var measurements: MeasurementStore
    private lateinit var repository: PerformanceRepository
    private lateinit var excluded: ExcludedWorkoutRepository
    private lateinit var vitals: DailyVitalsStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), PacingLabDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
        workouts = WorkoutStore(database)
        measurements = MeasurementStore(database)
        val physiology = PhysiologyStore(database)
        excluded = ExcludedWorkoutRepository(ExcludedWorkoutStore(database))
        val clock = Clock.fixed(now, cest)
        val preferences = testPreferences()
        val load =
            TrainingLoadRepository(
                workouts,
                physiology,
                NightRepository(measurements, DailyVitalsStore(database), preferences, testScope(), clock),
                preferences,
                EffortRepository(EffortStore(database)),
                excluded,
                clock,
            )
        vitals = DailyVitalsStore(database)
        repository = PerformanceRepository(
            workouts,
            measurements,
            RaceResultStore(database),
            load,
            vitals,
            SessionWeatherRepository(SessionWeatherStore(database), NoWeather, preferences, clock),
            preferences,
            excluded,
            clock,
        )
        runTest { physiology.save(PhysiologyEntry(LocalDate.of(2026, 1, 1), maxHr = 190, thresholdHr = 170, restingHr = 50)) }
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `each method takes its own values, and tests and races join the line of their scale`() = runTest {
        saveSteadyRun("run", Instant.parse("2026-10-20T16:00:00Z"))
        saveFitbit("fitbit-1", Instant.parse("2026-10-20T16:31:00Z"), 55.2)
        repository.saveTest(LocalDate.of(2026, 10, 18), 57.0)
        val race = RaceResult(LocalDate.of(2026, 10, 19), 5_000.0, 20 * 60.0)
        repository.saveRace(race)

        val overview = repository.observeVo2MaxOverview().first()
        val pacingLab = overview.of(Vo2MaxMethod.PACINGLAB)
        val daniels = overview.of(Vo2MaxMethod.DANIELS)
        val google = overview.of(Vo2MaxMethod.GOOGLE)

        assertThat(pacingLab.points.map { it.source }).containsExactly(Vo2MaxSource.TEST, Vo2MaxSource.PACINGLAB)
        // 4.0 m/s at 160 bpm with HRmax 190 and resting 50.
        assertThat(pacingLab.points.single { it.source == Vo2MaxSource.PACINGLAB }.value).isCloseTo(3.5 + 48.0 / (110.0 / 140), 1e-6)
        assertThat(pacingLab.trend).isNotNull()
        assertThat(daniels.points.map { it.source }).containsExactly(Vo2MaxSource.RACE, Vo2MaxSource.DANIELS)
        assertThat(daniels.points.single { it.source == Vo2MaxSource.DANIELS }.value)
            .isCloseTo(DanielsGilbert.cost(240 / DanielsGilbert.shareAtHeartRate(160.0 / 190)), 1e-6)
        assertThat(daniels.points.single { it.source == Vo2MaxSource.RACE }.value).isCloseTo(DanielsGilbert.vdot(5_000.0, 1_200.0)!!, 1e-9)
        // Without the Google Health API, Google's line is Health Connect's value after each run, held.
        assertThat(google.points.map { it.source }).containsExactly(Vo2MaxSource.TEST, Vo2MaxSource.FITBIT)
        assertThat(google.trend!!.current.value).isEqualTo(55.2)
        assertThat(overview.labTests.map { it.value }).containsExactly(57.0)
        assertThat(overview.races).containsExactly(race)
    }

    @Test
    fun `with the Google Health API, Google's line is its daily score and its points its single runs`() = runTest {
        saveFitbit("fitbit-1", Instant.parse("2026-10-14T16:31:00Z"), 55.2)
        vitals.merge(
            listOf(
                DailyVitals(LocalDate.of(2026, 10, 14), runVo2max = 58.0),
                DailyVitals(LocalDate.of(2026, 10, 15), vo2max = 53.1, vo2maxVariance = 0.6),
            ),
        )

        val google = repository.observeVo2Max(Vo2MaxMethod.GOOGLE).first()

        assertThat(google.points.map { it.value }).containsExactly(58.0)
        assertThat(google.trend!!.current.value).isEqualTo(53.1)
        // Six days on from the 15th, the variance has grown by 0.05 a day.
        assertThat(google.trend.current.sd).isCloseTo(sqrt(0.6 + 6 * 0.05), 1e-9)
    }

    @Test
    fun `a run left out of the estimates gives no PacingLab or Daniels value but stays in Google's`() = runTest {
        saveSteadyRun("solo", Instant.parse("2026-10-15T16:00:00Z"))
        saveSteadyRun("social", Instant.parse("2026-10-20T16:00:00Z"))
        saveFitbit("fitbit-solo", Instant.parse("2026-10-15T16:00:00Z"), 55.0)
        saveFitbit("fitbit-social", Instant.parse("2026-10-20T16:00:00Z"), 52.0)

        excluded.setExcluded(listOf("hc:social"), excluded = true)
        val overview = repository.observeVo2MaxOverview().first()

        assertThat(overview.of(Vo2MaxMethod.PACINGLAB).points.map { it.date }).containsExactly(LocalDate.of(2026, 10, 15))
        assertThat(overview.of(Vo2MaxMethod.DANIELS).points.map { it.date }).containsExactly(LocalDate.of(2026, 10, 15))
        assertThat(overview.of(Vo2MaxMethod.GOOGLE).points.map { it.date })
            .containsExactly(LocalDate.of(2026, 10, 15), LocalDate.of(2026, 10, 20))
    }

    @Test
    fun `streams that arrive after the run replace the estimate worked out without them`() = runTest {
        val start = Instant.parse("2026-10-20T16:00:00Z")
        saveSteadyRun("run", start, bpm = 150)
        val first = repository.observeVo2Max(Vo2MaxMethod.PACINGLAB).first().points.single().value

        saveSteadyRun("run", start, bpm = 160)
        val second = repository.observeVo2Max(Vo2MaxMethod.PACINGLAB).first().points.single().value

        assertThat(first).isCloseTo(3.5 + 48.0 / (100.0 / 140), 1e-6)
        assertThat(second).isCloseTo(3.5 + 48.0 / (110.0 / 140), 1e-6)
    }

    @Test
    fun `the screens show the chosen method while predictions keep to Daniels`() = runTest {
        saveSteadyRun("run", Instant.parse("2026-10-20T16:00:00Z"))
        saveFitbit("fitbit-1", Instant.parse("2026-10-20T16:31:00Z"), 55.2)

        val first = repository.observeShownVo2Max().first()
        repository.setMethod(Vo2MaxMethod.GOOGLE)
        val shown = repository.observeShownVo2Max().first()
        val running = repository.observeRunning().first()

        assertThat(first.method).isEqualTo(Vo2MaxMethod.PACINGLAB)
        assertThat(shown.method).isEqualTo(Vo2MaxMethod.GOOGLE)
        assertThat(running.vdot).isEqualTo(repository.observeVo2Max(Vo2MaxMethod.DANIELS).first().trend!!.current.value)
        assertThat(running.predictions.first().potential)
            .isEqualTo(RacePredictions.secondsFromVo2Max(running.vdot!!, RaceDistance.K5.meters))
    }

    @Test
    fun `a deleted test or race is gone`() = runTest {
        val race = RaceResult(LocalDate.of(2026, 10, 19), 10_000.0, 41 * 60.0)
        repository.saveTest(LocalDate.of(2026, 10, 18), 57.0)
        repository.saveRace(race)
        repository.deleteTest(LocalDate.of(2026, 10, 18))
        repository.deleteRace(race)

        val overview = repository.observeVo2MaxOverview().first()

        assertThat(overview.of(Vo2MaxMethod.PACINGLAB).points).isEmpty()
        assertThat(overview.of(Vo2MaxMethod.DANIELS).points).isEmpty()
        assertThat(overview.races).isEmpty()
    }

    private suspend fun saveFitbit(id: String, time: Instant, value: Double) =
        measurements.saveMeasurements(listOf(Measurement(id, MeasurementKind.VO2_MAX, time, cest, value, "com.fitbit.FitbitMobile")))

    /** Twenty minutes at 4.0 m/s and [bpm], one sample a second. */
    private suspend fun saveSteadyRun(id: String, start: Instant, bpm: Int = 160) {
        val n = 20 * 60
        val times = LongArray(n) { start.toEpochMilli() + it * 1_000L }
        workouts.save(
            Workout(
                id = "hc:$id",
                source = DataSource.HEALTH_CONNECT,
                sourceRecordId = id,
                origin = "com.fitbit.FitbitMobile",
                device = null,
                activity = "running",
                title = "Run",
                start = start,
                end = start.plus(Duration.ofSeconds(n.toLong())),
                zoneOffset = cest,
                lastModified = start,
                sport = Sport.RUN,
                summary = WorkoutSummary(n * 1_000L, 4_800.0, bpm, bpm, hasRoute = false, hasSpeed = true),
                laps = emptyList(),
                segments = emptyList(),
                recordingMethod = RecordingMethod.ACTIVE,
            ),
            WorkoutStreams(HeartRateSeries(times, IntArray(n) { bpm }), SampleSeries(times, DoubleArray(n) { 4.0 }), Route.EMPTY, null),
        )
    }
}

/** A weather service never asked: these tests have no weather. */
private object NoWeather : PastWeatherService {
    override suspend fun fetch(place: Coordinates, from: LocalDate, to: LocalDate, recent: Boolean): String = throw IOException("offline")
}
