package app.pacinglab.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pacinglab.core.analytics.recovery.SleepScore
import app.pacinglab.core.data.reminder.MorningCheck
import app.pacinglab.core.data.repository.BackupFiles
import app.pacinglab.core.data.repository.BackupFormatException
import app.pacinglab.core.data.repository.BackupRepository
import app.pacinglab.core.data.repository.BackupState
import app.pacinglab.core.data.repository.CardSpec
import app.pacinglab.core.data.repository.DarkMode
import app.pacinglab.core.data.repository.Dashboard
import app.pacinglab.core.data.repository.DashboardRepository
import app.pacinglab.core.data.repository.DepthChoice
import app.pacinglab.core.data.repository.DesignChoice
import app.pacinglab.core.data.repository.HomeScreenWidget
import app.pacinglab.core.data.repository.NightRepository
import app.pacinglab.core.data.repository.PaletteChoice
import app.pacinglab.core.data.repository.PlacedCard
import app.pacinglab.core.data.repository.Sex
import app.pacinglab.core.data.repository.UserPreferences
import app.pacinglab.core.data.repository.UserPreferencesRepository
import app.pacinglab.core.data.repository.WeeklyBackup
import app.pacinglab.core.data.repository.WidgetChart
import app.pacinglab.core.model.RouteColoring
import app.pacinglab.core.ui.WidgetMeasure
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/** The outcome of a backup or restore, shown once. */
sealed interface BackupMessage {
    data class Saved(val entries: Int) : BackupMessage

    /** The first of the weekly backups is made. */
    data class WeeklyStarted(val entries: Int) : BackupMessage

    data class Restored(val entries: Int) : BackupMessage

    data class Failed(val problem: BackupProblem) : BackupMessage
}

