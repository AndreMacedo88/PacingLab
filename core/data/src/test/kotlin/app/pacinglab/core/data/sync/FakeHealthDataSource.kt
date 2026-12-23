package app.pacinglab.core.data.sync

import app.pacinglab.core.model.HeartRateSeries
import app.pacinglab.core.model.Measurement
import app.pacinglab.core.model.MeasurementKind
import app.pacinglab.core.model.SleepSession
import app.pacinglab.core.model.SourceWorkout
import app.pacinglab.core.model.StepCount
import app.pacinglab.core.model.WorkoutStreams
import app.pacinglab.core.model.source.ChangeBatch
import app.pacinglab.core.model.source.ChangeChannel
import app.pacinglab.core.model.source.HealthDataSource
import app.pacinglab.core.model.source.RateLimitedException
import java.io.IOException
import java.time.Instant

/** In-memory [HealthDataSource] with a change log, failure injection and token expiry. */
class FakeHealthDataSource : HealthDataSource {
    val workouts = mutableMapOf<String, SourceWorkout>()
    val streams = mutableMapOf<String, WorkoutStreams>()
    val measurements = mutableMapOf<String, Measurement>()
    val sleep = mutableMapOf<String, SleepSession>()

    /** Heart rate outside workouts, by recording app, as the watch writes it all day. */
    val heartRate = mutableMapOf<String, HeartRateSeries>()
    var channels: Set<ChangeChannel> = ChangeChannel.entries.toSet()

    /** readWorkouts fails for windows starting before this instant, once per assignment. */
    var failReadsBefore: Instant? = null

    /** Channels whose token has expired; a fresh token takes a channel out. */
    private val expiredChannels = mutableSetOf<ChangeChannel>()

    /** How many workouts had their streams read, repeats included. */
    var streamReads = 0
        private set

    /** The next readStreams call fails. */
    var failNextStreams = false

    /** The next call of any kind is refused with a rate limit. */
    var rateLimitNextCall = false

    /** Whether routes are delivered; Health Connect withholds them from apps in the background. */
    var routesAvailable = true

    var workoutReads = 0
        private set

    private val log = mutableListOf<Pair<ChangeChannel, Any>>()

    fun addWorkout(workout: SourceWorkout, workoutStreams: WorkoutStreams = WorkoutStreams.EMPTY) {
        workouts[workout.sourceRecordId] = workout
        streams[workout.sourceRecordId] = workoutStreams
        log += ChangeChannel.WORKOUTS to workout
    }

    fun deleteWorkout(id: String) {
        workouts.remove(id)
        streams.remove(id)
        log += ChangeChannel.WORKOUTS to Deleted(id)
    }

    /** New stream records for a workout, logged as a change in each of [changed]. */
    fun replaceStreams(id: String, workoutStreams: WorkoutStreams, vararg changed: ChangeChannel = arrayOf(ChangeChannel.HEART_RATE)) {
        streams[id] = workoutStreams
        val workout = workouts.getValue(id)
        changed.forEach { log += it to (workout.start..workout.end) }
    }

    fun addSleep(session: SleepSession) {
        sleep[session.sourceRecordId] = session
        log += ChangeChannel.SLEEP to session
    }

    /** Heart rate written by [origin], logged as a change over its time span. */
    fun addHeartRate(origin: String, series: HeartRateSeries) {
        val existing = heartRate[origin] ?: HeartRateSeries.EMPTY
        val merged = (
            existing.times.indices.map { existing.times[it] to existing.bpm[it] } +
                series.times.indices.map { series.times[it] to series.bpm[it] }
            )
            .sortedBy { it.first }
            .distinctBy { it.first }
        heartRate[origin] = HeartRateSeries(merged.map { it.first }.toLongArray(), merged.map { it.second }.toIntArray())
        log += ChangeChannel.HEART_RATE to (Instant.ofEpochMilli(series.times.first())..Instant.ofEpochMilli(series.times.last()))
    }

    fun addMeasurement(measurement: Measurement) {
        measurements[measurement.sourceRecordId] = measurement
        log += ChangeChannel.forMeasurement(measurement.kind) to measurement
    }

