package app.pacinglab.core.data.repository

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import app.pacinglab.core.analytics.recovery.SleepHistory
import app.pacinglab.core.data.testPreferences
import app.pacinglab.core.data.testScope
import app.pacinglab.core.database.PacingLabDatabase
import app.pacinglab.core.database.store.DailyVitalsStore
import app.pacinglab.core.database.store.MeasurementStore
import app.pacinglab.core.model.DailyVitals
import app.pacinglab.core.model.Measurement
import app.pacinglab.core.model.MeasurementKind
import app.pacinglab.core.model.SleepSession
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isSameInstanceAs
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class NightRepositoryTest {
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), PacingLabDatabase::class.java)
            .setDriver(AndroidSQLiteDriver())
            .build()
    private val today = LocalDate.of(2026, 11, 20)
    private val measurements = MeasurementStore(database)
    private val vitals = DailyVitalsStore(database)
    private val preferences = testPreferences()
    private val clock = Clock.fixed(today.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val repository = NightRepository(measurements, vitals, preferences, testScope(), clock)

    /** Seven hours of sleep until six in the morning of [date]. */
    private suspend fun slept(date: LocalDate) {
        val end = date.atTime(6, 0).toInstant(ZoneOffset.UTC)
        val session = SleepSession("s$date", end.minus(Duration.ofHours(7)), end, ZoneOffset.UTC, "watch", emptyList())
        measurements.saveSleep(listOf(session))
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `a read right after a write includes it, while others keep watching`() = runTest {
        val watching = launch { repository.observeSleep().collect {} }

        repeat(20) { n ->
            val date = today.minusDays(n.toLong())
            slept(date)
            assertThat(repository.observeNights().first().first().date).isEqualTo(date)

            vitals.merge(listOf(DailyVitals(date, hrvMs = 40.0 + n)))
            assertThat(repository.observeSleep().first().nights.first().hrvMs).isEqualTo(40.0 + n)
        }
        measurements.delete(listOf("s$today"))
        assertThat(repository.observeNights().first().last().date).isEqualTo(today.minusDays(1))

        watching.cancelAndJoin()
    }

    @Test
    fun `everyone who watches shares one history`() = runTest {
        slept(today)

        val all = (1..4).map { async { repository.observeSleep().first() } }.awaitAll()

        all.forEach { assertThat(it).isSameInstanceAs(all.first()) }
    }

    @Test
    fun `a new need is applied, and a write that changes no night is passed over`() = runTest {
        slept(today)
        val seen = Channel<SleepHistory>(Channel.UNLIMITED)
        val watching = launch { repository.observeSleep().collect { seen.send(it) } }
        assertThat(seen.receive().needs[today]).isEqualTo(Duration.ofHours(7).toMillis())

        // A VO2max is a measurement too, but no part of a night.
        val noon = clock.instant()
        measurements.saveMeasurements(listOf(Measurement("v", MeasurementKind.VO2_MAX, noon, ZoneOffset.UTC, 50.0, "lab")))
        repository.observeSleep().first()
        preferences.setSleepNeed(Duration.ofHours(8))

        assertThat(seen.receive().needs[today]).isEqualTo(Duration.ofHours(8).toMillis())
        watching.cancelAndJoin()
    }
}
