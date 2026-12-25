package app.pacinglab.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pacinglab.core.analytics.recovery.SleepScore
import app.pacinglab.core.analytics.workout.TrainingSessions
import app.pacinglab.core.data.reminder.MorningQuestion
import app.pacinglab.core.data.repository.BackupRepository
import app.pacinglab.core.data.repository.BackupState
import app.pacinglab.core.data.repository.DarkMode
import app.pacinglab.core.data.repository.DepthChoice
import app.pacinglab.core.data.repository.DesignChoice
import app.pacinglab.core.data.repository.PaletteChoice
import app.pacinglab.core.data.repository.PlacedCard
import app.pacinglab.core.data.repository.Sex
import app.pacinglab.core.data.repository.UserPreferences
import app.pacinglab.core.data.repository.UserPreferencesRepository
import app.pacinglab.core.data.repository.WeeklyBackup
import app.pacinglab.core.data.repository.WeeklyBackupProblem
import app.pacinglab.core.data.repository.WeeklyBackupState
import app.pacinglab.core.data.repository.WidgetChart
import app.pacinglab.core.designsystem.component.ChoiceRow
import app.pacinglab.core.designsystem.component.ColourSwatch
import app.pacinglab.core.designsystem.component.DashboardCard
import app.pacinglab.core.designsystem.component.DashboardEditor
import app.pacinglab.core.designsystem.component.DashboardEntry
import app.pacinglab.core.designsystem.component.DialogButton
import app.pacinglab.core.designsystem.component.LatchChip
import app.pacinglab.core.designsystem.component.LookPicture
import app.pacinglab.core.designsystem.component.PageScaffold
import app.pacinglab.core.designsystem.component.PageTopBar
import app.pacinglab.core.designsystem.component.SlabDatePickerDialog
import app.pacinglab.core.designsystem.component.SlabSnackbarHost
import app.pacinglab.core.designsystem.component.label
import app.pacinglab.core.designsystem.component.pagePadding
import app.pacinglab.core.designsystem.component.rememberFocusedCard
import app.pacinglab.core.designsystem.format.Formats
import app.pacinglab.core.designsystem.icon.PacingLabIcons
import app.pacinglab.core.designsystem.theme.Physicality
import app.pacinglab.core.designsystem.theme.ThemePalette
import app.pacinglab.core.designsystem.theme.isDark
import app.pacinglab.core.model.RouteColoring
import app.pacinglab.core.ui.WidgetMeasure
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun SettingsSectionRoute(
    section: SettingsSection,
    onOpenPhysiology: () -> Unit,
    onOpenDataSources: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    focus: String? = null,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val backupMessage by viewModel.backupMessage.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val widget by viewModel.widget.collectAsStateWithLifecycle()
    val automaticSleepNeed by viewModel.automaticSleepNeed.collectAsStateWithLifecycle()
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupRepository.MIME_TYPE)) { uri ->
        uri?.let(viewModel::backUp)
    }
    val placeWeeklyBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupRepository.MIME_TYPE)) { uri ->
        uri?.let(viewModel::startWeeklyBackup)
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::restore) }
    // The reminders and the illness notice need permission to notify; each is switched on only once that is granted.
    val askForMorning = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.setMorningReminder(true)
    }
    val askForGym = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.setGymReminder(true)
    }
    val askForIllness = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.setIllnessNotice(true)
    }
    val context = LocalContext.current
    val mayNotify = { context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED }
    SettingsSectionScreen(
        section = section,
        preferences = preferences,
        backupMessage = backupMessage,
        backupState = backupState,
        widget = widget,
        automaticSleepNeed = automaticSleepNeed,
        actions = SettingsActions(
            onDesign = viewModel::setDesign,
            onPalette = viewModel::setPalette,
            onDarkMode = viewModel::setDarkMode,
            onDepth = viewModel::setDepth,
            onStrengthInLoad = viewModel::setStrengthInLoad,
            onMergeGap = viewModel::setMergeGap,
            onSpeedByDefault = viewModel::setSpeedByDefault,
            onRouteColoring = viewModel::setRouteColoring,
            onSleepNeed = viewModel::setSleepNeed,
            onSex = viewModel::setSex,
            onBirthDate = viewModel::setBirthDate,
            onMorningReminder = { on ->
                if (on && !mayNotify()) askForMorning.launch(Manifest.permission.POST_NOTIFICATIONS) else viewModel.setMorningReminder(on)
            },
            onMorningFallback = viewModel::setMorningFallback,
            onGymReminder = { on ->
                if (on && !mayNotify()) askForGym.launch(Manifest.permission.POST_NOTIFICATIONS) else viewModel.setGymReminder(on)
            },
            onIllnessNotice = { on ->
                if (on && !mayNotify()) askForIllness.launch(Manifest.permission.POST_NOTIFICATIONS) else viewModel.setIllnessNotice(on)
            },
            onSessionWeather = viewModel::setSessionWeather,
            onFreeDays = viewModel::setFreeDays,
            onHeatAdjustment = viewModel::setHeatAdjustment,
            onSkipWork = viewModel::setSkipWork,
            onWorkingHours = viewModel::setWorkingHours,
            onPreferDaylight = viewModel::setPreferDaylight,
            onArrangeWidget = viewModel::arrangeWidget,
            onResetWidget = viewModel::resetWidget,
            onWidgetChart = viewModel::setWidgetChart,
            onBackupReminder = viewModel::setBackupReminder,
            onBackUp = { saveBackup.launch(viewModel.backupFileName()) },
            onWeeklyBackup = { on ->
                if (on) placeWeeklyBackup.launch(WeeklyBackup.FILE_NAME_SUGGESTION) else viewModel.stopWeeklyBackup()
            },
            onRestore = { openBackup.launch(arrayOf(BackupRepository.MIME_TYPE, "text/plain", "application/octet-stream")) },
            onBackupMessageShown = viewModel::backupMessageShown,
        ),
        onOpenPhysiology = onOpenPhysiology,
        onOpenDataSources = onOpenDataSources,
        onBack = onBack,
        modifier = modifier,
        focus = focus,
    )
}