enum class BackupProblem { NOT_SAVED, NOT_OPENED, NOT_A_BACKUP, NEWER_VERSION, UNREADABLE_VALUE }

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: UserPreferencesRepository,
    private val backupFiles: BackupFiles,
    private val weeklyBackup: WeeklyBackup,
    backups: BackupRepository,
    private val clock: Clock,
    private val dashboards: DashboardRepository,
    private val homeScreenWidget: HomeScreenWidget,
    private val morningCheck: MorningCheck,
    nights: NightRepository,
) : ViewModel() {
    val preferences: StateFlow<UserPreferences> =
        repository.preferences.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UserPreferences())

    /** The widget's measures in the athlete's order, hidden ones included. */
    val widget: StateFlow<List<PlacedCard>> = dashboards.layout(Dashboard.WIDGET)
        .map { it.arrange(WidgetMeasure.entries.map { measure -> CardSpec(measure.id, measure.hiddenByDefault) }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    /**
     * The sleep need worked out from the nights, which the setting shows while it is automatic: the need going into
     * tonight, from the nights up to last night. Null without nights.
     */
    val automaticSleepNeed: StateFlow<Duration?> = nights.observeNights()
        .map { all -> if (all.isEmpty()) null else Duration.ofMillis(SleepScore.need(all, LocalDate.now(clock).plusDays(1))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** When the last backup was made; null until that is known. */
    val backupState: StateFlow<BackupState?> =
        backups.observeState().stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    private val _backupMessage = MutableStateFlow<BackupMessage?>(null)
    val backupMessage: StateFlow<BackupMessage?> = _backupMessage.asStateFlow()

    fun setDesign(design: DesignChoice) = launch { repository.setDesign(design) }

    fun setPalette(palette: PaletteChoice) = launch { repository.setPalette(palette) }

    fun setDarkMode(mode: DarkMode) = launch { repository.setDarkMode(mode) }

    fun setDepth(depth: DepthChoice) = launch { repository.setDepth(depth) }

    fun setStrengthInLoad(count: Boolean) = launch { repository.setStrengthInLoad(count) }

    fun setMergeGap(gap: Duration) = launch { repository.setSessionMergeGap(gap) }

    fun setSpeedByDefault(speed: Boolean) = launch { repository.setSpeedByDefault(speed) }

    fun setRouteColoring(coloring: RouteColoring) = launch { repository.setRouteColoring(coloring) }

    fun setSleepNeed(need: Duration?) = launch { repository.setSleepNeed(need) }

    fun setSex(sex: Sex) = launch { repository.setSex(sex) }

    fun setBirthDate(date: LocalDate?) = launch { repository.setBirthDate(date) }

    /** Switches the reminder and, with it, the morning checks that look for last night. */
    fun setMorningReminder(on: Boolean) = launch {
        repository.setMorningReminder(on)
        morningCheck.run()
    }

    fun setMorningFallback(time: LocalTime) = launch { repository.setMorningFallback(time) }

    fun setGymReminder(on: Boolean) = launch { repository.setGymReminder(on) }

    fun setIllnessNotice(on: Boolean) = launch { repository.setIllnessNotice(on) }

    fun setBackupReminder(on: Boolean) = launch { repository.setBackupReminder(on) }

    fun setSessionWeather(on: Boolean) = launch { repository.setSessionWeather(on) }

    fun setFreeDays(days: Set<DayOfWeek>) = launch { repository.setFreeDays(days) }

    fun setHeatAdjustment(on: Boolean) = launch { repository.setHeatAdjustment(on) }

    fun setSkipWork(on: Boolean) = launch { repository.setSkipWork(on) }

    fun setWorkingHours(start: LocalTime, end: LocalTime) = launch { repository.setWorkingHours(start, end) }

    fun setPreferDaylight(on: Boolean) = launch { repository.setPreferDaylight(on) }

    /** Saves the widget's measures and redraws it. */
    fun arrangeWidget(cards: List<PlacedCard>) = launch {
        dashboards.save(Dashboard.WIDGET, cards)
        homeScreenWidget.update()
    }

    /** Chooses what the widget charts and redraws it. */
    fun setWidgetChart(chart: WidgetChart) = launch {
        repository.setWidgetChart(chart)
        homeScreenWidget.update()
    }

    fun resetWidget() = launch {
        dashboards.reset(Dashboard.WIDGET)
        homeScreenWidget.update()
    }

    /** The name the file picker suggests for a backup made today. */
    fun backupFileName(): String = BackupRepository.fileName(LocalDate.now(clock))

    fun backUp(uri: Uri) = save { BackupMessage.Saved(backupFiles.save(uri).entries) }

    /** Backs up to the file at [uri] now and every week. */
    fun startWeeklyBackup(uri: Uri) = save { BackupMessage.WeeklyStarted(weeklyBackup.start(uri).entries) }

    fun stopWeeklyBackup() = launch { weeklyBackup.stop() }

    private fun save(write: suspend () -> BackupMessage) = launch {
        _backupMessage.value = try {
            write()
        } catch (_: IOException) {
            BackupMessage.Failed(BackupProblem.NOT_SAVED)
        } catch (_: SecurityException) {
            BackupMessage.Failed(BackupProblem.NOT_SAVED)
        }
    }

    fun restore(uri: Uri) = launch {
        _backupMessage.value = try {
            val restored = backupFiles.restore(uri)
            // A weekly backup that stopped because the entries were gone goes on once they are back.
            launch { weeklyBackup.run() }
            BackupMessage.Restored(restored.entries)
        } catch (_: IOException) {
            BackupMessage.Failed(BackupProblem.NOT_OPENED)
        } catch (_: SecurityException) {
            BackupMessage.Failed(BackupProblem.NOT_OPENED)
        } catch (e: BackupFormatException) {
            BackupMessage.Failed(
                when (e.reason) {
                    BackupFormatException.Reason.NOT_A_BACKUP -> BackupProblem.NOT_A_BACKUP
                    BackupFormatException.Reason.NEWER_VERSION -> BackupProblem.NEWER_VERSION
                    BackupFormatException.Reason.UNREADABLE_VALUE -> BackupProblem.UNREADABLE_VALUE
                },
            )
        }
    }

    fun backupMessageShown() {
        _backupMessage.value = null
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
