package app.pacinglab.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.pacinglab.core.data.reminder.GymEffortReminder
import app.pacinglab.core.data.reminder.IllnessNotice
import app.pacinglab.core.data.reminder.MorningCheck
import app.pacinglab.core.data.reminder.MorningReminder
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

/** How many items of each kind a backup held or a restore brought back. */
data class BackupSummary(
    val physiology: Int,
    val tests: Int,
    val mornings: Int,
    val efforts: Int,
    val settings: Int,
    val reactionTests: Int = 0,
    val excluded: Int = 0,
) {
    /** Entries, settings not counted. */
    val entries: Int get() = physiology + tests + mornings + efforts + reactionTests + excluded
}

/** A backup as JSON [text], with what it holds; [fingerprint] tells later whether the entries have changed since. */
data class ExportedBackup(val text: String, val summary: BackupSummary, val created: Instant, val fingerprint: Int)

/**
 * How far the entries on this phone are covered by a backup.
 *
 * @property entries what was entered by hand and exists only on this phone, settings not counted.
 * @property last when the last backup was made (or the one restored here was); null when there is none.
 * @property changed entries were added, changed or removed since then.
 * @property weekly the weekly backup; null while it is off.
 */
data class BackupState(val entries: Int, val last: Instant?, val changed: Boolean, val weekly: WeeklyBackupState? = null) {
    /** Whether it is time to ask for a new backup: not for a handful of first entries, and at most once a month. */
    fun due(now: Instant): Boolean = changed && if (last == null) entries >= FIRST_ENTRIES else now >= last.plus(INTERVAL)

    companion object {
        const val FIRST_ENTRIES = 10
        val INTERVAL: Duration = Duration.ofDays(30)
    }
}

/** Why a file could not be restored. */
class BackupFormatException(val reason: Reason, cause: Throwable? = null) : Exception(reason.name, cause) {
    enum class Reason { NOT_A_BACKUP, NEWER_VERSION, UNREADABLE_VALUE }
}

/**
 * Everything the athlete entered by hand, which Health Connect cannot give back: heart rate values with
 * their dates, VO2max tests, races and time trials, morning ratings, gym effort ratings, reaction tests, workouts left out of the estimates
 * and every setting, dashboards and zone boundaries included. Workouts, nights and measurements are left out; a sync brings them back.
 *
 * The file is plain JSON, so it also moves data between the debug and release builds. Restoring
 * merges: an entry in the backup replaces the one of the same day or workout, other entries stay, and
 * every setting in the backup takes its value from it. What describes the installation rather than the
 * athlete ([DEVICE_KEYS]: whether Google Health is connected here, when it was last read, the last
 * reminder and backup, the weekly backup's file) is neither written nor restored, so a restore on another phone or
 * build does not claim a connection that only Google's consent can give.
 */