/** What the settings change; one bundle so that the screen keeps a short parameter list. */
class SettingsActions(
    val onDesign: (DesignChoice) -> Unit = {},
    val onPalette: (PaletteChoice) -> Unit = {},
    val onDarkMode: (DarkMode) -> Unit = {},
    val onDepth: (DepthChoice) -> Unit = {},
    val onStrengthInLoad: (Boolean) -> Unit = {},
    val onMergeGap: (Duration) -> Unit = {},
    val onSpeedByDefault: (Boolean) -> Unit = {},
    val onRouteColoring: (RouteColoring) -> Unit = {},
    val onSleepNeed: (Duration?) -> Unit = {},
    val onSex: (Sex) -> Unit = {},
    val onBirthDate: (LocalDate?) -> Unit = {},
    val onMorningReminder: (Boolean) -> Unit = {},
    val onMorningFallback: (LocalTime) -> Unit = {},
    val onGymReminder: (Boolean) -> Unit = {},
    val onIllnessNotice: (Boolean) -> Unit = {},
    val onSessionWeather: (Boolean) -> Unit = {},
    val onFreeDays: (Set<DayOfWeek>) -> Unit = {},
    val onHeatAdjustment: (Boolean) -> Unit = {},
    val onSkipWork: (Boolean) -> Unit = {},
    val onWorkingHours: (LocalTime, LocalTime) -> Unit = { _, _ -> },
    val onPreferDaylight: (Boolean) -> Unit = {},
    val onArrangeWidget: (List<PlacedCard>) -> Unit = {},
    val onResetWidget: () -> Unit = {},
    val onWidgetChart: (WidgetChart) -> Unit = {},
    val onBackupReminder: (Boolean) -> Unit = {},
    val onBackUp: () -> Unit = {},
    val onWeeklyBackup: (Boolean) -> Unit = {},
    val onRestore: () -> Unit = {},
    val onBackupMessageShown: () -> Unit = {},
)

