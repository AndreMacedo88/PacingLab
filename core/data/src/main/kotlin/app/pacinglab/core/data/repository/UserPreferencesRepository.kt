package app.pacinglab.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.pacinglab.core.analytics.load.BanisterWeighting
import app.pacinglab.core.analytics.weather.RunTimes
import app.pacinglab.core.analytics.workout.TrainingSessions
import app.pacinglab.core.data.reminder.MorningQuestion
import app.pacinglab.core.model.RouteColoring
import app.pacinglab.core.model.ZoneBoundaries
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.Period
import javax.inject.Inject
import javax.inject.Singleton

/** The design themes, each a complete look with colours of its own; mirrors the design system's DesignTheme. */
enum class DesignChoice {
    TACTILE,
    SWISS,
    BRUTAL,
    GLASS,
    CONSOLE,
    AERO,
    RISO,
    INSTRUMENT,
    DECO,
    ;

    /** Its colours, in the order the settings offer them. */
    val palettes: List<PaletteChoice> get() = PaletteChoice.entries.filter { it.design == this }
}

/** The colours of each design theme, its default first; mirrors the design system's ThemePalette. */
enum class PaletteChoice(val design: DesignChoice) {
    INDIGO(DesignChoice.TACTILE),
    AMBER(DesignChoice.TACTILE),
    GREEN(DesignChoice.TACTILE),
    BLUE(DesignChoice.TACTILE),
    SWISS_RED(DesignChoice.SWISS),
    SWISS_COBALT(DesignChoice.SWISS),
    SWISS_MUNICH(DesignChoice.SWISS),
    SWISS_INK(DesignChoice.SWISS),
    BRUTAL_LEMON(DesignChoice.BRUTAL),
    BRUTAL_MINT(DesignChoice.BRUTAL),
    BRUTAL_CORAL(DesignChoice.BRUTAL),
    GLASS_AURORA(DesignChoice.GLASS),
    GLASS_FJORD(DesignChoice.GLASS),
    GLASS_DUSK(DesignChoice.GLASS),
    CONSOLE_AMBER(DesignChoice.CONSOLE),
    CONSOLE_PHOSPHOR(DesignChoice.CONSOLE),
    CONSOLE_ICE(DesignChoice.CONSOLE),
    AERO_SKY(DesignChoice.AERO),
    AERO_LAGOON(DesignChoice.AERO),
    AERO_SUNRISE(DesignChoice.AERO),
    RISO_BLUE_PINK(DesignChoice.RISO),
    RISO_GREEN_ORANGE(DesignChoice.RISO),
    RISO_PRUSSIAN_VERMILION(DesignChoice.RISO),
    INSTRUMENT_YELLOW(DesignChoice.INSTRUMENT),
    INSTRUMENT_ORANGE(DesignChoice.INSTRUMENT),
    INSTRUMENT_GREEN(DesignChoice.INSTRUMENT),
    DECO_GOLD(DesignChoice.DECO),
    DECO_EMERALD(DesignChoice.DECO),
    DECO_SAPPHIRE(DesignChoice.DECO),
}

/** Sets the heart rate weighting of training load: Banister fitted TRIMP to blood lactate separately by sex. */
enum class Sex(val weighting: BanisterWeighting) {
    MALE(BanisterWeighting.MALE),
    FEMALE(BanisterWeighting.FEMALE),
}

/** How physical controls and cards look in the Tactile theme; mirrors the design system's Physicality. Controls and cards by default. */
enum class DepthChoice {
    FLAT,
    CONTROLS,
    CARDS,
}

enum class DarkMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/** What the widget's 7-day chart shows, independently of the measures it shows as figures. */
enum class WidgetChart {
    READINESS,
    SLEEP_SCORE,
    HRV,
    RESTING_HR,
    FORM,
    TIME_ASLEEP,
    NONE,
}

/**
 * Which VO2max every screen shows (the card, Today's tile, the widget, Home Assistant). Calculations keep their own:
 * race predictions, training paces and the marathon shape use [DANIELS], fitness age and training status
 * [PACINGLAB].
 */
enum class Vo2MaxMethod {
    /** PacingLab's own estimate from runs: ACSM cost and heart rate reserve, on a lab VO2max's scale. */
    PACINGLAB,

    /** Google Health's cardio fitness score, as its app shows it. */
    GOOGLE,

    /** The same runs on Daniels' scale: VDOT, running economy included. */
    DANIELS,
}

