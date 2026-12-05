package app.pacinglab.core.healthconnect

import android.annotation.SuppressLint
import android.health.connect.HealthConnectException
import android.health.connect.ReadRecordsRequestUsingFilters
import android.health.connect.ReadRecordsResponse
import android.health.connect.changelog.ChangeLogsRequest
import android.health.connect.changelog.ChangeLogsResponse
import android.os.OutcomeReceiver
import android.util.Log
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.impl.platform.records.toSdkRecord
import androidx.health.connect.client.impl.platform.request.toPlatformRequest
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.request.ReadRecordsRequest
import app.pacinglab.core.healthconnect.source.ChangesPage
import app.pacinglab.core.healthconnect.source.RecordPage
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import android.health.connect.datatypes.DistanceRecord as PlatformDistanceRecord
import android.health.connect.datatypes.IntervalRecord as PlatformIntervalRecord
import android.health.connect.datatypes.Record as PlatformRecord
import android.health.connect.datatypes.StepsRecord as PlatformStepsRecord

/*
 * Reads that survive records the client library cannot represent.
 *
 * Health Connect stores interval records whose start equals their end, but the client library (1.1.0, and
 * still 1.2.0-alpha06) requires the start to come first for distance, steps, sessions and most other interval
 * types. It converts a whole page at once, so one such record makes every read and every change page that
 * holds it throw "startTime must be before endTime", and the sync stops there for good (2026-12-05: the phone's
 * own step counting in Health Connect wrote a distance and a step record at one instant, and the distance
 * changes failed on every sync from then on).
 *
 * When the client fails that way, the same request goes to the platform's Health Connect API, which the client
 * itself wraps from Android 14 (the app's minimum), and the records are converted one at a time with the
 * client's own converter. A distance or step count stamped at a single instant is spread over one millisecond,
 * which keeps its amount; any other record the client refuses is left out. The converters are restricted to
 * the client library, hence the suppressions; a client update that changes them fails to compile here.
 */

/** [androidx.health.connect.client.HealthConnectClient.readRecords], tolerant of records the client refuses. */
internal suspend fun <T : Record> HealthConnectManager.readRecordsTolerantly(request: ReadRecordsRequest<T>): RecordPage<T> = try {
    val response = client.readRecords(request)
    RecordPage(response.records, response.pageToken)
} catch (refused: IllegalArgumentException) {
    val response = platformCall<ReadRecordsResponse<PlatformRecord>> { receiver ->
        platform.readRecords(platformRequest(request), DIRECT, receiver)
    }

    @Suppress("UNCHECKED_CAST")
    val records = convertTolerantly(response.records, refused) as List<T>
    RecordPage(records, response.nextPageToken.takeIf { it != NO_PAGE_TOKEN }?.toString())
}

/** [androidx.health.connect.client.HealthConnectClient.getChanges], tolerant of records the client refuses. */
internal suspend fun HealthConnectManager.changesTolerantly(token: String): ChangesPage = try {
    val response = client.getChanges(token)
    ChangesPage(
        upserted = response.changes.filterIsInstance<UpsertionChange>().map { it.record },
        deletedIds = response.changes.filterIsInstance<DeletionChange>().map { it.recordId },
        nextToken = response.nextChangesToken,
        hasMore = response.hasMore,
        tokenExpired = response.changesTokenExpired,
    )
} catch (refused: IllegalArgumentException) {
    try {
        val response = platformCall<ChangeLogsResponse> { receiver ->
            platform.getChangeLogs(ChangeLogsRequest.Builder(token).build(), DIRECT, receiver)
        }
        ChangesPage(
            upserted = convertTolerantly(response.upsertedRecords, refused),
            deletedIds = response.deletedLogs.map { it.deletedRecordId },
            nextToken = response.nextChangesToken,
            hasMore = response.hasMorePages(),
            tokenExpired = false,
        )
    } catch (e: HealthConnectException) {
        // The client reads an invalid argument as an expired token; do the same.
        if (e.errorCode != HealthConnectException.ERROR_INVALID_ARGUMENT) throw e
        ChangesPage(upserted = emptyList(), deletedIds = emptyList(), nextToken = "", hasMore = false, tokenExpired = true)
    }
}

/**
 * Each record as the client would return it. Records the client refuses are mended where that keeps their
 * meaning, otherwise left out. If none needed either, the client failed for another reason: [refused] is thrown.
 */
@SuppressLint("RestrictedApi")
internal fun convertTolerantly(records: List<PlatformRecord>, refused: IllegalArgumentException): List<Record> {
    var troubled = false
    val converted = records.mapNotNull { record ->
        try {
            record.toSdkRecord()
        } catch (e: IllegalArgumentException) {
            troubled = true
            val mended = record.spreadOverOneMillisecond()?.let { runCatching { it.toSdkRecord() }.getOrNull() }
            Log.w(TAG, "${if (mended != null) "Mended" else "Left out"} ${record.describe()}: ${e.message}")
            mended
        }
    }
    if (!troubled) throw refused
    return converted
}

/** A distance or step count stamped at a single instant, ending one millisecond later; null for anything else. */
private fun PlatformRecord.spreadOverOneMillisecond(): PlatformRecord? {
    if (this !is PlatformIntervalRecord || startTime != endTime) return null
    val end = startTime.plusMillis(1)
    return when (this) {
        is PlatformDistanceRecord -> PlatformDistanceRecord.Builder(metadata, startTime, end, distance)
            .setStartZoneOffset(startZoneOffset)
            .setEndZoneOffset(endZoneOffset)
            .build()

        is PlatformStepsRecord -> PlatformStepsRecord.Builder(metadata, startTime, end, count)
            .setStartZoneOffset(startZoneOffset)
            .setEndZoneOffset(endZoneOffset)
            .build()

        else -> null
    }
}

private fun PlatformRecord.describe(): String {
    val span = (this as? PlatformIntervalRecord)?.let { " from ${it.startTime} to ${it.endTime}" }.orEmpty()
    return "${javaClass.simpleName} ${metadata.id} of ${metadata.dataOrigin.packageName}$span"
}

@SuppressLint("RestrictedApi")
@Suppress("UNCHECKED_CAST")
private fun platformRequest(request: ReadRecordsRequest<*>): ReadRecordsRequestUsingFilters<PlatformRecord> =
    request.toPlatformRequest() as ReadRecordsRequestUsingFilters<PlatformRecord>

/**
 * Calls the platform and waits for its answer. Its errors arrive as they are, not as the client would have
 * translated them (that translation is internal to the client); the rate-limit check reads both.
 */
private suspend fun <R> platformCall(start: (OutcomeReceiver<R, HealthConnectException>) -> Unit): R =
    suspendCancellableCoroutine { continuation ->
        start(
            object : OutcomeReceiver<R, HealthConnectException> {
                override fun onResult(result: R) = continuation.resume(result)

                override fun onError(error: HealthConnectException) = continuation.resumeWithException(error)
            },
        )
    }

/** Runs the platform's callback on its own thread; resuming the coroutine moves on to the caller's dispatcher. */
private val DIRECT = Executor { it.run() }

/** What the platform returns as the next page token after the last page. */
private const val NO_PAGE_TOKEN = -1L

private const val TAG = "PacingLab"