/** One group of settings on a page of its own, under its title and a back arrow. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSectionScreen(
    section: SettingsSection,
    preferences: UserPreferences,
    actions: SettingsActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPhysiology: () -> Unit = {},
    onOpenDataSources: () -> Unit = {},
    widget: List<PlacedCard> = emptyList(),
    automaticSleepNeed: Duration? = null,
    backupMessage: BackupMessage? = null,
    backupState: BackupState? = null,
    focus: String? = null,
) {
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val shown = SETTINGS_ON_PAGE[section].orEmpty().filter { it != "depth" || preferences.design == DesignChoice.TACTILE }
    // Depth is Tactile's: with another theme a link to it leads to the choice of theme.
    val target = if (focus == "depth" && focus !in shown) "theme" else focus
    val flashing = rememberFocusedCard(target, listState, ready = true) { id -> shown.indexOf(id).takeIf { it >= 0 } }
    val messageText = backupMessage?.text()
    LaunchedEffect(backupMessage) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText, withDismissAction = true)
            actions.onBackupMessageShown()
        }
    }
    PageScaffold(
        modifier = modifier,
        snackbarHost = { SlabSnackbarHost(snackbar) },
        topBar = {
            PageTopBar(
                title = { Text(stringResource(section.title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(PacingLabIcons.ArrowBack), stringResource(R.string.navigate_back)) }
                },
            )
        },
    ) { padding ->
        if (section == SettingsSection.WIDGET) {
            WidgetMeasures(widget, preferences.widgetChart, actions, Modifier.fillMaxSize().padding(padding))
            return@PageScaffold
        }
        // Each setting on a tile of its own, as the cards elsewhere, so that one ends visibly where the next begins.
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = pagePadding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (section) {
                SettingsSection.PROFILE -> {
                    tile("sex", flashing) {
                        ChoiceItem(
                            title = stringResource(R.string.settings_sex),
                            summary = stringResource(R.string.settings_sex_summary),
                            options = Sex.entries.map { stringResource(it.label()) to it },
                            selected = preferences.sex,
                            onSelect = actions.onSex,
                        )
                    }
                    tile("birth_date", flashing) { BirthDateItem(preferences.birthDate, actions.onBirthDate) }
                    tile("physiology", flashing) {
                        SettingsItem(
                            title = stringResource(R.string.physiology_title),
                            summary = stringResource(R.string.settings_physiology_summary),
                            icon = PacingLabIcons.Heart,
                            onClick = onOpenPhysiology,
                        )
                    }
                }

                SettingsSection.TRAINING -> {
                    tile("merge_gap", flashing) {
                        RangeItem(
                            title = stringResource(R.string.settings_merge_gap),
                            summary = stringResource(R.string.settings_merge_gap_summary),
                            value = preferences.sessionMergeGap.toMinutes().toInt().coerceIn(MERGE_GAP_MINUTES),
                            range = MERGE_GAP_MINUTES,
                            format = { minutes ->
                                if (minutes == 0) {
                                    stringResource(R.string.settings_merge_gap_off)
                                } else {
                                    stringResource(R.string.settings_minutes, minutes)
                                }
                            },
                            onChange = { actions.onMergeGap(Duration.ofMinutes(it.toLong())) },
                            default = TrainingSessions.DEFAULT_MAX_GAP.toMinutes().toInt(),
                        )
                    }
                    tile("strength_in_load", flashing) {
                        SwitchItem(
                            title = stringResource(R.string.settings_strength_in_load),
                            summary = stringResource(R.string.settings_strength_in_load_summary),
                            checked = preferences.strengthInLoad,
                            onChange = actions.onStrengthInLoad,
                        )
                    }
                    tile("gym_reminder", flashing) {
                        SwitchItem(
                            title = stringResource(R.string.settings_gym_reminder),
                            summary = stringResource(R.string.settings_gym_reminder_summary),
                            checked = preferences.gymReminder,
                            onChange = actions.onGymReminder,
                        )
                    }
                    tile("heat", flashing) {
                        SwitchItem(
                            title = stringResource(R.string.settings_heat),
                            summary = stringResource(R.string.settings_heat_summary),
                            checked = preferences.heatAdjustment,
                            onChange = actions.onHeatAdjustment,
                        )
                    }
                    tile("working_hours", flashing) { WorkingHoursItem(preferences, actions.onSkipWork, actions.onWorkingHours) }
                    tile("daylight", flashing) {
                        SwitchItem(
                            title = stringResource(R.string.settings_daylight),
                            summary = stringResource(R.string.settings_daylight_summary),
                            checked = preferences.preferDaylight,
                            onChange = actions.onPreferDaylight,
                        )
                    }
                }

                SettingsSection.SLEEP -> {
                    tile("sleep_need", flashing) { SleepNeedItem(preferences.sleepNeed, automaticSleepNeed, actions.onSleepNeed) }
                    tile("free_days", flashing) { FreeDaysItem(preferences.freeDays, actions.onFreeDays) }
                    tile("morning_reminder", flashing) {
                        SwitchItem(
                            title = stringResource(R.string.settings_morning_reminder),
                            summary = stringResource(R.string.settings_morning_reminder_summary),
                            checked = preferences.morningReminder,
                            onChange = actions.onMorningReminder,
                        )
                    }
                    tile("morning_fallback", flashing) { MorningFallbackItem(preferences.morningFallback, actions.onMorningFallback) }
                    tile("illness_notice", flashing) {
                        SwitchItem(
                            title = stringResource(R.string.settings_illness_notice),
                            summary = stringResource(R.string.settings_illness_notice_summary),
                            checked = preferences.illnessNotice,
                            onChange = actions.onIllnessNotice,
                        )
                    }
                }

                SettingsSection.APPEARANCE -> {
                    tile("theme", flashing) { DesignItem(preferences, actions.onDesign) }
                    tile("colour", flashing) { PaletteItem(preferences.design, preferences.palette, actions.onPalette) }
                    tile("dark_mode", flashing) { DarkModeRow(preferences.darkMode, actions.onDarkMode) }
                    // The other themes have one depth, which is part of what they are.
                    if (preferences.design == DesignChoice.TACTILE) {
                        tile("depth", flashing) { DepthRow(preferences.depth, actions.onDepth) }
                    }
                    tile("speed", flashing) {
                        SwitchItem(
                            title = stringResource(R.string.settings_speed_by_default),
                            summary = stringResource(R.string.settings_speed_by_default_summary),
                            checked = preferences.speedByDefault,
                            onChange = actions.onSpeedByDefault,
                        )
                    }
                    tile("route_coloring", flashing) {
                        ChoiceItem(
                            title = stringResource(R.string.settings_route_coloring),
                            summary = stringResource(R.string.settings_route_coloring_summary),
                            options = RouteColoring.entries.map { stringResource(it.label()) to it },
                            selected = preferences.routeColoring,
                            onSelect = actions.onRouteColoring,
                        )
                    }
                }

                SettingsSection.DATA -> {
                    tile("data_sources", flashing) {
                        SettingsItem(
                            title = stringResource(R.string.data_sources_title),
                            summary = stringResource(R.string.settings_data_sources_summary),
                            icon = PacingLabIcons.Database,
                            onClick = onOpenDataSources,
                        )
                    }
                    tile("session_weather", flashing) {
                        SwitchItem(
                            title = stringResource(R.string.settings_session_weather),
                            summary = stringResource(R.string.settings_session_weather_summary),
                            checked = preferences.sessionWeather,
                            onChange = actions.onSessionWeather,
                        )
                    }
                    tile("backup", flashing) {
                        SettingsItem(
                            title = stringResource(R.string.settings_backup),
                            summary = listOfNotNull(stringResource(R.string.settings_backup_summary), backupState?.lastText())
                                .joinToString("\n"),
                            icon = PacingLabIcons.Download,
                            onClick = actions.onBackUp,
                        )
                    }
                    tile("weekly_backup", flashing) { WeeklyBackupItem(backupState?.weekly, actions.onWeeklyBackup) }
                    tile("backup_reminder", flashing) {
                        SwitchItem(
                            title = stringResource(R.string.settings_backup_reminder),
                            summary = stringResource(R.string.settings_backup_reminder_summary),
                            checked = preferences.backupReminder,
                            onChange = actions.onBackupReminder,
                        )
                    }
                    tile("restore", flashing) {
                        SettingsItem(
                            title = stringResource(R.string.settings_restore),
                            summary = stringResource(R.string.settings_restore_summary),
                            icon = PacingLabIcons.UploadFile,
                            onClick = actions.onRestore,
                        )
                    }
                }

                SettingsSection.WIDGET -> Unit
            }
        }
    }
}

/**
 * The settings of each page, in their order on it, by the ids the search opens them with; a link to a page with a
 * [SettingsSectionKey] focus scrolls to that setting and flashes it.
 */
