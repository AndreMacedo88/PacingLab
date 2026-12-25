package app.pacinglab.core.data.reminder

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import app.pacinglab.core.analytics.recovery.NightlyMetric
import app.pacinglab.core.analytics.recovery.Vitals
import app.pacinglab.core.data.repository.NightRepository
import app.pacinglab.core.data.testDataStore
import app.pacinglab.core.data.testPreferences
import app.pacinglab.core.data.testScope
import app.pacinglab.core.database.PacingLabDatabase
import app.pacinglab.core.database.store.DailyVitalsStore
import app.pacinglab.core.database.store.MeasurementStore
import app.pacinglab.core.model.DailyVitals
import app.pacinglab.core.model.SleepSession
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class IllnessNoticeTest {
    private val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), PacingLabDatabase::class.java)
        .setDriver(AndroidSQLiteDriver())
        .build()
    private val measurements = MeasurementStore(database)
    private val vitals = DailyVitalsStore(database)
    private val preferences = testPreferences()
    private val dataStore = testDataStore()
    private val shown = mutableListOf<Vitals>()
    private var withdrawn = 0
    private val notifier = object : IllnessNotifier {
        override fun show(vitals: Vitals) {
            shown += vitals
        }

        override fun withdraw() {
            withdrawn++
        }
    }
    private val firstIll = LocalDate.of(2026, 11, 20)

    /**
     * The work after a sync on [day] at [at], with a fresh repository so that its clock is that of the day. The
     * repository goes on reading for a while after its last reader has left; it is stopped before the database closes.
     */
    private suspend fun syncOn(day: LocalDate, at: String = "07:30") {
        val clock = Clock.fixed(day.atTime(LocalTime.parse(at)).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
        val scope = testScope()
        IllnessNotice(preferences, NightRepository(measurements, vitals, preferences, scope, clock), dataStore, notifier, clock).run()
        scope.coroutineContext.job.cancelAndJoin()
    }

    private suspend fun night(day: LocalDate, hrv: Double, breathing: Double) {
        measurements.saveSleep(
            listOf(
                SleepSession(
                    "night-$day",
                    day.minusDays(1).atTime(22, 30).toInstant(ZoneOffset.UTC),
                    day.atTime(6, 30).toInstant(ZoneOffset.UTC),
                    ZoneOffset.UTC,
                    "watch",
                    emptyList(),
                ),
            ),
        )
        vitals.merge(listOf(DailyVitals(day, hrvMs = hrv, breathingRate = breathing)))
    }

    /** Three ordinary weeks before [firstIll]. */
    private suspend fun ordinaryNights() = (21L downTo 1L).forEach {
        night(firstIll.minusDays(it), hrv = 58.0 + it % 5, breathing = 14.0 + it % 3 / 10.0)
    }

    private suspend fun ill(day: LocalDate) {
        val further = (day.toEpochDay() - firstIll.toEpochDay()).toDouble()
        night(day, hrv = 35.0 - further, breathing = 17.0 + further / 5)
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `tells once, on the second such morning in a row`() = runTest {
        preferences.setIllnessNotice(true)
        ordinaryNights()

        ill(firstIll)
        syncOn(firstIll)
        assertThat(shown).isEmpty()

        ill(firstIll.plusDays(1))
        syncOn(firstIll.plusDays(1))
        syncOn(firstIll.plusDays(1), at = "11:00")
        ill(firstIll.plusDays(2))
        syncOn(firstIll.plusDays(2))

        assertThat(shown.map { it.date }).containsExactly(firstIll.plusDays(1))
        assertThat(shown.single().signs.filter { it.towardIllness }.map { it.metric })
            .containsExactly(NightlyMetric.HRV, NightlyMetric.BREATHING_RATE)
        assertThat(withdrawn).isEqualTo(0)
    }

    @Test
    fun `stays quiet when switched off and before five in the morning`() = runTest {
        ordinaryNights()
        ill(firstIll)
        ill(firstIll.plusDays(1))
        syncOn(firstIll.plusDays(1))

        preferences.setIllnessNotice(true)
        syncOn(firstIll.plusDays(1), at = "04:30")
        assertThat(shown).isEmpty()

        syncOn(firstIll.plusDays(1), at = "05:00")
        assertThat(shown.map { it.date }).containsExactly(firstIll.plusDays(1))
    }

    @Test
    fun `a night that no longer looks that way takes the notice back, and it can come again`() = runTest {
        preferences.setIllnessNotice(true)
        ordinaryNights()
        ill(firstIll)
        ill(firstIll.plusDays(1))
        syncOn(firstIll.plusDays(1), at = "06:00")

        night(firstIll.plusDays(1), hrv = 60.0, breathing = 14.1)
        syncOn(firstIll.plusDays(1), at = "09:00")
        assertThat(withdrawn).isEqualTo(1)

        ill(firstIll.plusDays(1))
        syncOn(firstIll.plusDays(1), at = "10:00")
        assertThat(shown.size).isEqualTo(2)
    }
}