/**
 * App preferences that are not physiology (those have effective dates and live elsewhere).
 *
 * @property sessionMergeGap workouts closer together than this, with the same sport, form one training session.
 * @property palettes the colour chosen in each design theme, for those where one was; [paletteOf] reads it.
 * @property speedByDefault running speed shows as km/h rather than pace when a session opens.
 * @property sleepNeed a fixed sleep need; null lets PacingLab work it out from the athlete's nights.
 * @property strengthInLoad gym sessions count towards training load, fitness and fatigue.
 * @property sex the athlete's, for the weighting of training load.
 * @property zoneBoundaries zone boundaries the athlete set; empty to work them out from threshold heart rate.
 * @property birthDate the athlete's, for comparisons with people of the same age; null when not given.
 * @property morningReminder a notification asks the morning question when it is still open after waking.
 * @property morningFallback from this time the morning question opens even when last night has not synced.
 * @property gymReminder a notification asks for the effort of a gym session once it has synced.
 * @property illnessNotice a notification tells when the vitals look like an illness two mornings in a row.
 * @property backupReminder Today's To do asks for a backup when the entries have changed since one a month old.
 * @property sessionWeather the weather at the start of each session is looked up when a session opens.
 * @property weeksInFiveZones Trends' weekly table splits time over the five zones rather than the three.
 * @property freeDays days without work or other fixed start, for sleep timing (the mornings of those days).
 * @property heatAdjustment per-run VO2max and aerobic efficiency are corrected for heat.
 * @property widgetChart what the home-screen widget charts over the last seven days.
 * @property routeColoring what routes on maps are coloured by, until changed on the full-screen map.
 * @property vo2maxMethod which VO2max the screens show.
 * @property runLength the length of run the best time is looked for; null until chosen, for the usual length of recent runs.
 * @property skipWork the best time to run leaves out the hours from [workStart] to [workEnd] on days that are not free.
 * @property preferDaylight the best time to run counts a run in the dark as fair at best.
 */
data class UserPreferences(
    val sessionMergeGap: Duration = TrainingSessions.DEFAULT_MAX_GAP,
    val design: DesignChoice = DesignChoice.TACTILE,
    val palettes: Map<DesignChoice, PaletteChoice> = emptyMap(),
    val darkMode: DarkMode = DarkMode.SYSTEM,
    val depth: DepthChoice = DepthChoice.CARDS,
    val speedByDefault: Boolean = false,
    val sleepNeed: Duration? = null,
    val strengthInLoad: Boolean = true,
    val sex: Sex = Sex.MALE,
    val zoneBoundaries: ZoneBoundaries = ZoneBoundaries(),
    val birthDate: LocalDate? = null,
    val morningReminder: Boolean = false,
    val morningFallback: LocalTime = MorningQuestion.DEFAULT_FALLBACK,
    val gymReminder: Boolean = false,
    val illnessNotice: Boolean = false,
    val backupReminder: Boolean = true,
    val sessionWeather: Boolean = true,
    val weeksInFiveZones: Boolean = true,
    val freeDays: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
    val heatAdjustment: Boolean = true,
    val widgetChart: WidgetChart = WidgetChart.READINESS,
    val routeColoring: RouteColoring = RouteColoring.ZONES_FIVE,
    val vo2maxMethod: Vo2MaxMethod = Vo2MaxMethod.PACINGLAB,
    val runLength: Duration? = null,
    val skipWork: Boolean = false,
    val workStart: LocalTime = DEFAULT_WORK_START,
    val workEnd: LocalTime = DEFAULT_WORK_END,
    val preferDaylight: Boolean = true,
) {
    /** The colour the app wears. */
    val palette: PaletteChoice get() = paletteOf(design)

    /** The colour [design] has, or would have when chosen. */
    fun paletteOf(design: DesignChoice): PaletteChoice = palettes[design] ?: design.palettes.first()

    /** Age in whole years on [date], or null without a birth date. */
    fun ageOn(date: LocalDate): Int? = birthDate?.let { Period.between(it, date).years }

    companion object {
        val DEFAULT_WORK_START: LocalTime = LocalTime.of(8, 0)
        val DEFAULT_WORK_END: LocalTime = LocalTime.of(16, 0)
    }
}

@Singleton
class UserPreferencesRepository @Inject constructor(private val dataStore: DataStore<Preferences>) {
    val preferences: Flow<UserPreferences> = dataStore.data.map(::read)