internal val SETTINGS_ON_PAGE: Map<SettingsSection, List<String>> = mapOf(
    SettingsSection.PROFILE to listOf("sex", "birth_date", "physiology"),
    SettingsSection.TRAINING to listOf("merge_gap", "strength_in_load", "gym_reminder", "heat", "working_hours", "daylight"),
    SettingsSection.SLEEP to listOf("sleep_need", "free_days", "morning_reminder", "morning_fallback", "illness_notice"),
    SettingsSection.APPEARANCE to listOf("theme", "colour", "dark_mode", "depth", "speed", "route_coloring"),
    SettingsSection.DATA to listOf("data_sources", "session_weather", "backup", "weekly_backup", "backup_reminder", "restore"),
)

/** One setting on a tile of its own, flashing while it is the one a link asked for. */
private fun LazyListScope.tile(id: String, flashing: String?, content: @Composable () -> Unit) = item(key = id) {
    DashboardCard(highlighted = flashing == id) { SettingsTile(content = content) }
}

/** The widget's measures, ordered and shown or hidden like a dashboard's cards, with what its chart shows above them. */
@Composable
private fun WidgetMeasures(widget: List<PlacedCard>, chart: WidgetChart, actions: SettingsActions, modifier: Modifier = Modifier) {
    val entries = widget.mapNotNull { placed ->
        WidgetMeasure.of(placed.id)?.let { DashboardEntry(it.id, stringResource(it.label), stringResource(it.description), placed.visible) }
    }
    DashboardEditor(
        entries = entries,
        onChange = { changed -> actions.onArrangeWidget(changed.map { PlacedCard(it.id, it.visible) }) },
        onReset = actions.onResetWidget,
        modifier = modifier,
        hint = stringResource(R.string.settings_widget_hint),
        header = { WidgetChartChoice(chart, actions.onWidgetChart) },
    )
}

