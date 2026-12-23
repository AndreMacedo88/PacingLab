package app.pacinglab.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import app.pacinglab.core.database.store.DailyVitalsStore
import app.pacinglab.core.database.store.EffortStore
import app.pacinglab.core.database.store.ExcludedWorkoutStore
import app.pacinglab.core.database.store.MeasurementStore
import app.pacinglab.core.database.store.NightClimateStore
import app.pacinglab.core.database.store.PhysiologyStore
import app.pacinglab.core.database.store.RaceResultStore
import app.pacinglab.core.database.store.ReactionTestStore
import app.pacinglab.core.database.store.SessionWeatherStore
import app.pacinglab.core.database.store.StillHeartRateStore
import app.pacinglab.core.database.store.StoredSessionWeather
import app.pacinglab.core.database.store.WellnessStore
import app.pacinglab.core.database.store.WorkoutStore
import app.pacinglab.core.model.BriefAwakening
import app.pacinglab.core.model.DailyVitals
import app.pacinglab.core.model.PhysiologyEntry
import app.pacinglab.core.model.RaceResult
import app.pacinglab.core.model.ReactionTest
import app.pacinglab.core.model.RecordingMethod
import app.pacinglab.core.model.SessionWeather
import app.pacinglab.core.model.StillHeartRate
import app.pacinglab.core.model.WeatherCondition
import app.pacinglab.core.model.Workout
import app.pacinglab.core.model.home.NightClimate
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Builds a database exactly as an older app version created it, from the exported schema, and checks
 * that the current version opens it without losing data.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `version 1 workouts survive the upgrade with route_pending false`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 1)
        insertWorkout(file, extraColumns = "", extraValues = "")

        val workout = openAndRead(file)

        assertThat(workout.summary.averageHr).isEqualTo(150)
        assertThat(workout.routePending).isFalse()
        assertThat(workout.recordingMethod).isEqualTo(RecordingMethod.UNKNOWN)
    }

    @Test
    fun `version 2 workouts survive the upgrade with an unknown recording method`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 2)
        insertWorkout(file, extraColumns = ", route_pending", extraValues = ", 1")

        val workout = openAndRead(file)

        assertThat(workout.summary.distanceMeters).isEqualTo(250.0)
        assertThat(workout.routePending).isTrue()
        assertThat(workout.recordingMethod).isEqualTo(RecordingMethod.UNKNOWN)
    }

    @Test
    fun `version 3 databases gain an empty physiology table`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 3)
        insertWorkout(file, extraColumns = ", route_pending, recording_method", extraValues = ", 0, 'ACTIVE'")

        val workout = openAndRead(file)
        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val history = PhysiologyStore(database).observe().first()
        database.close()

        assertThat(workout.recordingMethod).isEqualTo(RecordingMethod.ACTIVE)
        assertThat(history.isEmpty()).isTrue()
    }

    @Test
    fun `version 4 heart rate values survive the upgrade and max HR may then be left empty`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 4)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO physiology (effective_from, max_hr, threshold_hr, resting_hr) VALUES (20697, 186, NULL, 57)")
        }

        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val store = PhysiologyStore(database)
        val migrated = store.observe().first().entries.single()
        store.save(PhysiologyEntry(LocalDate.of(2026, 10, 21)))
        val automatic = store.observe().first().entries.last()
        database.close()

        assertThat(migrated).isEqualTo(PhysiologyEntry(LocalDate.of(2026, 9, 1), maxHr = 186, restingHr = 57))
        assertThat(automatic.maxHr).isNull()
    }

    @Test
    fun `version 5 sleep sessions survive the upgrade without heart rate`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 5)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL(
                "INSERT INTO sleep_sessions (source_record_id, start_ms, end_ms, zone_offset_s, origin, stages) " +
                    "VALUES ('night', 1000, 28801000, 7200, 'com.fitbit.FitbitMobile', X'0100')",
            )
        }

        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val session = MeasurementStore(database).observeSleep(Instant.EPOCH, Instant.ofEpochSecond(100_000)).first().single()
        database.close()

        assertThat(session.sourceRecordId).isEqualTo("night")
        assertThat(session.heartRate.isEmpty()).isTrue()
    }

    @Test
    fun `version 6 databases gain an empty wellness table that then takes ratings`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 6)
        insertWorkout(file, extraColumns = ", route_pending, recording_method", extraValues = ", 0, 'ACTIVE'")

        val workout = openAndRead(file)
        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val store = WellnessStore(database)
        val before = store.observeRested().first()
        store.setRested(LocalDate.of(2026, 10, 22), 4)
        val after = store.observeRested().first()
        database.close()

        assertThat(workout.recordingMethod).isEqualTo(RecordingMethod.ACTIVE)
        assertThat(before.isEmpty()).isTrue()
        assertThat(after).isEqualTo(mapOf(LocalDate.of(2026, 10, 22) to 4))
    }

    @Test
    fun `version 7 morning ratings survive the upgrade and workouts can then be rated`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 7)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO wellness (epoch_day, rested) VALUES (20748, 4)")
        }

        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val rested = WellnessStore(database).observeRested().first()
        val efforts = EffortStore(database)
        efforts.set("gym", 6)
        val rated = efforts.observe().first()
        database.close()

        assertThat(rested).isEqualTo(mapOf(LocalDate.ofEpochDay(20748) to 4))
        assertThat(rated).isEqualTo(mapOf("gym" to 6))
    }

    @Test
    fun `version 8 gym ratings survive the upgrade and nightly values merge into the new table`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 8)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO efforts (workout_id, effort) VALUES ('gym', 7)")
        }

        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val rated = EffortStore(database).observe().first()
        val vitals = DailyVitalsStore(database)
        val day = LocalDate.of(2026, 10, 23)
        vitals.merge(listOf(DailyVitals(day, hrvMs = 64.8)))
        vitals.merge(listOf(DailyVitals(day, oxygenSaturation = 96.1), DailyVitals(day.plusDays(1), hrvMs = 63.0)))
        val stored = vitals.observe().first()
        database.close()

        assertThat(rated).isEqualTo(mapOf("gym" to 7))
        assertThat(stored).isEqualTo(
            listOf(DailyVitals(day, hrvMs = 64.8, oxygenSaturation = 96.1), DailyVitals(day.plusDays(1), hrvMs = 63.0)),
        )
    }

    @Test
    fun `version 9 nightly values survive the upgrade and gain VO2max, and session weather can then be stored`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 9)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO daily_vitals (epoch_day, hrv_ms) VALUES (20750, 61.5)")
        }

        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val vitals = DailyVitalsStore(database)
        val day = LocalDate.ofEpochDay(20750)
        vitals.merge(listOf(DailyVitals(day, vo2max = 52.4, vo2maxVariance = 1.3)))
        val stored = vitals.observe().first()
        val weather = SessionWeatherStore(database)
        val time = Instant.parse("2026-10-20T16:45:00Z")
        weather.save("hc:1", SessionWeather(time, WeatherCondition.CLEAR, 11.0, 9.5, 6.0, 72.0, 4.2, 7.1, 0.0), time)
        val found = weather.get("hc:1")
        database.close()

        assertThat(stored).isEqualTo(listOf(DailyVitals(day, hrvMs = 61.5, vo2max = 52.4, vo2maxVariance = 1.3)))
        assertThat((found as StoredSessionWeather.Found).weather.dewPoint).isEqualTo(6.0)
    }

    @Test
    fun `version 10 nightly values survive the upgrade and then keep brief awakenings`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 10)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO daily_vitals (epoch_day, hrv_ms) VALUES (20750, 61.5)")
            db.execSQL("INSERT INTO daily_vitals (epoch_day, hrv_ms) VALUES (20751, 58.0)")
        }

        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val vitals = DailyVitalsStore(database)
        val brief = BriefAwakening(Instant.parse("2026-10-23T02:41:00Z"), Instant.parse("2026-10-23T02:43:00Z"))
        vitals.merge(
            listOf(
                DailyVitals(LocalDate.ofEpochDay(20750), briefAwakenings = listOf(brief, brief.copy(end = brief.end.plusSeconds(60)))),
                DailyVitals(LocalDate.ofEpochDay(20751), briefAwakenings = emptyList()),
            ),
        )
        val stored = vitals.observe().first()
        val latest = vitals.latestBriefAwakenings()
        database.close()

        assertThat(stored.map { it.hrvMs }).isEqualTo(listOf(61.5, 58.0))
        assertThat(stored[0].briefAwakenings).isEqualTo(listOf(brief, brief.copy(end = brief.end.plusSeconds(60))))
        assertThat(stored[1].briefAwakenings).isEqualTo(emptyList<BriefAwakening>())
        assertThat(latest).isEqualTo(LocalDate.ofEpochDay(20751))
    }

    @Test
    fun `version 11 morning ratings survive the upgrade and still heart rate can then be stored`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 11)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO wellness (epoch_day, rested) VALUES (20750, 4)")
        }

        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val day = StillHeartRate(
            LocalDate.ofEpochDay(20751),
            IntArray(24) {
                if (it ==
                    9
                ) {
                    42
                } else {
                    0
                }
            },
            DoubleArray(24) { if (it == 9) 42 * 61.25 else 0.0 },
        )
        val still = StillHeartRateStore(database, Clock.systemUTC())
        still.save(listOf(day))
        val stored = still.observeAll().first()
        val rested = WellnessStore(database).observeRested().first()
        database.close()

        assertThat(rested).isEqualTo(mapOf(LocalDate.ofEpochDay(20750) to 4))
        assertThat(stored).isEqualTo(listOf(day))
    }

    @Test
    fun `version 12 still heart rate survives the upgrade and night climate can then be stored`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 12)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL(
                "INSERT INTO still_heart_rate (epoch_day, minutes, sums, computed_ms) VALUES (20750, '${"0,".repeat(
                    23,
                )}0', '${"0.0,".repeat(23)}0.0', 1)",
            )
        }

        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val climate = NightClimateStore(database)
        val night = NightClimate(LocalDate.ofEpochDay(20751), temperature = 19.4, humidity = 48.0)
        climate.save(listOf(night, NightClimate(LocalDate.ofEpochDay(20752))), Instant.EPOCH)
        val stored = climate.observe().first()
        val fetched = climate.fetched()
        val still = StillHeartRateStore(database, Clock.systemUTC()).days()
        database.close()

        assertThat(still).isEqualTo(setOf(LocalDate.ofEpochDay(20750)))
        assertThat(stored).isEqualTo(mapOf(night.date to night))
        assertThat(fetched.keys).isEqualTo(setOf(LocalDate.ofEpochDay(20751), LocalDate.ofEpochDay(20752)))
    }

    @Test
    fun `version 13 night climate survives the upgrade and reaction tests can then be stored`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 13)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL(
                "INSERT INTO night_climate (epoch_day, temperature, humidity, co2, co2_max, fetched_ms) VALUES (20751, 19.4, 48.0, NULL, NULL, 1)",
            )
        }

        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val tests = ReactionTestStore(database)
        val test = ReactionTest(Instant.ofEpochSecond(1_790_000_000), ZoneOffset.ofHours(1), listOf(281, 305, 30_000), falseStarts = 1)
        tests.save(listOf(test))
        val stored = tests.observe().first()
        val climate = NightClimateStore(database).observe().first()
        database.close()

        assertThat(stored).isEqualTo(listOf(test))
        assertThat(climate.keys).isEqualTo(setOf(LocalDate.ofEpochDay(20751)))
    }

    @Test
    fun `version 14 reaction tests survive the upgrade and workouts can then be left out of the estimates`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 14)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL(
                "INSERT INTO reaction_tests (start_ms, zone_offset_s, reactions, false_starts) VALUES (1790000000000, 3600, '281,305', 0)",
            )
        }

        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val excluded = ExcludedWorkoutStore(database)
        excluded.exclude(listOf("hc:1", "hc:2"))
        excluded.include(listOf("hc:2"))
        val left = excluded.observe().first()
        val tests = ReactionTestStore(database).observe().first()
        database.close()

        assertThat(left).isEqualTo(setOf("hc:1"))
        assertThat(tests.map { it.reactionMillis }).isEqualTo(listOf(listOf(281, 305)))
    }

    @Test
    fun `version 15 nightly values survive the upgrade and gain run VO2max, and races can then be stored`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 15)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO daily_vitals (epoch_day, vo2max, vo2max_variance) VALUES (20750, 52.4, 1.3)")
            db.execSQL("INSERT INTO excluded_workouts (workout_id) VALUES ('hc:1')")
        }

        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val vitals = DailyVitalsStore(database)
        val day = LocalDate.ofEpochDay(20750)
        val before = vitals.latestRunVo2Max()
        vitals.merge(listOf(DailyVitals(day, runVo2max = 54.8)))
        val stored = vitals.observe().first()
        val races = RaceResultStore(database)
        races.save(listOf(RaceResult(day, 5_000.0, 1_250.0), RaceResult(day, 10_000.0, 2_640.0)))
        races.delete(day, 10_000.0)
        val raced = races.observe().first()
        val left = ExcludedWorkoutStore(database).observe().first()
        database.close()

        assertThat(before).isNull()
        assertThat(stored).isEqualTo(listOf(DailyVitals(day, vo2max = 52.4, vo2maxVariance = 1.3, runVo2max = 54.8)))
        assertThat(raced).isEqualTo(listOf(RaceResult(day, 5_000.0, 1_250.0)))
        assertThat(left).isEqualTo(setOf("hc:1"))
    }

    @Test
    fun `version 16 races survive the upgrade and workouts then count their revisions`() = runTest {
        val file = databaseFile()
        createFromSchema(file, version = 16)
        insertWorkout(file, extraColumns = ", route_pending, recording_method", extraValues = ", 0, 'ACTIVE'")
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO race_results (epoch_day, meters, seconds) VALUES (20750, 5000.0, 1250.0)")
        }

        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path).setDriver(AndroidSQLiteDriver()).build()
        val workouts = WorkoutStore(database)
        val before = workouts.get("hc:1")!!
        workouts.save(before, workouts.streams("hc:1"))
        val after = workouts.get("hc:1")!!
        val raced = RaceResultStore(database).observe().first()
        database.close()

        assertThat(before.revision).isEqualTo(0)
        assertThat(after).isEqualTo(before.copy(revision = 1))
        assertThat(raced).isEqualTo(listOf(RaceResult(LocalDate.ofEpochDay(20750), 5_000.0, 1_250.0)))
    }

    private fun databaseFile(): File = context.getDatabasePath("migration-test.db").apply {
        parentFile?.mkdirs()
        delete()
    }

    private fun insertWorkout(file: File, extraColumns: String, extraValues: String) {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL(
                """
                INSERT INTO workouts (id, source, source_record_id, origin, device, activity, title, start_ms, end_ms,
                    zone_offset_s, last_modified_ms, sport, duration_ms, distance_m, avg_hr, max_hr, has_route, has_speed,
                    laps, segments$extraColumns)
                VALUES ('hc:1', 'HEALTH_CONNECT', '1', 'com.fitbit.FitbitMobile', 'Sense', 'running', 'Run', 1000, 61000,
                    7200, 1000, 'RUN', 60000, 250.0, 150, 170, 1, 1, X'0100', X'0100'$extraValues)
                """.trimIndent(),
            )
        }
    }

    private suspend fun openAndRead(file: File): Workout {
        val database = Room.databaseBuilder(context, PacingLabDatabase::class.java, file.path)
            .setDriver(AndroidSQLiteDriver())
            .build()
        val workout = WorkoutStore(database).get("hc:1")
        database.close()
        assertThat(workout).isNotNull()
        return workout!!
    }

    private fun createFromSchema(file: File, version: Int) {
        val schema = JSONObject(File("schemas/${PacingLabDatabase::class.qualifiedName}/$version.json").readText())
            .getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id, identity_hash) VALUES (42, '${schema.getString("identityHash")}')",
            )
            db.version = version
        }
    }
}
