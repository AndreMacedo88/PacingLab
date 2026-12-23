package app.pacinglab.core.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import app.pacinglab.core.data.testDataStore
import app.pacinglab.core.data.testPreferences
import app.pacinglab.core.database.PacingLabDatabase
import app.pacinglab.core.database.store.EffortStore
import app.pacinglab.core.database.store.ExcludedWorkoutStore
import app.pacinglab.core.database.store.MeasurementStore
import app.pacinglab.core.database.store.PhysiologyStore
import app.pacinglab.core.database.store.RaceResultStore
import app.pacinglab.core.database.store.ReactionTestStore
import app.pacinglab.core.database.store.WellnessStore
import app.pacinglab.core.model.Measurement
import app.pacinglab.core.model.MeasurementKind
import app.pacinglab.core.model.PhysiologyEntry
import app.pacinglab.core.model.RaceResult
import app.pacinglab.core.model.ReactionTest
import app.pacinglab.core.model.ZoneBoundaries
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isInstanceOf
import assertk.assertions.prop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class BackupRepositoryTest {
    private val clock = Clock.fixed(Instant.parse("2026-10-28T10:00:00Z"), ZoneOffset.ofHours(1))
    private val databases = mutableListOf<PacingLabDatabase>()

    /** One installation of the app: its own database and preferences. */
    private inner class Install {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), PacingLabDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
            .also { databases += it }

        // As in the app, a new store is marked with the current version of the arrangements.
        val dataStore = testDataStore(listOf(DashboardMigration.dataMigration))
        val physiology = PhysiologyStore(database)
        val measurements = MeasurementStore(database)
        val wellness = WellnessStore(database)
        val efforts = EffortStore(database)
        val reactions = ReactionTestStore(database)
        val excluded = ExcludedWorkoutStore(database)
        val races = RaceResultStore(database)
        val preferences = testPreferences(dataStore)
        val backup = BackupRepository(physiology, measurements, wellness, efforts, reactions, excluded, races, dataStore, clock)

        suspend fun vo2max() = measurements.observeMeasurements(MeasurementKind.VO2_MAX, Instant.EPOCH, clock.instant()).first()
    }

    private fun vo2max(id: String, value: Double, origin: String, offset: ZoneOffset?) =
        Measurement(id, MeasurementKind.VO2_MAX, Instant.parse("2026-09-01T10:00:00Z"), offset, value, origin)

    @After
    fun tearDown() = databases.forEach { it.close() }

    @Test
    fun `everything entered by hand moves to another installation`() = runTest {
        val debug = Install()
        debug.physiology.save(PhysiologyEntry(LocalDate.of(2025, 8, 14), maxHr = 186))
        debug.physiology.save(PhysiologyEntry(LocalDate.of(2026, 10, 1), maxHr = 186, thresholdHr = 167, restingHr = 48))
        debug.measurements.saveMeasurements(
            listOf(
                vo2max("pacinglab:vo2max-test:2026-09-01", 54.5, PerformanceRepository.TEST_ORIGIN, ZoneOffset.ofHours(2)),
                vo2max("fitbit-vo2", 53.0, "com.fitbit.FitbitMobile", offset = null),
            ),
        )
        debug.wellness.setRested(LocalDate.of(2026, 10, 27), 4)
        debug.efforts.set("gym-1", 7)
        val reaction = ReactionTest(Instant.parse("2026-10-27T14:00:00Z"), ZoneOffset.ofHours(1), listOf(281, 305, 30_000), falseStarts = 1)
        debug.reactions.save(listOf(reaction))
        debug.excluded.exclude(listOf("hc:social-run"))
        val race = RaceResult(LocalDate.of(2026, 10, 4), 5_000.0, 1_262.5)
        debug.races.save(listOf(race))
        debug.preferences.setTheme(ThemeChoice.GREEN)
        debug.preferences.setSleepNeed(Duration.ofMinutes(480))
        debug.preferences.setZoneBoundaries(ZoneBoundaries(five = listOf(140, 150, 160, 172)))
        DashboardRepository(debug.dataStore).save(Dashboard.TODAY, listOf(PlacedCard("hrv", true), PlacedCard("readiness", false)))

        val (text, written) = debug.backup.export()
        val release = Install()
        val read = release.backup.restore(text)

        assertThat(written).isEqualTo(
            // The three preferences, Today's order and hidden cards, and the version of the arrangements.
            BackupSummary(physiology = 2, tests = 2, mornings = 1, efforts = 1, settings = 6, reactionTests = 1, excluded = 1),
        )
        assertThat(read).isEqualTo(written)
        assertThat(release.physiology.observe().first().entries).isEqualTo(debug.physiology.observe().first().entries)
        assertThat(release.vo2max()).containsExactly(debug.vo2max().first { it.origin == PerformanceRepository.TEST_ORIGIN })
        assertThat(release.wellness.observeRested().first()).isEqualTo(mapOf(LocalDate.of(2026, 10, 27) to 4))
        assertThat(release.efforts.observe().first()).isEqualTo(mapOf("gym-1" to 7))
        assertThat(release.reactions.observe().first()).containsExactly(reaction)
        assertThat(release.excluded.observe().first()).isEqualTo(setOf("hc:social-run"))
        assertThat(release.races.observe().first()).containsExactly(race)
        assertThat(release.preferences.preferences.first()).isEqualTo(debug.preferences.preferences.first())
        assertThat(release.dataStore.data.first().asMap().mapKeys { it.key.name })
            .isEqualTo(debug.dataStore.data.first().asMap().mapKeys { it.key.name })
    }

    @Test
    fun `the state of this installation stays out of the backup and out of a restore`() = runTest {
        val phone = Install()
        phone.preferences.setTheme(ThemeChoice.GREEN)
        phone.dataStore.edit {
            it[booleanPreferencesKey("google_health_connected")] = true
            it[longPreferencesKey("google_health_last_sync")] = 1L
            it[stringPreferencesKey("google_health_problem")] = "UNREACHABLE"
            it[stringPreferencesKey("morning_reminder_last")] = "2026-10-28"
        }

        val (text, written) = phone.backup.export()
        // The theme and the version of the arrangements.
        assertThat(written.settings).isEqualTo(2)
        // A backup made before these keys were left out.
        val older = JSONObject(text).also { json ->
            json.getJSONArray("settings").put(JSONObject().put("key", "google_health_connected").put("type", "boolean").put("value", true))
        }.toString()
        val other = Install()
        other.backup.restore(older)

        // The restore also marks the arrangements as of this version, having carried any older ones over.
        assertThat(other.dataStore.data.first().asMap().keys.map { it.name }).containsExactlyInAnyOrder("theme", "dashboards_version")
    }

    @Test
    fun `a backup made before the screens were reorganised keeps its arrangements`() = runTest {
        val older = JSONObject()
            .put("app", "PacingLab")
            .put("format", 1)
            .put(
                "settings",
                JSONArray()
                    .put(JSONObject().put("key", "dashboard_trends_order").put("type", "string").put("value", "weeks,status,recovery,form"))
                    .put(
                        JSONObject().put("key", "dashboard_trends_hidden").put("type", "strings").put("value", JSONArray().put("recovery")),
                    )
                    .put(JSONObject().put("key", "dashboard_today_order").put("type", "string").put("value", "weather,readiness")),
            )
            .toString()
        val install = Install()

        install.backup.restore(older)

        val dashboards = DashboardRepository(install.dataStore)
        assertThat(dashboards.layout(Dashboard.LOAD).first().order).isEqualTo(listOf("weeks", "status", "form"))
        assertThat(dashboards.layout(Dashboard.BODY).first().hidden).isEqualTo(setOf("recovery"))
        assertThat(dashboards.layout(Dashboard.TODAY).first().order).isEqualTo(null)
    }

    @Test
    fun `restoring replaces entries of the same day and keeps the others`() = runTest {
        val old = Install()
        old.wellness.setRested(LocalDate.of(2026, 10, 20), 2)
        old.physiology.save(PhysiologyEntry(LocalDate.of(2026, 1, 1), maxHr = 190))
        val (text, _) = old.backup.export()

        val current = Install()
        current.wellness.setRested(LocalDate.of(2026, 10, 20), 5)
        current.wellness.setRested(LocalDate.of(2026, 10, 21), 3)
        current.physiology.save(PhysiologyEntry(LocalDate.of(2026, 6, 1), maxHr = 188))
        current.backup.restore(text)

        assertThat(current.wellness.observeRested().first())
            .isEqualTo(mapOf(LocalDate.of(2026, 10, 20) to 2, LocalDate.of(2026, 10, 21) to 3))
        assertThat(current.physiology.observe().first().entries.map { it.effectiveFrom })
            .containsExactly(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 1))
    }

    @Test
    fun `a file that is not a backup changes nothing`() = runTest {
        val install = Install()
        install.wellness.setRested(LocalDate.of(2026, 10, 20), 2)

        suspend fun reason(text: String) = assertFailure {
            install.backup.restore(text)
        }.isInstanceOf<BackupFormatException>().prop(BackupFormatException::reason)

        reason("""{"name": "something else"}""").isEqualTo(BackupFormatException.Reason.NOT_A_BACKUP)
        reason("not json").isEqualTo(BackupFormatException.Reason.NOT_A_BACKUP)
        reason("""{"app": "PacingLab", "format": 1, "mornings": [{"date": "2026-10-21", "rested": 4}, {"date": "yesterday"}]}""")
            .isEqualTo(BackupFormatException.Reason.UNREADABLE_VALUE)
        reason(
            """{"app": "PacingLab", "format": 1, "mornings": [{"date": "2026-10-21", "rested": 4}, {"date": "2026-10-22", "rested": 9}]}""",
        )
            .isEqualTo(BackupFormatException.Reason.UNREADABLE_VALUE)
        reason("""{"app": "PacingLab", "format": 99}""").isEqualTo(BackupFormatException.Reason.NEWER_VERSION)

        assertThat(install.wellness.observeRested().first()).isEqualTo(mapOf(LocalDate.of(2026, 10, 20) to 2))
    }

    @Test
    fun `whatever is wrong with a setting, the settings still read after the attempt`() = runTest {
        val source = Install()
        with(source.preferences) {
            setTheme(ThemeChoice.GREEN)
            setSessionMergeGap(Duration.ofMinutes(10))
            setSleepNeed(Duration.ofMinutes(480))
            setZoneBoundaries(ZoneBoundaries(five = listOf(140, 150, 160, 172)))
            setMorningFallback(LocalTime.of(9, 0))
            setSpeedByDefault(true)
            setFreeDays(setOf(DayOfWeek.FRIDAY))
        }
        DashboardRepository(source.dataStore).save(Dashboard.TODAY, listOf(PlacedCard("hrv", true), PlacedCard("readiness", false)))
        WorkoutListRepository(source.dataStore).setSort("LOAD")
        WorkoutListRepository(source.dataStore).setFilters(setOf("RUNS"))
        val text = source.backup.export().first
        val wrong = listOf("string" to "x", "int" to -7, "boolean" to true, "strings" to JSONArray().put("x"), "long" to Long.MAX_VALUE)

        val count = JSONObject(text).getJSONArray("settings").length()
        assertThat(count).isEqualTo(12)
        var refused = 0
        for (i in 0 until count) {
            for ((type, value) in wrong) {
                val json = JSONObject(text).put("mornings", JSONArray("[{\"date\": \"2026-10-21\", \"rested\": 4}]"))
                json.getJSONArray("settings").getJSONObject(i).put("type", type).put("value", value)
                val install = Install()

                val failed = runCatching { install.backup.restore(json.toString()) }.exceptionOrNull()

                if (failed != null) {
                    refused++
                    assertThat(failed).isInstanceOf<BackupFormatException>()
                    assertThat(install.wellness.observeRested().first()).isEqualTo(emptyMap())
                    assertThat(install.preferences.preferences.first()).isEqualTo(UserPreferences())
                }
                install.preferences.preferences.first()
                WorkoutListRepository(install.dataStore).view.first()
                Dashboard.entries.forEach { DashboardRepository(install.dataStore).layout(it).first() }
            }
        }
        assertThat(refused).isGreaterThan(20)
    }
}