/** What the widget charts, as chips; it sits in the editor's list, which brings its own side margins. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetChartChoice(chart: WidgetChart, onSelect: (WidgetChart) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.settings_widget_chart), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(R.string.settings_widget_chart_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in WidgetChart.entries) {
                LatchChip(
                    selected = option == chart,
                    onClick = { onSelect(option) },
                    label = stringResource(option.label()),
                    role = Role.RadioButton,
                )
            }
        }
    }
}

/**
 * Sleep need: automatic (the default) or fixed. While automatic, the slider is off and shows the need worked
 * out from the nights; choosing a fixed need starts from that value, to the nearest quarter of an hour.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepNeedItem(need: Duration?, automatic: Duration?, onChange: (Duration?) -> Unit, modifier: Modifier = Modifier) {
    val fixed = need?.toMinutes()?.toInt()
    val worked = automatic?.toMinutes()?.toInt() ?: SleepScore.MIN_NEED.toMinutes().toInt()
    val start = ((worked + SLEEP_NEED_STEP / 2) / SLEEP_NEED_STEP * SLEEP_NEED_STEP).coerceIn(SLEEP_NEED_MINUTES)
    val choices = listOf(R.string.settings_sleep_need_automatic, R.string.settings_sleep_need_fixed)
    RangeItem(
        title = stringResource(R.string.settings_sleep_need),
        summary = stringResource(R.string.settings_sleep_need_summary),
        value = fixed ?: worked,
        range = SLEEP_NEED_MINUTES,
        // Off, the slider shows the automatic need to the minute; on, it moves in quarter hours.
        step = if (fixed != null) SLEEP_NEED_STEP else 1,
        format = { Formats.hoursMinutes(it * MINUTE_MILLIS) },
        onChange = { onChange(Duration.ofMinutes(it.toLong())) },
        modifier = modifier,
        band = ADVISED_SLEEP_MINUTES,
        bandLabel = stringResource(R.string.settings_sleep_need_band),
        enabled = fixed != null,
        note = if (fixed == null) stringResource(R.string.settings_sleep_need_now) else null,
        above = {
            ChoiceRow(
                count = choices.size,
                selected = if (fixed == null) 0 else 1,
                onSelect = { i ->
                    val automaticChoice = i == 0
                    when {
                        automaticChoice && fixed != null -> onChange(null)
                        !automaticChoice && fixed == null -> onChange(Duration.ofMinutes(start.toLong()))
                    }
                },
                modifier = Modifier.padding(vertical = 4.dp),
            ) { Text(stringResource(choices[it])) }
        },
    )
}

/**
 * The time from which the morning question opens even when last night has not synced, in quarter hours. It
 * applies to Today's question and to the reminder alike.
 */
@Composable
private fun MorningFallbackItem(time: LocalTime, onChange: (LocalTime) -> Unit, modifier: Modifier = Modifier) {
    val range = MorningQuestion.FALLBACK_RANGE.let { it.start.minuteOfDay()..it.endInclusive.minuteOfDay() }
    RangeItem(
        title = stringResource(R.string.settings_morning_fallback),
        summary = stringResource(R.string.settings_morning_fallback_summary),
        value = time.minuteOfDay().coerceIn(range),
        range = range,
        step = MORNING_FALLBACK_STEP,
        format = { minutes -> LocalTime.ofSecondOfDay(minutes * 60L).format(CLOCK_TIME) },
        onChange = { onChange(LocalTime.ofSecondOfDay(it * 60L)) },
        modifier = modifier,
        default = MorningQuestion.DEFAULT_FALLBACK.minuteOfDay(),
    )
}

/** Hours the best time to run leaves out on working days: a switch, and while it is on the two times. */
@Composable
private fun WorkingHoursItem(
    preferences: UserPreferences,
    onSkip: (Boolean) -> Unit,
    onHours: (LocalTime, LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SwitchItem(
            title = stringResource(R.string.settings_working_hours),
            summary = stringResource(R.string.settings_working_hours_summary),
            checked = preferences.skipWork,
            onChange = onSkip,
        )
        if (preferences.skipWork) {
            val start = preferences.workStart.minuteOfDay()
            val end = preferences.workEnd.minuteOfDay()
            // Moving one time past the other takes the other along.
            val save = { from: Int, to: Int -> onHours(LocalTime.ofSecondOfDay(from * 60L), LocalTime.ofSecondOfDay(to * 60L)) }
            WorkTimeItem(
                title = stringResource(R.string.settings_working_hours_from),
                minutes = start,
                range = WORK_FIRST..WORK_LAST - WORK_STEP,
                onChange = { save(it, maxOf(end, it + WORK_STEP)) },
            )
            WorkTimeItem(
                title = stringResource(R.string.settings_working_hours_until),
                minutes = end,
                range = WORK_FIRST + WORK_STEP..WORK_LAST,
                onChange = { save(minOf(start, it - WORK_STEP), it) },
            )
        }
    }
}