    suspend fun setSessionMergeGap(gap: Duration) {
        require(!gap.isNegative && gap <= MAX_MERGE_GAP) { "Merge gap must be between 0 and $MAX_MERGE_GAP" }
        dataStore.edit { it[SESSION_MERGE_GAP_MINUTES] = gap.toMinutes().toInt() }
    }

    suspend fun setDesign(design: DesignChoice) {
        dataStore.edit { it[DESIGN] = design.name }
    }

    /** Sets the colour of the design theme that [palette] belongs to; each theme keeps its own. */
    suspend fun setPalette(palette: PaletteChoice) {
        dataStore.edit { it[paletteKey(palette.design)] = palette.name }
    }

    suspend fun setDarkMode(mode: DarkMode) {
        dataStore.edit { it[DARK_MODE] = mode.name }
    }

    suspend fun setDepth(depth: DepthChoice) {
        dataStore.edit { it[DEPTH] = depth.name }
    }

    suspend fun setSpeedByDefault(speed: Boolean) {
        dataStore.edit { it[SPEED_BY_DEFAULT] = speed }
    }

    /** A fixed sleep need, or null to work it out from the nights. */
    suspend fun setSleepNeed(need: Duration?) {
        require(need == null || need in MIN_SLEEP_NEED..MAX_SLEEP_NEED) { "Sleep need must be between $MIN_SLEEP_NEED and $MAX_SLEEP_NEED" }
        dataStore.edit { if (need == null) it.remove(SLEEP_NEED_MINUTES) else it[SLEEP_NEED_MINUTES] = need.toMinutes().toInt() }
    }

    suspend fun setStrengthInLoad(count: Boolean) {
        dataStore.edit { it[STRENGTH_IN_LOAD] = count }
    }

    /** Sets or, with nulls, clears the athlete's own zone boundaries. */
    suspend fun setZoneBoundaries(boundaries: ZoneBoundaries) {
        dataStore.edit {
            boundaries.five?.let { five -> it[FIVE_ZONES] = five.joinToString(",") } ?: it.remove(FIVE_ZONES)
            boundaries.polarized?.let { polarized -> it[POLARIZED_ZONES] = polarized.joinToString(",") } ?: it.remove(POLARIZED_ZONES)
        }
    }

    suspend fun setSex(sex: Sex) {
        dataStore.edit { it[SEX] = sex.name }
    }

    /** Sets or, with null, clears the athlete's birth date. */
    suspend fun setBirthDate(date: LocalDate?) {
        dataStore.edit { if (date == null) it.remove(BIRTH_DATE) else it[BIRTH_DATE] = date.toString() }
    }

    suspend fun setMorningReminder(on: Boolean) {
        dataStore.edit { it[MORNING_REMINDER] = on }
    }

    suspend fun setMorningFallback(time: LocalTime) {
        require(time in MorningQuestion.FALLBACK_RANGE) { "Fallback time must be within ${MorningQuestion.FALLBACK_RANGE}" }
        dataStore.edit { it[MORNING_FALLBACK_MINUTES] = time.toSecondOfDay() / 60 }
    }

    suspend fun setGymReminder(on: Boolean) {
        dataStore.edit { it[GYM_REMINDER] = on }
    }

    suspend fun setIllnessNotice(on: Boolean) {
        dataStore.edit { it[ILLNESS_NOTICE] = on }
    }

    suspend fun setBackupReminder(on: Boolean) {
        dataStore.edit { it[BACKUP_REMINDER] = on }
    }

    suspend fun setSessionWeather(on: Boolean) {
        dataStore.edit { it[SESSION_WEATHER] = on }
    }

    suspend fun setFreeDays(days: Set<DayOfWeek>) {
        dataStore.edit { it[FREE_DAYS] = days.mapTo(HashSet()) { day -> day.name } }
    }

    suspend fun setHeatAdjustment(on: Boolean) {
        dataStore.edit { it[HEAT_ADJUSTMENT] = on }
    }

    suspend fun setWeeksInFiveZones(five: Boolean) {
        dataStore.edit { it[WEEKS_IN_FIVE_ZONES] = five }
    }

    suspend fun setWidgetChart(chart: WidgetChart) {
        dataStore.edit { it[WIDGET_CHART] = chart.name }
    }

    suspend fun setRouteColoring(coloring: RouteColoring) {
        dataStore.edit { it[ROUTE_COLORING] = coloring.name }
    }

