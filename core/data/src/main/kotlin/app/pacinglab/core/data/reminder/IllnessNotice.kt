package app.pacinglab.core.data.reminder

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pacinglab.core.analytics.recovery.IllnessSigns
import app.pacinglab.core.analytics.recovery.Vitals
import app.pacinglab.core.data.repository.NightRepository
import app.pacinglab.core.data.repository.UserPreferencesRepository
import app.pacinglab.core.data.sync.AfterSync
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/** Shows the illness notice; a seam so that tests need no notification system. */
interface IllnessNotifier {
    /** Tells the athlete that [vitals] look like an illness, as the morning before did. */
    fun show(vitals: Vitals)

    /** Takes the notice away again. */
    fun withdraw()
}

/**
 * A notification when the vitals look like an illness two mornings in a row ([IllnessSigns]), for an athlete who
 * asked for it: with the sync that brings the second night in, once per illness. Also while the app is on screen,
 * since the first sync of a morning is often the one that opening it starts.
 *
 * A night can still change during the morning (more sleep after an early awakening, SpO2 that arrives later), so
 * every sync looks again, and a notice given today is withdrawn when the night no longer looks that way.
 */
@Singleton
class IllnessNotice @Inject constructor(
    private val preferences: UserPreferencesRepository,
    private val nights: NightRepository,
    private val dataStore: DataStore<Preferences>,
    private val notifier: IllnessNotifier,
    private val clock: Clock,
) : AfterSync {
    override suspend fun run() {
        // Before then a stored night may be the first half of a split one, as for the morning question.
        if (!preferences.preferences.first().illnessNotice || LocalTime.now(clock) < MorningQuestion.EARLIEST) return
        val today = LocalDate.now(clock)
        val known = nights.observeNights().first()
        val since = IllnessSigns.since(known, today)
        val told = dataStore.data.first()[TOLD]?.let(LocalDate::parse)
        if (since == null) {
            if (told == today) {
                notifier.withdraw()
                dataStore.edit { it.remove(TOLD) }
            }
        } else if (told == null || told < since) {
            Vitals.of(known, today)?.let(notifier::show)
            dataStore.edit { it[TOLD] = today.toString() }
        }
    }

    companion object {
        private val TOLD = stringPreferencesKey("illness_notice_last")

        /** The morning this installation last gave the notice; not the athlete's to back up. */
        internal val DEVICE_KEYS: Set<String> = setOf(TOLD.name)
    }
}