@Composable
private fun WorkTimeItem(title: String, minutes: Int, range: IntRange, onChange: (Int) -> Unit) {
    RangeItem(
        title = title,
        summary = null,
        value = minutes.coerceIn(range),
        range = range,
        step = WORK_STEP,
        format = { LocalTime.ofSecondOfDay(it * 60L).format(CLOCK_TIME) },
        onChange = onChange,
    )
}

private const val WORK_FIRST = 5 * 60
private const val WORK_LAST = 22 * 60
private const val WORK_STEP = 30

private fun LocalTime.minuteOfDay(): Int = toSecondOfDay() / 60

private val CLOCK_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private const val MORNING_FALLBACK_STEP = 15

/** The weekdays without work, as chips in the locale's order of the week starting on Monday. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FreeDaysItem(days: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.settings_free_days), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(R.string.settings_free_days_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (day in DayOfWeek.entries) {
                LatchChip(
                    selected = day in days,
                    onClick = { onChange(if (day in days) days - day else days + day) },
                    label = day.getDisplayName(TextStyle.SHORT, locale),
                )
            }
        }
    }
}

/**
 * The design themes as small screens, each in the colour it has or would get, and what the chosen one is like in a
 * sentence.
 */
@Composable
private fun DesignItem(preferences: UserPreferences, onSelect: (DesignChoice) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.settings_design), style = MaterialTheme.typography.bodyLarge)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (row in DesignChoice.entries.chunked(DESIGNS_PER_ROW)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (design in row) DesignPicture(design, preferences, onSelect, Modifier.weight(1f))
                    repeat(DESIGNS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Text(
            stringResource(preferences.design.description()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DesignPicture(
    design: DesignChoice,
    preferences: UserPreferences,
    onSelect: (DesignChoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    val chosen = design == preferences.design
    Column(
        modifier = modifier.selectable(selected = chosen, role = Role.RadioButton, onClick = { onSelect(design) }),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LookPicture(
            palette = ThemePalette.valueOf(preferences.paletteOf(design).name),
            dark = isDark(),
            physicality = Physicality.valueOf(preferences.depth.name),
            chosen = chosen,
            modifier = Modifier.fillMaxWidth().height(DESIGN_PICTURE_HEIGHT),
        )
        ChoiceName(stringResource(design.label()), chosen)
    }
}

/** The colours of the chosen design theme. */
@Composable
private fun PaletteItem(design: DesignChoice, selected: PaletteChoice, onSelect: (PaletteChoice) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.settings_palette), style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (choice in design.palettes) {
                val chosen = choice == selected
                val palette = ThemePalette.valueOf(choice.name)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .widthIn(max = 96.dp)
                        .selectable(selected = chosen, role = Role.RadioButton, onClick = { onSelect(choice) }),
                ) {
                    ColourSwatch(palette.swatch, chosen, second = palette.secondSwatch)
                    ChoiceName(stringResource(choice.label()), chosen)
                }
            }
        }
    }
}

@Composable
private fun ChoiceName(name: String, chosen: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = name,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

private const val DESIGNS_PER_ROW = 3
private val DESIGN_PICTURE_HEIGHT = 128.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DarkModeRow(selected: DarkMode, onSelect: (DarkMode) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.settings_dark_mode), style = MaterialTheme.typography.bodyLarge)
        ChoiceRow(count = DarkMode.entries.size, selected = selected.ordinal, onSelect = { onSelect(DarkMode.entries[it]) }) {
            Text(stringResource(DarkMode.entries[it].label()))
        }
    }
}

/**
 * How physical the app looks: flat, physical controls (the bottom keys, switches, ratings, buttons), or controls
 * and dashboard cards. The words under the switch say what the choice changes.
 */
