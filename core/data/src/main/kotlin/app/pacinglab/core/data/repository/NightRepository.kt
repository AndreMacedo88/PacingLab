package app.pacinglab.core.data.repository

import app.pacinglab.core.analytics.recovery.Night
import app.pacinglab.core.analytics.recovery.Nights
import app.pacinglab.core.analytics.recovery.SleepHistory
import app.pacinglab.core.data.di.ApplicationScope
import app.pacinglab.core.database.store.DailyVitalsStore
import app.pacinglab.core.database.store.MeasurementStore
import app.pacinglab.core.model.MeasurementKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Nights of sleep with the HRV, resting heart rate and breathing rate measured during them, and the
 * watch app's own nightly values when the Google Health API is connected.
 *
 * Reading and working out every night is the heaviest thing most screens ask for, and Today asks for it from
 * eight places. All of them share one calculation, which runs while anyone watches and for a few seconds after.
 */
@Singleton
class NightRepository @Inject constructor(
    private val measurements: MeasurementStore,
    private val vitals: DailyVitalsStore,
    private val preferences: UserPreferencesRepository,
    @ApplicationScope scope: CoroutineScope,
    private val clock: Clock,
) {
    /** A sleep history that includes at least the first [writes] writes to the stores. */
    private class Snapshot(val writes: Long, val history: SleepHistory)

    private val snapshots: SharedFlow<Snapshot> = combine(
        // The count is taken before reading, so a write that lands meanwhile starts another round.
        measurements.nightWrites.map { writes -> writes to readNights() },
        preferences.preferences.map { it.sleepNeed }.distinctUntilChanged(),
    ) { (writes, nights), need -> Snapshot(writes, SleepHistory.of(nights, need?.toMillis())) }
        .flowOn(Dispatchers.Default)
        .shareIn(scope, SharingStarted.WhileSubscribed(KEPT_MILLIS, replayExpirationMillis = 0), replay = 1)

    private suspend fun readNights(): List<Night> = Nights.withVitals(
        Nights.of(
            measurements.allSleep(),
            measurements.allMeasurements(MeasurementKind.HRV_RMSSD),
            measurements.allMeasurements(MeasurementKind.RESTING_HEART_RATE),
            measurements.allMeasurements(MeasurementKind.RESPIRATORY_RATE),
            clock.zone,
        ),
        vitals.all(),
    )

    /** Every night, oldest first. As fresh as [observeSleep]. */
    fun observeNights(): Flow<List<Night>> = observeSleep().map { it.nights }.distinctUntilChanged()

    /**
     * Every night with its sleep score and need, the one source both Today and the sleep screen read; a
     * sleep need the athlete set replaces the one worked out from the nights.
     *
     * The first value includes everything saved before the collection began: the morning reminder and the Home
     * Assistant report read it once, right after a sync, and must not get the nights from before it.
     */
    fun observeSleep(): Flow<SleepHistory> = flow {
        val written = measurements.nightWrites.value
        emitAll(snapshots.dropWhile { it.writes < written }.map { it.history }.distinctUntilChanged())
    }

    private companion object {
        /** Long enough to outlast a rotation, a change of tab and the reads of one report in a row. */
        const val KEPT_MILLIS = 5_000L
    }
}