    suspend fun setVo2MaxMethod(method: Vo2MaxMethod) {
        dataStore.edit { it[VO2MAX_METHOD] = method.name }
    }

    suspend fun setRunLength(length: Duration) {
        require(validRunLength(length)) { "Run length must be quarters of an hour within ${RunTimes.LENGTHS}" }
        dataStore.edit { it[RUN_LENGTH_MINUTES] = length.toMinutes().toInt() }
    }

    suspend fun setSkipWork(on: Boolean) {
        dataStore.edit { it[SKIP_WORK] = on }
    }

    /** Sets the working hours, which start and end on one day. */
    suspend fun setWorkingHours(start: LocalTime, end: LocalTime) {
        require(start < end) { "Work must end after it starts" }
        dataStore.edit {
            it[WORK_START_MINUTES] = start.toSecondOfDay() / 60
            it[WORK_END_MINUTES] = end.toSecondOfDay() / 60
        }
    }

    suspend fun setPreferDaylight(on: Boolean) {
        dataStore.edit { it[PREFER_DAYLIGHT] = on }
    }

    companion object {
        /** The settings in [values], each at its default where none is stored. */
        internal fun read(values: Preferences): UserPreferences = readRunning(values, readGeneral(values))

        private fun readRunning(values: Preferences, general: UserPreferences): UserPreferences {
            val start = values[WORK_START_MINUTES]?.let(::timeOfDay)
            val end = values[WORK_END_MINUTES]?.let(::timeOfDay)
            val valid = start != null && end != null && start < end
            return general.copy(
                runLength = values[RUN_LENGTH_MINUTES]?.let { Duration.ofMinutes(it.toLong()) }?.takeIf(::validRunLength),
                skipWork = values[SKIP_WORK] ?: false,
                workStart = if (valid) start else UserPreferences.DEFAULT_WORK_START,
                workEnd = if (valid) end else UserPreferences.DEFAULT_WORK_END,
                preferDaylight = values[PREFER_DAYLIGHT] ?: true,
            )
        }

        private fun timeOfDay(minutes: Int): LocalTime? = minutes.takeIf {
            it in 0 until 24 * 60
        }?.let { LocalTime.ofSecondOfDay(it * 60L) }

        private fun validRunLength(length: Duration): Boolean =
            length in RunTimes.LENGTHS && length.toMinutes() % RunTimes.STEP.toMinutes() == 0L

        private fun readGeneral(values: Preferences): UserPreferences = UserPreferences(
            sessionMergeGap = values[SESSION_MERGE_GAP_MINUTES]?.let { Duration.ofMinutes(it.toLong()) }
                ?.takeIf { it in Duration.ZERO..MAX_MERGE_GAP } ?: TrainingSessions.DEFAULT_MAX_GAP,
            design = values[DESIGN]?.let { name -> DesignChoice.entries.firstOrNull { it.name == name } } ?: DesignChoice.TACTILE,
            palettes = DesignChoice.entries.mapNotNull { design ->
                values[paletteKey(design)]?.let { name -> design.palettes.firstOrNull { it.name == name } }?.let { design to it }
            }.toMap(),
            darkMode = values[DARK_MODE]?.let { name -> DarkMode.entries.firstOrNull { it.name == name } } ?: DarkMode.SYSTEM,
            depth = values[DEPTH]?.let { name -> DepthChoice.entries.firstOrNull { it.name == name } } ?: DepthChoice.CARDS,
            speedByDefault = values[SPEED_BY_DEFAULT] ?: false,
            sleepNeed = values[SLEEP_NEED_MINUTES]?.let {
                Duration.ofMinutes(it.toLong())
            }?.takeIf { it in MIN_SLEEP_NEED..MAX_SLEEP_NEED },
            strengthInLoad = values[STRENGTH_IN_LOAD] ?: true,
            sex = values[SEX]?.let { name -> Sex.entries.firstOrNull { it.name == name } } ?: Sex.MALE,
            zoneBoundaries = ZoneBoundaries(
                five = values[FIVE_ZONES]?.let { boundaries(it, 4) },
                polarized = values[POLARIZED_ZONES]?.let { boundaries(it, 2) },
            ),
            birthDate = values[BIRTH_DATE]?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            morningReminder = values[MORNING_REMINDER] ?: false,
            morningFallback = values[MORNING_FALLBACK_MINUTES]?.let { LocalTime.ofSecondOfDay(it * 60L) }
                ?.takeIf { it in MorningQuestion.FALLBACK_RANGE } ?: MorningQuestion.DEFAULT_FALLBACK,
            gymReminder = values[GYM_REMINDER] ?: false,
            illnessNotice = values[ILLNESS_NOTICE] ?: false,
            backupReminder = values[BACKUP_REMINDER] ?: true,
            sessionWeather = values[SESSION_WEATHER] ?: true,
            weeksInFiveZones = values[WEEKS_IN_FIVE_ZONES] ?: true,
            freeDays = values[FREE_DAYS]?.mapNotNull { name -> DayOfWeek.entries.firstOrNull { it.name == name } }?.toSet()
                ?: setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
            heatAdjustment = values[HEAT_ADJUSTMENT] ?: true,
            widgetChart = values[WIDGET_CHART]?.let { name ->
                WidgetChart.entries.firstOrNull { it.name == name }
            } ?: WidgetChart.READINESS,
            routeColoring = values[ROUTE_COLORING]?.let { name ->
                RouteColoring.entries.firstOrNull { it.name == name }
            } ?: RouteColoring.ZONES_FIVE,
            vo2maxMethod = values[VO2MAX_METHOD]?.let { name ->
                Vo2MaxMethod.entries.firstOrNull { it.name == name }
            } ?: Vo2MaxMethod.PACINGLAB,
        )

        /** Stored boundaries read back; null when they no longer make a valid set. */
        private fun boundaries(stored: String, count: Int): List<Int>? = stored.split(",").mapNotNull { it.toIntOrNull() }
            .takeIf { it.size == count && it.zipWithNext().all { (a, b) -> b > a } }

        val MAX_MERGE_GAP: Duration = Duration.ofMinutes(60)
        val MIN_SLEEP_NEED: Duration = Duration.ofHours(6)
        val MAX_SLEEP_NEED: Duration = Duration.ofHours(10)
        private val SESSION_MERGE_GAP_MINUTES = intPreferencesKey("session_merge_gap_minutes")
        private val DESIGN = stringPreferencesKey("design")

        /** Tactile's colour keeps the key from before there were other design themes. */
        private fun paletteKey(design: DesignChoice) =
            stringPreferencesKey(if (design == DesignChoice.TACTILE) "theme" else "theme_${design.name.lowercase()}")

        private val DARK_MODE = stringPreferencesKey("dark_mode")
        private val DEPTH = stringPreferencesKey("depth")
        private val SPEED_BY_DEFAULT = booleanPreferencesKey("speed_by_default")
        private val SLEEP_NEED_MINUTES = intPreferencesKey("sleep_need_minutes")
        private val STRENGTH_IN_LOAD = booleanPreferencesKey("strength_in_load")
        private val SEX = stringPreferencesKey("sex")
        private val FIVE_ZONES = stringPreferencesKey("zones_five")
        private val POLARIZED_ZONES = stringPreferencesKey("zones_polarized")
        private val BIRTH_DATE = stringPreferencesKey("birth_date")
        private val MORNING_REMINDER = booleanPreferencesKey("morning_reminder")
        private val MORNING_FALLBACK_MINUTES = intPreferencesKey("morning_fallback_minutes")
        private val GYM_REMINDER = booleanPreferencesKey("gym_reminder")
        private val ILLNESS_NOTICE = booleanPreferencesKey("illness_notice")
        private val BACKUP_REMINDER = booleanPreferencesKey("backup_reminder")
        private val SESSION_WEATHER = booleanPreferencesKey("session_weather")
        private val WEEKS_IN_FIVE_ZONES = booleanPreferencesKey("trends_weeks_five_zones")
        private val FREE_DAYS = stringSetPreferencesKey("free_days")
        private val HEAT_ADJUSTMENT = booleanPreferencesKey("heat_adjustment")
        private val WIDGET_CHART = stringPreferencesKey("widget_chart")
        private val ROUTE_COLORING = stringPreferencesKey("route_coloring")
        private val VO2MAX_METHOD = stringPreferencesKey("vo2max_method")
        private val RUN_LENGTH_MINUTES = intPreferencesKey("run_length_minutes")
        private val SKIP_WORK = booleanPreferencesKey("run_times_skip_work")
        private val WORK_START_MINUTES = intPreferencesKey("work_start_minutes")
        private val WORK_END_MINUTES = intPreferencesKey("work_end_minutes")
        private val PREFER_DAYLIGHT = booleanPreferencesKey("run_times_prefer_daylight")
    }
}