    /** Changes Health Connect would hold without recording them in the log (lost to token expiry). */
    fun deleteWorkoutSilently(id: String) {
        workouts.remove(id)
        streams.remove(id)
    }

    override suspend fun availableChannels(): Set<ChangeChannel> = channels

    override suspend fun earliestWorkoutTime(): Instant? = workouts.values.minOfOrNull { it.start }

    override suspend fun readWorkouts(from: Instant, to: Instant): List<SourceWorkout> {
        checkRateLimit()
        workoutReads++
        failReadsBefore?.let { limit ->
            if (from < limit) {
                failReadsBefore = null
                throw IOException("Simulated rate limit")
            }
        }
        return workouts.values
            .filter { it.start >= from && it.start < to }
            .map { if (routesAvailable) it else it.copy(route = null) }
    }

    override suspend fun readStreams(workouts: List<SourceWorkout>): Map<String, WorkoutStreams> {
        if (failNextStreams) {
            failNextStreams = false
            throw IOException("Simulated failure")
        }
        streamReads += workouts.size
        return workouts.associate { it.sourceRecordId to (streams[it.sourceRecordId] ?: WorkoutStreams.EMPTY) }
    }

    override suspend fun readMeasurements(kind: MeasurementKind, from: Instant, to: Instant): List<Measurement> =
        measurements.values.filter { it.kind == kind && it.time >= from && it.time < to }

    override suspend fun readSleep(from: Instant, to: Instant): List<SleepSession> =
        sleep.values.filter { it.start >= from && it.start < to }

    override suspend fun readHeartRate(from: Instant, to: Instant, origin: String): HeartRateSeries {
        val series = heartRate[origin] ?: return HeartRateSeries.EMPTY
        val inside = series.times.indices.filter { series.times[it] in from.toEpochMilli()..to.toEpochMilli() }
        return HeartRateSeries(LongArray(inside.size) { series.times[inside[it]] }, IntArray(inside.size) { series.bpm[inside[it]] })
    }

    override suspend fun readHeartRate(from: Instant, to: Instant): HeartRateSeries =
        heartRate.keys.map { readHeartRate(from, to, it) }.maxByOrNull { it.size } ?: HeartRateSeries.EMPTY

    /** Step counts by origin, as the watch and the phone write them. */
    val steps = mutableListOf<StepCount>()

    override suspend fun readSteps(from: Instant, to: Instant): List<StepCount> = steps.filter { it.end > from && it.start < to }

    /** The token given out for [channel] expires. */
    fun expireToken(channel: ChangeChannel) {
        expiredChannels += channel
    }

    /** Every token given out so far expires, as after a month without a sync. */
    fun expireAllTokens() {
        expiredChannels += ChangeChannel.entries
    }

    override suspend fun changesToken(channel: ChangeChannel): String {
        expiredChannels -= channel
        return log.size.toString()
    }

    override suspend fun readChanges(channel: ChangeChannel, token: String): ChangeBatch {
        checkRateLimit()
        if (channel in expiredChannels) {
            return ChangeBatch(nextToken = token, hasMore = false, tokenExpired = true)
        }
        val entries = log.drop(token.toInt()).filter { it.first == channel }.map { it.second }
        return ChangeBatch(
            workouts = entries.filterIsInstance<SourceWorkout>().map { if (routesAvailable) it else it.copy(route = null) },
            measurements = entries.filterIsInstance<Measurement>(),
            sleep = entries.filterIsInstance<SleepSession>(),
            affectedSpans = entries.filterIsInstance<ClosedRange<*>>().map {
                @Suppress("UNCHECKED_CAST")
                it as ClosedRange<Instant>
            },
            deletedRecordIds = entries.filterIsInstance<Deleted>().map { it.id },
            nextToken = log.size.toString(),
            hasMore = false,
        )
    }

    private fun checkRateLimit() {
        if (rateLimitNextCall) {
            rateLimitNextCall = false
            throw RateLimitedException("Simulated rate limit")
        }
    }

    private data class Deleted(val id: String)
}
