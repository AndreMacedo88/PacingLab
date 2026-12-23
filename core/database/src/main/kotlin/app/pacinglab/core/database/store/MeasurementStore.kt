package app.pacinglab.core.database.store

import app.pacinglab.core.database.PacingLabDatabase
import app.pacinglab.core.database.codec.StreamCodec
import app.pacinglab.core.database.entity.MeasurementEntity
import app.pacinglab.core.database.entity.SleepSessionEntity
import app.pacinglab.core.model.HeartRateSeries
import app.pacinglab.core.model.Measurement
import app.pacinglab.core.model.MeasurementKind
import app.pacinglab.core.model.SleepSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

/** Persists daily measurements (resting HR, HRV, VO2max, ...) and sleep sessions. */
@Singleton
class MeasurementStore @Inject constructor(private val database: PacingLabDatabase) {
    private val measurements = database.measurementDao()
    private val sleep = database.sleepDao()

    /**
     * Counts the writes to everything a night is made of: sleep, measurements and the watch app's nightly values
     * ([DailyVitalsStore]). A value read after seeing a count includes at least that many writes.
     */
    val nightWrites: StateFlow<Long> = database.nightWrites.asStateFlow()

    suspend fun saveMeasurements(values: List<Measurement>) {
        if (values.isEmpty()) return
        val rows = values.map {
            MeasurementEntity(
                sourceRecordId = it.sourceRecordId,
                kind = it.kind.name,
                timeMs = it.time.toEpochMilli(),
                zoneOffsetSeconds = it.zoneOffset?.totalSeconds,
                value = it.value,
                origin = it.origin,
            )
        }
        database.writingNights { measurements.upsert(rows) }
    }

    fun observeMeasurements(kind: MeasurementKind, from: Instant, to: Instant): Flow<List<Measurement>> =
        measurements.observe(kind.name, from.toEpochMilli(), to.toEpochMilli()).map { rows -> rows.map { it.toDomain(kind) } }

    /** Every measurement of [kind] stored now, oldest first. */
    suspend fun allMeasurements(kind: MeasurementKind): List<Measurement> = measurements.all(kind.name).map { it.toDomain(kind) }

    private fun MeasurementEntity.toDomain(kind: MeasurementKind) = Measurement(
        sourceRecordId = sourceRecordId,
        kind = kind,
        time = Instant.ofEpochMilli(timeMs),
        zoneOffset = zoneOffsetSeconds?.let(ZoneOffset::ofTotalSeconds),
        value = value,
        origin = origin,
    )

    suspend fun saveSleep(sessions: List<SleepSession>) {
        if (sessions.isEmpty()) return
        val rows = sessions.map {
            SleepSessionEntity(
                sourceRecordId = it.sourceRecordId,
                startMs = it.start.toEpochMilli(),
                endMs = it.end.toEpochMilli(),
                zoneOffsetSeconds = it.zoneOffset?.totalSeconds,
                origin = it.origin,
                stages = StreamCodec.encodeSleepStages(it.stages),
                heartRate = it.heartRate.takeUnless { hr -> hr.isEmpty() }?.let(StreamCodec::encodeHeartRate),
            )
        }
        database.writingNights { sleep.upsert(rows) }
    }

    /** Replaces the heart rate stored with a sleep session. */
    suspend fun saveSleepHeartRate(recordId: String, heartRate: HeartRateSeries) {
        val encoded = heartRate.takeUnless { it.isEmpty() }?.let(StreamCodec::encodeHeartRate)
        database.writingNights { sleep.updateHeartRate(recordId, encoded) }
    }

    /** Sleep sessions whose time span intersects [from, to], without their heart rate. */
    suspend fun sleepOverlapping(from: Instant, to: Instant): List<SleepSession> =
        sleep.overlapping(from.toEpochMilli(), to.toEpochMilli()).map { it.toDomain(withHeartRate = false) }

    /** Every sleep session stored now with its heart rate, oldest first. */
    suspend fun allSleep(): List<SleepSession> = sleep.all().map { it.toDomain(withHeartRate = true) }

    fun observeSleep(from: Instant, to: Instant): Flow<List<SleepSession>> =
        sleep.observe(from.toEpochMilli(), to.toEpochMilli()).map { rows -> rows.map { it.toDomain(withHeartRate = true) } }

    private fun SleepSessionEntity.toDomain(withHeartRate: Boolean) = SleepSession(
        sourceRecordId = sourceRecordId,
        start = Instant.ofEpochMilli(startMs),
        end = Instant.ofEpochMilli(endMs),
        zoneOffset = zoneOffsetSeconds?.let(ZoneOffset::ofTotalSeconds),
        origin = origin,
        stages = StreamCodec.decodeSleepStages(stages),
        heartRate = heartRate?.takeIf { withHeartRate }?.let(StreamCodec::decodeHeartRate) ?: HeartRateSeries.EMPTY,
    )

    /** Deletes measurements and sleep sessions with these source ids; unknown ids are ignored. */
    suspend fun delete(recordIds: List<String>) {
        if (recordIds.isEmpty()) return
        database.writingNights {
            recordIds.chunked(500).forEach {
                measurements.delete(it)
                sleep.delete(it)
            }
        }
    }
}

/**
 * Runs [write] and counts it in [PacingLabDatabase.nightWrites], also when it fails or is cancelled: some of it may
 * have reached the database, and one count too many only costs a calculation.
 */
internal suspend fun PacingLabDatabase.writingNights(write: suspend () -> Unit) {
    try {
        write()
    } finally {
        nightWrites.update { it + 1 }
    }
}