@Singleton
class BackupRepository @Inject constructor(
    private val physiology: PhysiologyStore,
    private val measurements: MeasurementStore,
    private val wellness: WellnessStore,
    private val efforts: EffortStore,
    private val reactions: ReactionTestStore,
    private val excluded: ExcludedWorkoutStore,
    private val races: RaceResultStore,
    private val dataStore: DataStore<Preferences>,
    private val clock: Clock,
) {
    /** The backup, to be written to a file and then reported to [saved]. */
    suspend fun export(): ExportedBackup {
        val created = clock.instant()
        val entries = observeEntries().first()
        val settings = dataStore.data.first().asMap().filterKeys { it.name !in DEVICE_KEYS }

        val json = JSONObject()
            .put("app", APP)
            .put("format", FORMAT)
            .put("created", created.toString())
        entries.arrays().forEach { (name, values) -> json.put(name, values) }
        json.put("settings", JSONArray(settings.map { (key, value) -> setting(key.name, value) }))
        return ExportedBackup(json.toString(2), entries.summary(settings.size), created, entries.fingerprint())
    }

    /** Notes that [backup] has reached its file. */
    suspend fun saved(backup: ExportedBackup) {
        dataStore.edit { it.covered(backup.created, backup.fingerprint) }
    }

    /** What a backup covers now, and again with every entry. */
    fun observeState(): Flow<BackupState> = combine(
        observeEntries(),
        dataStore.data.map { Triple(it[SAVED_AT], it[FINGERPRINT], WeeklyBackup.read(it)) }.distinctUntilChanged(),
    ) { entries, (savedAt, fingerprint, weekly) ->
        BackupState(
            entries = entries.count,
            last = savedAt?.let(Instant::ofEpochMilli),
            changed = if (fingerprint == null) entries.count > 0 else fingerprint != entries.fingerprint(),
            weekly = weekly,
        )
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    /** The state while a new backup is due and the athlete wants to be reminded, or the weekly one has stopped; null otherwise. */
    fun observeDue(): Flow<BackupState?> = combine(
        observeState(),
        dataStore.data.map { UserPreferencesRepository.read(it).backupReminder }.distinctUntilChanged(),
    ) { state, wanted ->
        val now = clock.instant()
        state.takeIf { it.weekly?.stopped(now) == true || (wanted && it.due(now)) }
    }.distinctUntilChanged()

    private fun observeEntries(): Flow<Entries> = combine(
        combine(
            physiology.observe(),
            measurements.observeMeasurements(MeasurementKind.VO2_MAX, Instant.EPOCH, FAR_FUTURE),
            races.observe(),
            ::Triple,
        ),
        wellness.observeRested(),
        efforts.observe(),
        reactions.observe(),
        excluded.observe(),
    ) { (history, vo2max, raced), rested, rated, reactionTests, leftOut ->
        val tests = vo2max.filter { it.origin == PerformanceRepository.TEST_ORIGIN }
        Entries(history.entries, tests, raced, rested, rated, reactionTests, leftOut.sorted())
    }

    /** Restores the backup in [text]; nothing is changed when it cannot be read. */
    suspend fun restore(text: String): BackupSummary {
        val backup = try {
            parse(text)
        } catch (e: JSONException) {
            throw BackupFormatException(BackupFormatException.Reason.NOT_A_BACKUP, e)
        } catch (e: RuntimeException) {
            throw BackupFormatException(BackupFormatException.Reason.UNREADABLE_VALUE, e)
        }
        val entries = backup.entries
        entries.physiology.forEach { physiology.save(it) }
        measurements.saveMeasurements(entries.tests)
        races.save(entries.races)
        entries.mornings.forEach { (date, rating) -> wellness.setRested(date, rating) }
        entries.efforts.forEach { (workout, effort) -> efforts.set(workout, effort) }
        reactions.save(entries.reactionTests)
        excluded.exclude(entries.excluded)
        dataStore.edit { prefs ->
            backup.apply(prefs)
            // The entries that came from this file are safe in it; a newer backup made here covers more.
            if (backup.created != null && backup.created.toEpochMilli() > (prefs[SAVED_AT] ?: 0)) {
                prefs.covered(backup.created, entries.fingerprint())
            }
        }
        return entries.summary(backup.settings.size)
    }

    /** What the athlete entered by hand. */
    private class Entries(
        val physiology: List<PhysiologyEntry>,
        val tests: List<Measurement>,
        val races: List<RaceResult>,
        val mornings: Map<LocalDate, Int>,
        val efforts: Map<String, Int>,
        val reactionTests: List<ReactionTest>,
        val excluded: List<String>,
    ) {
        val count: Int get() = summary(settings = 0).entries

        fun summary(settings: Int) = BackupSummary(
            physiology = physiology.size,
            tests = tests.size + races.size,
            mornings = mornings.size,
            efforts = efforts.size,
            settings = settings,
            reactionTests = reactionTests.size,
            excluded = excluded.size,
        )
    }

    /** The entries as they stand in the file, by the name of their list. */
    private fun Entries.arrays(): Map<String, JSONArray> = mapOf(
        "physiology" to JSONArray(physiology.map { it.toJson() }),
        "vo2maxTests" to JSONArray(tests.map { it.toJson() }),
        "races" to JSONArray(races.map { it.toJson() }),
        "mornings" to JSONArray(mornings.map { (date, rating) -> JSONObject().put("date", date.toString()).put("rested", rating) }),
        "efforts" to JSONArray(efforts.map { (workout, effort) -> JSONObject().put("workout", workout).put("effort", effort) }),
        "reactionTests" to JSONArray(reactionTests.map { it.toJson() }),
        "excludedWorkouts" to JSONArray(excluded),
    )

    /** The same for the same entries in any order, on this phone or read back from a file. */
    private fun Entries.fingerprint(): Int = arrays().entries.joinToString("\n") { (name, values) ->
        (0 until values.length()).map { values.get(it).toString() }.sorted().joinToString(",", prefix = "$name:")
    }.hashCode()

    private fun MutablePreferences.covered(created: Instant, fingerprint: Int) {
        this[SAVED_AT] = created.toEpochMilli()
        this[FINGERPRINT] = fingerprint
    }

    private class Backup(val created: Instant?, val entries: Entries, val settings: List<(MutablePreferences) -> Unit>) {
        /** Writes the settings into [prefs]. */
        fun apply(prefs: MutablePreferences) {
            // A backup made before the screens were reorganised holds no version and the old arrangements.
            prefs.remove(DashboardMigration.VERSION)
            settings.forEach { it(prefs) }
            DashboardMigration.upgrade(prefs)
        }
    }

    /** Reads and checks everything first, so that a broken file changes nothing. */
    private fun parse(text: String): Backup {
        val json = JSONObject(text)
        val format = json.optInt("format")
        if (json.optString("app") != APP || format < 1) throw BackupFormatException(BackupFormatException.Reason.NOT_A_BACKUP)
        if (format > FORMAT) throw BackupFormatException(BackupFormatException.Reason.NEWER_VERSION)
        val entries = Entries(
            physiology = json.optJSONArray("physiology").objects().map {
                PhysiologyEntry(
                    LocalDate.parse(it.getString("from")),
                    it.intOrNull("maxHr"),
                    it.intOrNull("thresholdHr"),
                    it.intOrNull("restingHr"),
                )
            },
            tests = json.optJSONArray("vo2maxTests").objects().map {
                Measurement(
                    sourceRecordId = it.getString("id"),
                    kind = MeasurementKind.VO2_MAX,
                    time = Instant.parse(it.getString("time")),
                    zoneOffset = it.optString("offset").takeIf(String::isNotEmpty)?.let(ZoneOffset::of),
                    value = it.getDouble("value"),
                    origin = PerformanceRepository.TEST_ORIGIN,
                )
            },
            mornings = json.optJSONArray("mornings").objects().associate { LocalDate.parse(it.getString("date")) to it.getInt("rested") },
            efforts = json.optJSONArray("efforts").objects().associate { it.getString("workout") to it.getInt("effort") },
            races = json.optJSONArray("races").objects().map {
                RaceResult(LocalDate.parse(it.getString("date")), it.getDouble("meters"), it.getDouble("seconds"))
            },
            reactionTests = json.optJSONArray("reactionTests").objects().map {
                val answers = it.getJSONArray("reactions")
                ReactionTest(
                    start = Instant.parse(it.getString("start")),
                    zoneOffset = it.optString("offset").takeIf(String::isNotEmpty)?.let(ZoneOffset::of),
                    reactionMillis = (0 until answers.length()).map(answers::getInt),
                    falseStarts = it.getInt("falseStarts"),
                )
            },
            excluded = json.optJSONArray("excludedWorkouts")?.let { ids -> (0 until ids.length()).map(ids::getString) }.orEmpty(),
        )
        return Backup(
            created = runCatching { Instant.parse(json.optString("created")) }.getOrNull(),
            entries = entries,
            // Backups written before these keys were left out still hold them.
            settings = json.optJSONArray("settings").objects().filter { it.optString("key") !in DEVICE_KEYS }.map(::settingWriter),
        ).also(::check)
    }

    /**
     * Throws when a value could not be used once stored. The settings are read once from a trial copy by the same
     * code the screens use: one of the wrong type or with an impossible value would otherwise crash each of them.
     */
    private fun check(backup: Backup) {
        backup.entries.mornings.forEach { (date, rating) -> require(rating in WellnessStore.RANGE) { "Rating $rating on $date" } }
        backup.entries.efforts.forEach { (workout, effort) -> require(effort in EffortStore.RANGE) { "Effort $effort of $workout" } }
        val trial = mutablePreferencesOf().also(backup::apply)
        UserPreferencesRepository.read(trial)
        WorkoutListRepository.read(trial)
        Dashboard.entries.forEach { DashboardRepository.read(trial, it) }
    }

    private fun PhysiologyEntry.toJson() = JSONObject()
        .put("from", effectiveFrom.toString())
        .putOpt("maxHr", maxHr)
        .putOpt("thresholdHr", thresholdHr)
        .putOpt("restingHr", restingHr)

    private fun RaceResult.toJson() = JSONObject().put("date", date.toString()).put("meters", meters).put("seconds", seconds)

    private fun ReactionTest.toJson() = JSONObject()
        .put("start", start.toString())
        .putOpt("offset", zoneOffset?.id)
        .put("reactions", JSONArray(reactionMillis))
        .put("falseStarts", falseStarts)

    private fun Measurement.toJson() = JSONObject()
        .put("id", sourceRecordId)
        .put("time", time.toString())
        .putOpt("offset", zoneOffset?.id)
        .put("value", value)

    private fun setting(name: String, value: Any): JSONObject {
        val (type, encoded) = when (value) {
            is Boolean -> "boolean" to value
            is Int -> "int" to value
            is Long -> "long" to value
            is Float -> "float" to value.toDouble()
            is Double -> "double" to value
            is Set<*> -> "strings" to JSONArray(value.map { it.toString() })
            else -> "string" to value.toString()
        }
        return JSONObject().put("key", name).put("type", type).put("value", encoded)
    }

    private fun settingWriter(setting: JSONObject): (MutablePreferences) -> Unit {
        val name = setting.getString("key")
        return when (val type = setting.getString("type")) {
            "boolean" -> setting.getBoolean("value").let { value -> { it[booleanPreferencesKey(name)] = value } }

            "int" -> setting.getInt("value").let { value -> { it[intPreferencesKey(name)] = value } }

            "long" -> setting.getLong("value").let { value -> { it[longPreferencesKey(name)] = value } }

            "float" -> setting.getDouble("value").toFloat().let { value -> { it[floatPreferencesKey(name)] = value } }

            "double" -> setting.getDouble("value").let { value -> { it[doublePreferencesKey(name)] = value } }

            "strings" -> setting.getJSONArray("value").let { array ->
                val value = (0 until array.length()).map(array::getString).toSet()
                return { it[stringSetPreferencesKey(name)] = value }
            }

            "string" -> setting.getString("value").let { value -> { it[stringPreferencesKey(name)] = value } }

            else -> throw BackupFormatException(
                BackupFormatException.Reason.UNREADABLE_VALUE,
                IllegalArgumentException("Setting type $type"),
            )
        }
    }

    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map(::getJSONObject)

    private fun JSONObject.intOrNull(name: String): Int? = if (has(name) && !isNull(name)) getInt(name) else null

    companion object {
        const val APP = "PacingLab"
        const val FORMAT = 1
        const val MIME_TYPE = "application/json"
        private val FAR_FUTURE = Instant.parse("2200-01-01T00:00:00Z")

        /** When the last backup was made, and what the entries were then. */
        private val SAVED_AT = longPreferencesKey("backup_saved_at")
        private val FINGERPRINT = intPreferencesKey("backup_fingerprint")

        /** Preference keys that belong to this installation, not to the athlete. */
        internal val DEVICE_KEYS: Set<String> =
            GoogleHealthRepository.DEVICE_KEYS + MorningReminder.DEVICE_KEYS + MorningCheck.DEVICE_KEYS + GymEffortReminder.DEVICE_KEYS +
                IllnessNotice.DEVICE_KEYS + WeeklyBackup.DEVICE_KEYS + setOf(SAVED_AT.name, FINGERPRINT.name)

        /** The suggested file name for a backup made on [date]. */
        fun fileName(date: LocalDate): String = "pacinglab-backup-$date.json"
    }
}
