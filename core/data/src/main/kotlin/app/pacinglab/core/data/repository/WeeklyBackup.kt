package app.pacinglab.core.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** Why the weekly backup did not reach its file. */
enum class WeeklyBackupProblem {
    /** The file could not be written, perhaps only this time; the next day tries again. */
    NOT_WRITTEN,

    /** The app may no longer write the file; it has to be chosen again. */
    NO_ACCESS,

    /** Most entries are gone from this phone, so the file, which still has them, was left alone. */
    FEWER_ENTRIES,
}

/**
 * The weekly backup while it is on.
 *
 * @property file the name of its file, when the storage gives one.
 * @property last when the file was last written.
 * @property problem what kept the latest attempt from it; null when that went well.
 */
data class WeeklyBackupState(val file: String?, val last: Instant, val problem: WeeklyBackupProblem? = null) {
    /** Whether the athlete has to act. A file that could not be written is tried again for a few days first. */
    fun stopped(now: Instant): Boolean = when (problem) {
        null -> false
        WeeklyBackupProblem.NOT_WRITTEN -> now >= last.plus(PATIENCE)
        WeeklyBackupProblem.NO_ACCESS, WeeklyBackupProblem.FEWER_ENTRIES -> true
    }

    private companion object {
        val PATIENCE: Duration = Duration.ofDays(10)
    }
}

/**
 * Writes the athlete's entries once a week to one file, which they place once with the system file picker.
 *
 * One file written over, rather than a new one each week, because cloud storage such as Google Drive lets other apps
 * create a file but not choose a folder. The storage app uploads the file; this app only writes it.
 */
@Singleton
class WeeklyBackup @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val files: BackupFiles,
    private val backup: BackupRepository,
    private val dataStore: DataStore<Preferences>,
    private val clock: Clock,
) {
    /**
     * Backs up to [uri] now and every week from here on, in place of the file used before. Throws what
     * [BackupFiles.write] does, and then changes nothing.
     */
    suspend fun start(uri: Uri): BackupSummary {
        // Without this the permission to write ends with the app's process.
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val previous = dataStore.data.first()[FILE]
        val summary = try {
            files.write(uri, backup.export())
        } catch (e: Exception) {
            if (previous != uri.toString()) release(uri)
            throw e
        }
        val name = nameOf(uri)
        dataStore.edit {
            it[FILE] = uri.toString()
            if (name == null) it.remove(FILE_NAME) else it[FILE_NAME] = name
            it.written(summary)
        }
        if (previous != null && previous != uri.toString()) release(Uri.parse(previous))
        schedule()
        return summary
    }

    /** Ends the weekly backup; its file stays where it is. */
    suspend fun stop() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        val file = dataStore.data.first()[FILE]
        dataStore.edit { prefs -> KEYS.forEach { prefs.remove(it) } }
        file?.let { release(Uri.parse(it)) }
    }

    /** Sets the daily look at whether a backup is due, while the weekly backup is on. */
    suspend fun schedule() {
        if (FILE !in dataStore.data.first()) return
        val request = PeriodicWorkRequestBuilder<WeeklyBackupWorker>(LOOK)
            .setInitialDelay(LOOK)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Writes the backup if it is on and the last one is a week old. */
    suspend fun run() {
        val prefs = dataStore.data.first()
        val file = prefs[FILE] ?: return
        val last = Instant.ofEpochMilli(prefs[WRITTEN_AT] ?: 0)
        val now = clock.instant()
        if (now >= last && now < last.plus(INTERVAL)) return
        val exported = backup.export()
        val outcome = if (exported.summary.entries * 2 < (prefs[ENTRIES] ?: 0)) {
            // A damaged database is replaced by an empty one; the file is then the only place that has the entries.
            WeeklyBackupProblem.FEWER_ENTRIES
        } else {
            write(Uri.parse(file), exported)
        }
        dataStore.edit {
            when {
                // Switched off or moved to another file in the meantime.
                it[FILE] != file -> Unit

                outcome == null -> it.written(exported.summary)

                else -> it[PROBLEM] = outcome.name
            }
        }
    }

    private suspend fun write(uri: Uri, exported: ExportedBackup): WeeklyBackupProblem? = try {
        files.write(uri, exported)
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: SecurityException) {
        Log.w("PacingLab", "No access to the weekly backup's file", e)
        WeeklyBackupProblem.NO_ACCESS
    } catch (e: Exception) {
        // Storage apps pass on whatever went wrong on their side, not only input and output errors.
        Log.w("PacingLab", "The weekly backup was not written", e)
        WeeklyBackupProblem.NOT_WRITTEN
    }

    private fun MutablePreferences.written(summary: BackupSummary) {
        this[WRITTEN_AT] = clock.millis()
        this[ENTRIES] = summary.entries
        remove(PROBLEM)
    }

    private fun release(uri: Uri) {
        try {
            context.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Already gone, with the storage app or its account.
        }
    }

    private suspend fun nameOf(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { row ->
                if (row.moveToFirst()) row.getString(0) else null
            }
        } catch (_: RuntimeException) {
            null
        }
    }

    companion object {
        /** The suggested name of the file. */
        const val FILE_NAME_SUGGESTION = "pacinglab-weekly-backup.json"
        private const val WORK = "weekly-backup"
        private val LOOK: Duration = Duration.ofDays(1)

        /** A week, less half a day so that a look at a slightly earlier hour does not put the backup off by a day. */
        private val INTERVAL: Duration = Duration.ofDays(7).minusHours(12)

        private val FILE = stringPreferencesKey("weekly_backup_file")
        private val FILE_NAME = stringPreferencesKey("weekly_backup_file_name")
        private val WRITTEN_AT = longPreferencesKey("weekly_backup_at")
        private val ENTRIES = intPreferencesKey("weekly_backup_entries")
        private val PROBLEM = stringPreferencesKey("weekly_backup_problem")
        private val KEYS = listOf(FILE, FILE_NAME, WRITTEN_AT, ENTRIES, PROBLEM)

        /** The file's address names the athlete's storage account, and the permission to write it is this installation's. */
        internal val DEVICE_KEYS: Set<String> = KEYS.map { it.name }.toSet()

        /** The weekly backup as [values] hold it; null while it is off. */
        internal fun read(values: Preferences): WeeklyBackupState? = if (FILE !in values) {
            null
        } else {
            WeeklyBackupState(
                file = values[FILE_NAME],
                last = Instant.ofEpochMilli(values[WRITTEN_AT] ?: 0),
                problem = values[PROBLEM]?.let { name -> WeeklyBackupProblem.entries.firstOrNull { it.name == name } },
            )
        }
    }
}

/** The daily look at whether the weekly backup is due. */
@HiltWorker
class WeeklyBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val weekly: WeeklyBackup,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        weekly.run()
        return Result.success()
    }
}