@Composable
private fun DepthRow(selected: DepthChoice, onSelect: (DepthChoice) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.settings_depth), style = MaterialTheme.typography.bodyLarge)
        ChoiceRow(count = DepthChoice.entries.size, selected = selected.ordinal, onSelect = { onSelect(DepthChoice.entries[it]) }) {
            Text(stringResource(DepthChoice.entries[it].label()), maxLines = 1)
        }
        Text(
            text = stringResource(
                when (selected) {
                    DepthChoice.FLAT -> R.string.settings_depth_flat_summary
                    DepthChoice.CONTROLS -> R.string.settings_depth_controls_summary
                    DepthChoice.CARDS -> R.string.settings_depth_cards_summary
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun DepthChoice.label(): Int = when (this) {
    DepthChoice.FLAT -> R.string.depth_flat
    DepthChoice.CONTROLS -> R.string.depth_controls
    DepthChoice.CARDS -> R.string.depth_cards
}

/** The athlete's birth date, for comparisons with people of the same age; a date picker sets it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthDateItem(date: LocalDate?, onChange: (LocalDate?) -> Unit, modifier: Modifier = Modifier) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { DateTimeFormatter.ofPattern("d MMMM yyyy", locale) }
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_birth_date)) },
        supportingContent = {
            Text(
                date?.let { stringResource(R.string.settings_birth_date_set, format.format(it)) }
                    ?: stringResource(R.string.settings_birth_date_summary),
            )
        },
        modifier = modifier.clickable { picking = true },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            initialDisplayMode = DisplayMode.Input,
        )
        SlabDatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                DialogButton(
                    main = true,
                    onClick = {
                        state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                        picking = false
                    },
                ) { Text(stringResource(R.string.settings_birth_date_save)) }
            },
            dismissButton = {
                if (date != null) {
                    DialogButton(
                        onClick = {
                            onChange(null)
                            picking = false
                        },
                    ) { Text(stringResource(R.string.settings_birth_date_clear)) }
                }
            },
        ) { DatePicker(state = state) }
    }
}

/** When the last backup was made, in words. */
@Composable
private fun BackupState.lastText(): String {
    val locale = LocalConfiguration.current.locales[0]
    val made = last ?: return stringResource(R.string.settings_backup_none)
    return stringResource(R.string.settings_backup_last, made.dayText(locale))
}

private fun Instant.dayText(locale: Locale): String =
    DateTimeFormatter.ofPattern("d MMMM yyyy", locale).format(atZone(ZoneId.systemDefault()))

/**
 * The weekly backup: switching it on asks for its file. While it cannot reach the file, what is wrong stands under
 * it with a button to choose another.
 */
@Composable
private fun WeeklyBackupItem(weekly: WeeklyBackupState?, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    Column(modifier) {
        SwitchItem(
            title = stringResource(R.string.settings_weekly_backup),
            summary = if (weekly == null) {
                stringResource(R.string.settings_weekly_backup_summary)
            } else {
                stringResource(
                    R.string.settings_weekly_backup_on,
                    weekly.file ?: stringResource(R.string.settings_weekly_backup_file),
                    weekly.last.dayText(locale),
                )
            },
            checked = weekly != null,
            onChange = onChange,
        )
        weekly?.problem?.let { problem ->
            Text(
                stringResource(
                    when (problem) {
                        WeeklyBackupProblem.NOT_WRITTEN -> R.string.settings_weekly_backup_not_written
                        WeeklyBackupProblem.NO_ACCESS -> R.string.settings_weekly_backup_no_access
                        WeeklyBackupProblem.FEWER_ENTRIES -> R.string.settings_weekly_backup_fewer
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            TextButton(onClick = { onChange(true) }, modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(stringResource(R.string.settings_weekly_backup_choose))
            }
        }
    }
}

@Composable
private fun BackupMessage.text(): String = when (this) {
    is BackupMessage.Saved -> pluralStringResource(R.plurals.backup_saved, entries, entries)

    is BackupMessage.WeeklyStarted -> pluralStringResource(R.plurals.backup_weekly_started, entries, entries)

    is BackupMessage.Restored -> pluralStringResource(R.plurals.backup_restored, entries, entries)

    is BackupMessage.Failed -> stringResource(
        when (problem) {
            BackupProblem.NOT_SAVED -> R.string.backup_not_saved
            BackupProblem.NOT_OPENED -> R.string.backup_not_opened
            BackupProblem.NOT_A_BACKUP -> R.string.backup_not_a_backup
            BackupProblem.NEWER_VERSION -> R.string.backup_newer_version
            BackupProblem.UNREADABLE_VALUE -> R.string.backup_unreadable_value
        },
    )
}

private fun DesignChoice.label(): Int = when (this) {
    DesignChoice.TACTILE -> R.string.design_tactile
    DesignChoice.SWISS -> R.string.design_swiss
    DesignChoice.BRUTAL -> R.string.design_brutal
    DesignChoice.GLASS -> R.string.design_glass
    DesignChoice.CONSOLE -> R.string.design_console
    DesignChoice.AERO -> R.string.design_aero
    DesignChoice.RISO -> R.string.design_riso
    DesignChoice.INSTRUMENT -> R.string.design_instrument
    DesignChoice.DECO -> R.string.design_deco
}

private fun DesignChoice.description(): Int = when (this) {
    DesignChoice.TACTILE -> R.string.design_tactile_description
    DesignChoice.SWISS -> R.string.design_swiss_description
    DesignChoice.BRUTAL -> R.string.design_brutal_description
    DesignChoice.GLASS -> R.string.design_glass_description
    DesignChoice.CONSOLE -> R.string.design_console_description
    DesignChoice.AERO -> R.string.design_aero_description
    DesignChoice.RISO -> R.string.design_riso_description
    DesignChoice.INSTRUMENT -> R.string.design_instrument_description
    DesignChoice.DECO -> R.string.design_deco_description
}

private fun PaletteChoice.label(): Int = when (this) {
    PaletteChoice.INDIGO -> R.string.palette_indigo
    PaletteChoice.AMBER -> R.string.palette_amber
    PaletteChoice.GREEN -> R.string.palette_green
    PaletteChoice.BLUE -> R.string.palette_blue
    PaletteChoice.SWISS_RED -> R.string.palette_swiss_red
    PaletteChoice.SWISS_COBALT -> R.string.palette_swiss_cobalt
    PaletteChoice.SWISS_MUNICH -> R.string.palette_swiss_munich
    PaletteChoice.SWISS_INK -> R.string.palette_swiss_ink
    PaletteChoice.BRUTAL_LEMON -> R.string.palette_brutal_lemon
    PaletteChoice.BRUTAL_MINT -> R.string.palette_brutal_mint
    PaletteChoice.BRUTAL_CORAL -> R.string.palette_brutal_coral
    PaletteChoice.GLASS_AURORA -> R.string.palette_glass_aurora
    PaletteChoice.GLASS_FJORD -> R.string.palette_glass_fjord
    PaletteChoice.GLASS_DUSK -> R.string.palette_glass_dusk
    PaletteChoice.CONSOLE_AMBER -> R.string.palette_console_amber
    PaletteChoice.CONSOLE_PHOSPHOR -> R.string.palette_console_phosphor
    PaletteChoice.CONSOLE_ICE -> R.string.palette_console_ice
    PaletteChoice.AERO_SKY -> R.string.palette_aero_sky
    PaletteChoice.AERO_LAGOON -> R.string.palette_aero_lagoon
    PaletteChoice.AERO_SUNRISE -> R.string.palette_aero_sunrise
    PaletteChoice.RISO_BLUE_PINK -> R.string.palette_riso_blue_pink
    PaletteChoice.RISO_GREEN_ORANGE -> R.string.palette_riso_green_orange
    PaletteChoice.RISO_PRUSSIAN_VERMILION -> R.string.palette_riso_prussian_vermilion
    PaletteChoice.INSTRUMENT_YELLOW -> R.string.palette_instrument_yellow
    PaletteChoice.INSTRUMENT_ORANGE -> R.string.palette_instrument_orange
    PaletteChoice.INSTRUMENT_GREEN -> R.string.palette_instrument_green
    PaletteChoice.DECO_GOLD -> R.string.palette_deco_gold
    PaletteChoice.DECO_EMERALD -> R.string.palette_deco_emerald
    PaletteChoice.DECO_SAPPHIRE -> R.string.palette_deco_sapphire
}

private fun Sex.label(): Int = when (this) {
    Sex.MALE -> R.string.sex_male
    Sex.FEMALE -> R.string.sex_female
}

private fun DarkMode.label(): Int = when (this) {
    DarkMode.SYSTEM -> R.string.dark_mode_system
    DarkMode.LIGHT -> R.string.dark_mode_light
    DarkMode.DARK -> R.string.dark_mode_dark
}

private fun WidgetChart.label(): Int = when (this) {
    WidgetChart.READINESS -> WidgetMeasure.READINESS.label
    WidgetChart.SLEEP_SCORE -> WidgetMeasure.SLEEP_SCORE.label
    WidgetChart.HRV -> WidgetMeasure.HRV.label
    WidgetChart.RESTING_HR -> WidgetMeasure.RESTING_HR.label
    WidgetChart.FORM -> WidgetMeasure.FORM.label
    WidgetChart.TIME_ASLEEP -> WidgetMeasure.TIME_ASLEEP.label
    WidgetChart.NONE -> R.string.settings_widget_chart_none
}

/** Never joined up to half an hour apart: beyond that, workouts of one sport are separate sessions. */
private val MERGE_GAP_MINUTES = 0..30
private val SLEEP_NEED_MINUTES = 360..600
private const val SLEEP_NEED_STEP = 15

/** The 7 to 9 hours advised for adults (National Sleep Foundation, Hirshkowitz 2015). */
private val ADVISED_SLEEP_MINUTES = 420..540
private const val MINUTE_MILLIS = 60_000L
