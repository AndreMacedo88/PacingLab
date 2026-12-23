package app.pacinglab.core.data.repository

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import app.pacinglab.core.data.testDataStore
import app.pacinglab.core.database.PacingLabDatabase
import app.pacinglab.core.database.store.EffortStore
import app.pacinglab.core.database.store.ExcludedWorkoutStore
import app.pacinglab.core.database.store.MeasurementStore
import app.pacinglab.core.database.store.PhysiologyStore
import app.pacinglab.core.database.store.RaceResultStore
import app.pacinglab.core.database.store.ReactionTestStore
import app.pacinglab.core.database.store.WellnessStore
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileNotFoundException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class WeeklyBackupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = MovingClock(Instant.parse("2026-11-02T18:00:00Z"))
    private val database = Room.inMemoryDatabaseBuilder(context, PacingLabDatabase::class.java).setDriver(AndroidSQLiteDriver()).build()
    private val dataStore = testDataStore(listOf(DashboardMigration.dataMigration))
    private val wellness = WellnessStore(database)
    private val backup = BackupRepository(
        PhysiologyStore(database),
        MeasurementStore(database),
        wellness,
        EffortStore(database),
        ReactionTestStore(database),
        ExcludedWorkoutStore(database),
        RaceResultStore(database),
        dataStore,
        clock,
    )
    private val weekly = WeeklyBackup(context, BackupFiles(context, backup), backup, dataStore, clock)
    private val storage = Robolectric.buildContentProvider(Storage::class.java).create(AUTHORITY).get()
    private val file = Uri.parse("content://$AUTHORITY/weekly.json")

    @Before
    fun setUp() = WorkManagerTestInitHelper.initializeTestWorkManager(context)

    @After
    fun tearDown() = database.close()

    private suspend fun rate(mornings: Int) = repeat(mornings) { wellness.setRested(FIRST_MORNING.plusDays(it.toLong()), 1 + it % 5) }

    private suspend fun state() = backup.observeState().first().weekly

    private fun mornings(name: String = "weekly.json") = JSONObject(storage.file(name).readText()).getJSONArray("mornings").length()

    private fun permissions() = context.contentResolver.persistedUriPermissions.map { it.uri }

    private fun works() = WorkManager.getInstance(context).getWorkInfosForUniqueWork("weekly-backup").get().map { it.state }

    @Test
    fun `it writes at once and then over the same file every week`() = runTest {
        rate(12)

        assertThat(weekly.start(file).entries).isEqualTo(12)

        assertThat(mornings()).isEqualTo(12)
        assertThat(state()).isEqualTo(WeeklyBackupState("weekly.json", clock.instant()))
        assertThat(permissions()).containsExactly(file)
        assertThat(works()).containsExactly(WorkInfo.State.ENQUEUED)

        rate(18)
        clock.forward(Duration.ofDays(6))
        weekly.run()
        assertThat(mornings()).isEqualTo(12)

        // An hour short of the week, as a daily look may come a little earlier.
        clock.forward(Duration.ofHours(23))
        weekly.run()
        assertThat(mornings()).isEqualTo(18)
        assertThat(state()?.last).isEqualTo(clock.instant())
        assertThat(backup.observeState().first().changed).isFalse()
    }

    @Test
    fun `a file with fewer entries is written over in full`() = runTest {
        rate(40)
        weekly.start(file)
        val before = storage.file("weekly.json").length()
        repeat(10) { wellness.clear(FIRST_MORNING.plusDays(it.toLong())) }

        clock.forward(Duration.ofDays(7))
        weekly.run()

        assertThat(mornings()).isEqualTo(30)
        assertThat(storage.file("weekly.json").length() < before).isTrue()
    }

    @Test
    fun `a phone that lost its entries leaves the file alone until they are back`() = runTest {
        rate(40)
        weekly.start(file)
        val saved = storage.file("weekly.json").readText()
        repeat(40) { wellness.clear(FIRST_MORNING.plusDays(it.toLong())) }

        clock.forward(Duration.ofDays(7))
        weekly.run()

        assertThat(storage.file("weekly.json").readText()).isEqualTo(saved)
        assertThat(state()?.problem).isEqualTo(WeeklyBackupProblem.FEWER_ENTRIES)
        assertThat(backup.observeDue().first()).isNotNull()

        backup.restore(saved)
        weekly.run()
        assertThat(state()).isEqualTo(WeeklyBackupState("weekly.json", clock.instant()))
        assertThat(backup.observeDue().first()).isNull()
    }

    @Test
    fun `a file that cannot be written is tried every day and reported once that has lasted`() = runTest {
        rate(12)
        weekly.start(file)
        storage.failure = FileNotFoundException("offline")

        clock.forward(Duration.ofDays(7))
        weekly.run()
        assertThat(state()?.problem).isEqualTo(WeeklyBackupProblem.NOT_WRITTEN)
        assertThat(backup.observeDue().first()).isNull()

        clock.forward(Duration.ofDays(4))
        weekly.run()
        assertThat(backup.observeDue().first()).isNotNull()

        storage.failure = null
        weekly.run()
        assertThat(state()?.problem).isNull()
        assertThat(backup.observeDue().first()).isNull()
    }

    @Test
    fun `lost access is reported at once, whatever the reminder setting`() = runTest {
        rate(12)
        weekly.start(file)
        UserPreferencesRepository(dataStore).setBackupReminder(false)
        storage.failure = SecurityException("account removed")

        clock.forward(Duration.ofDays(7))
        weekly.run()

        assertThat(state()?.problem).isEqualTo(WeeklyBackupProblem.NO_ACCESS)
        assertThat(backup.observeDue().first()).isNotNull()
    }

    @Test
    fun `an unexpected error of the storage app counts as not written`() = runTest {
        rate(12)
        weekly.start(file)
        storage.failure = IllegalStateException("not signed in")

        clock.forward(Duration.ofDays(7))
        weekly.run()

        assertThat(state()?.problem).isEqualTo(WeeklyBackupProblem.NOT_WRITTEN)
    }

    @Test
    fun `a first backup that fails leaves it off`() = runTest {
        storage.failure = FileNotFoundException("offline")

        assertFailure { weekly.start(file) }.isInstanceOf(FileNotFoundException::class)

        assertThat(state()).isNull()
        assertThat(permissions()).isEmpty()
        assertThat(works()).isEmpty()
    }

    @Test
    fun `another file takes the place of the first, and switching off keeps the file`() = runTest {
        rate(12)
        weekly.start(file)
        val other = Uri.parse("content://$AUTHORITY/other.json")
        weekly.start(other)

        assertThat(permissions()).containsExactly(other)
        assertThat(works()).containsExactly(WorkInfo.State.ENQUEUED)

        weekly.stop()

        assertThat(state()).isNull()
        assertThat(permissions()).isEmpty()
        assertThat(works()).containsExactly(WorkInfo.State.CANCELLED)
        assertThat(mornings("other.json")).isEqualTo(12)
        clock.forward(Duration.ofDays(30))
        rate(20)
        weekly.run()
        assertThat(mornings("other.json")).isEqualTo(12)
    }

    @Test
    fun `the file's address stays out of the backup`() = runTest {
        rate(12)
        weekly.start(file)
        clock.forward(Duration.ofDays(7))
        weekly.run()

        assertThat(storage.file("weekly.json").readText()).doesNotContain("weekly_backup")
        assertThat(storage.file("weekly.json").readText()).doesNotContain(AUTHORITY)
    }

    /** Stands in for a storage app such as Google Drive; every document is a file, and [failure] breaks them all. */
    class Storage : ContentProvider() {
        var failure: Exception? = null

        fun file(name: String) = File(context!!.cacheDir, name)

        override fun onCreate() = true

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            failure?.let { throw it }
            return ParcelFileDescriptor.open(file(uri.lastPathSegment!!), ParcelFileDescriptor.parseMode(mode))
        }

        override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor =
            MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME)).apply { addRow(arrayOf(uri.lastPathSegment)) }

        override fun getType(uri: Uri) = BackupRepository.MIME_TYPE

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0

        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0
    }

    private class MovingClock(private var now: Instant) : Clock() {
        fun forward(by: Duration) {
            now += by
        }

        override fun instant(): Instant = now

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this
    }

    private companion object {
        const val AUTHORITY = "storage.test"
        val FIRST_MORNING: LocalDate = LocalDate.of(2026, 9, 1)
    }
}
