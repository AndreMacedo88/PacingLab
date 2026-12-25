package app.pacinglab.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pacinglab.core.analytics.alertness.AlertnessHistory
import app.pacinglab.core.analytics.load.AnchorTimeline
import app.pacinglab.core.analytics.load.FitnessModel
import app.pacinglab.core.analytics.load.FormDay
import app.pacinglab.core.analytics.load.TrainingLoads
import app.pacinglab.core.analytics.load.TrainingStatus
import app.pacinglab.core.analytics.load.WeekSummary
import app.pacinglab.core.analytics.load.WorkoutLoad
import app.pacinglab.core.analytics.recovery.Night
import app.pacinglab.core.analytics.recovery.NightlyMetric
import app.pacinglab.core.analytics.recovery.NightlyRange
import app.pacinglab.core.analytics.recovery.Readiness
import app.pacinglab.core.analytics.recovery.SleepDebt
import app.pacinglab.core.analytics.recovery.SleepHealth
import app.pacinglab.core.analytics.recovery.SleepHistory
import app.pacinglab.core.analytics.recovery.SleepScore
import app.pacinglab.core.analytics.workout.TrainingSession
import app.pacinglab.core.analytics.zones.Zones
import app.pacinglab.core.data.reminder.MorningQuestion
import app.pacinglab.core.data.repository.AlertnessRepository
import app.pacinglab.core.data.repository.BackupRepository
import app.pacinglab.core.data.repository.BackupState
import app.pacinglab.core.data.repository.Dashboard
import app.pacinglab.core.data.repository.DashboardLayout
import app.pacinglab.core.data.repository.DashboardRepository
import app.pacinglab.core.data.repository.DayHeartRate
import app.pacinglab.core.data.repository.DayHeartRateRepository
import app.pacinglab.core.data.repository.EfficiencyHistory
import app.pacinglab.core.data.repository.EffortRepository
import app.pacinglab.core.data.repository.NightRepository
import app.pacinglab.core.data.repository.PerformanceRepository
import app.pacinglab.core.data.repository.PlacedCard
import app.pacinglab.core.data.repository.RunningPerformance
import app.pacinglab.core.data.repository.SessionKindRepository
import app.pacinglab.core.data.repository.TrainingLoadRepository
import app.pacinglab.core.data.repository.TrainingStatusRepository
import app.pacinglab.core.data.repository.UserPreferencesRepository
import app.pacinglab.core.data.repository.Vo2MaxHistory
import app.pacinglab.core.data.repository.WellnessRepository
import app.pacinglab.core.data.repository.WorkoutRepository
import app.pacinglab.core.data.strain.DaytimeStrainRepository
import app.pacinglab.core.data.strain.StrainHistory
import app.pacinglab.core.data.sync.SyncScheduler
import app.pacinglab.core.data.weather.RunTimeRepository
import app.pacinglab.core.data.weather.RunTimeState
import app.pacinglab.core.data.weather.WeatherRepository
import app.pacinglab.core.data.weather.WeatherState
import app.pacinglab.core.model.HeartRateSeries
import app.pacinglab.core.model.Route
import app.pacinglab.core.model.RouteColoring
import app.pacinglab.core.model.SessionKind
import app.pacinglab.core.model.Sport
import app.pacinglab.core.model.ZoneModel
import app.pacinglab.core.model.ZoneSet
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlin.math.roundToInt

/** The latest training session, with what its card shows. */
data class LastWorkout(
    val sessionId: String,
    val titles: List<String>,
    val sport: Sport,
    val start: Instant,
    val zoneOffset: ZoneOffset?,
    val movingMillis: Long,
    val distanceMeters: Double?,
    val averageHr: Int?,
    val load: Double?,
    val routes: List<Route>,
    val heartRate: HeartRateSeries = HeartRateSeries.EMPTY,
    val zones: ZoneSet? = null,
    val kind: SessionKind? = null,
    val polarizedZones: ZoneSet? = null,
)

/** A recent gym session the athlete has not rated yet. */
data class GymToRate(
    val sessionId: String,
    val workoutIds: List<String>,
    val start: Instant,
    val zoneOffset: ZoneOffset?,
    val durationMillis: Long,
)

/**
 * Data of the cards that come from other screens, read only while such a card is visible.
 *
 * @property heartRate today's heart rate, with the zones of today's anchors.
 * @property backup what a backup covers, only while a new one is due.
 */
data class TodayExtras(
    val heartRate: DayHeartRate? = null,
    val heartRateZones: ZoneSet? = null,
    val vo2max: Vo2MaxHistory? = null,
    val running: RunningPerformance? = null,
    val efficiency: EfficiencyHistory? = null,
    val weather: WeatherState? = null,
    val trainingStatus: TrainingStatus? = null,
    val strain: StrainHistory? = null,
    val alertness: AlertnessHistory? = null,
    val backup: BackupState? = null,
    val runTimes: RunTimeState? = null,
)

sealed interface TodayUiState {
    data object Loading : TodayUiState

    /**
     * @property readinessHistory readiness on each of the last [TodayViewModel.TILE_DAYS] days, oldest first,
     *   each from the data up to its own day; the last is [readiness]. Tiles take each day's normal ranges
     *   from it.
     * @property nights the nights of the last [TodayViewModel.NIGHT_DAYS] days, oldest first.
     * @property sleepScores the sleep score of each of those nights.
     * @property form the fitness model for the last [TodayViewModel.FORM_DAYS] days; empty without load.
     * @property weekLoads daily load from Monday to Sunday of the current week.
     * @property weekSessions training sessions this week; a warm-up and an interval workout make one.
     * @property heartRateValuesSet false until the athlete has entered a maximal heart rate.
     * @property rested how rested the athlete said they feel today, 1 to 5; null before they answer.
     * @property restedOpen the morning question is open: last night has synced or the fallback time has come
     *   ([MorningQuestion]); it waits otherwise, so that no question shows between midnight and waking.
     * @property gymToRate the newest gym session of today or yesterday when it has no effort rating yet.
     * @property ranges each nightly metric's usual range on each of the last [TodayViewModel.TILE_DAYS]
     *   days, oldest first; null before there are enough nights.
     * @property rangeNights how many nights last night's range of each metric draws on, towards
     *   [NightlyRange.MIN_NIGHTS]; last night itself does not count.
     * @property cards the athlete's arrangement of Today, hidden cards included.
     * @property sleepHealth sleep health on each of the last [TodayViewModel.TILE_DAYS] mornings that has it.
     * @property sleepDebts sleep debt on each of the last [TodayViewModel.TILE_DAYS] mornings that has it.
     */
    data class Loaded(
        val today: LocalDate,
        val readiness: Readiness,
        val nights: List<Night>,
        val sleepScores: Map<LocalDate, SleepScore>,
        val form: List<FormDay>,
        val week: WeekSummary?,
        val weekLoads: List<Double>,
        val weekSessions: Int,
        val lastWorkout: LastWorkout?,
        val heartRateValuesSet: Boolean,
        val readinessHistory: List<Readiness> = listOf(readiness),
        val rested: Int? = null,
        val restedOpen: Boolean = true,
        val gymToRate: GymToRate? = null,
        val ranges: Map<NightlyMetric, List<NightlyRange?>> = emptyMap(),
        val rangeNights: Map<NightlyMetric, Int> = emptyMap(),
        val cards: List<PlacedCard> = DashboardLayout().arrange(TodayCard.catalog),
        val extras: TodayExtras = TodayExtras(),
        val sleepHealth: Map<LocalDate, SleepHealth> = emptyMap(),
        val sleepDebts: Map<LocalDate, SleepDebt> = emptyMap(),
        val routeColoring: RouteColoring = RouteColoring.ZONES_FIVE,
    ) : TodayUiState {
        /** Last night's range of [metric]: the last of [ranges]. */
        fun rangeTonight(metric: NightlyMetric): NightlyRange? = ranges[metric]?.lastOrNull()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val workouts: WorkoutRepository,
    trainingLoad: TrainingLoadRepository,
    nights: NightRepository,
    private val clock: Clock,
    private val scheduler: SyncScheduler,
    private val kinds: SessionKindRepository,
    private val wellness: WellnessRepository,
    private val ratings: EffortRepository,
    private val dashboards: DashboardRepository,
    private val dayHeartRate: DayHeartRateRepository,
    private val performance: PerformanceRepository,
    private val weather: WeatherRepository,
    runTimes: RunTimeRepository,
    private val trainingStatus: TrainingStatusRepository,
    private val strain: DaytimeStrainRepository,
    private val alertness: AlertnessRepository,
    private val backups: BackupRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {
    private val trainingAnchors = trainingLoad.anchors

    private val cards = dashboards.layout(Dashboard.TODAY).map { it.arrange(TodayCard.catalog) }

    private val weatherNow = weather.observe().startingWithLast()

    private val runTimesNow = runTimes.observe().startingWithLast()

    private fun runTimesWhen(shown: Boolean): Flow<RunTimeState?> = if (shown) runTimesNow else flowOf(null)

    /** Cards from other screens cost nothing while hidden: their data is read only when shown. */
    private val extras = cards.map { placed -> placed.filter { it.visible }.mapNotNull { TodayCard.of(it.id) }.toSet() }
        .distinctUntilChanged()
        .flatMapLatest { visible ->
            val performanceCards = combine(
                if (TodayCard.VO2MAX in visible) performance.observeShownVo2Max() else flowOf(null),
                if (TodayCard.RACE_5K in visible) performance.observeRunning() else flowOf(null),
                if (TodayCard.EFFICIENCY in visible) performance.observeEfficiency() else flowOf(null),
                if (TodayCard.STRAIN in visible) strain.observe() else flowOf(null),
                // The To do card asks for a reaction test when one is due.
                if (TodayCard.ALERTNESS in visible || TodayCard.TODO in visible) alertness.observe() else flowOf(null),
            ) { vo2max, running, efficiency, strainHistory, alertnessHistory ->
                TodayExtras(
                    vo2max = vo2max,
                    running = running,
                    efficiency = efficiency,
                    strain = strainHistory,
                    alertness = alertnessHistory,
                )
            }
            combine(
                if (TodayCard.HEART_RATE in visible) dayHeartRate.observeToday() else flowOf(null),
                trainingAnchors,
                performanceCards,
                if (TodayCard.WEATHER in visible) weatherNow else flowOf(null),
                if (TodayCard.TRAINING_STATUS in visible) trainingStatus.observeStatus() else flowOf(null),
            ) { heartRate, anchors, fromPerformance, weatherNow, status ->
                fromPerformance.copy(
                    heartRate = heartRate,
                    heartRateZones = anchors.at(LocalDate.now(clock))?.let { Zones.of(ZoneModel.LTHR_FIVE, it) },
                    weather = weatherNow,
                    trainingStatus = status,
                )
            }.combine(if (TodayCard.TODO in visible) backups.observeDue() else flowOf(null)) { extras, due -> extras.copy(backup = due) }
                .combine(runTimesWhen(TodayCard.RUN_TIME in visible)) { extras, times -> extras.copy(runTimes = times) }
        }

    private val built = combine(
        nights.observeSleep(),
        trainingLoad.observeWorkoutLoads(),
        workouts.observeSessions(),
        trainingLoad.anchors,
        wellness.observeRested(),
    ) { sleep, loads, sessions, anchors, rested -> Inputs(sleep, loads, sessions, anchors, rested) }
        .mapLatest { build(it) }
        .flowOn(Dispatchers.Default)

    /** The time of day, again whenever the morning question can open or close by the clock alone. */
    private val morning = MorningQuestion.observeClock(clock, preferences.preferences.map { it.morningFallback }.distinctUntilChanged())

    private val arrangement = combine(cards, preferences.preferences.map { it.routeColoring }.distinctUntilChanged(), morning, ::Triple)

    val state: StateFlow<TodayUiState> = combine(
        built,
        workouts.observeSessions(),
        ratings.observe(),
        arrangement,
        extras,
    ) { state, sessions, rated, (placed, coloring, clockNow), extra ->
        state.copy(
            gymToRate = gymToRate(sessions, rated, state.today),
            restedOpen = clockNow.isOpen(nightIn = state.nights.any { it.date == clockNow.now.toLocalDate() }),
            cards = placed,
            extras = extra,
            routeColoring = coloring,
        )
    }.stateIn<TodayUiState>(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TodayUiState.Loading)

    /** Saves the athlete's arrangement of Today. */
    fun arrange(cards: List<PlacedCard>) {
        viewModelScope.launch { dashboards.save(Dashboard.TODAY, cards) }
    }

    fun resetArrangement() {
        viewModelScope.launch { dashboards.reset(Dashboard.TODAY) }
    }

    val refreshing: StateFlow<Boolean> =
        scheduler.refreshing.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    fun refresh() {
        scheduler.refresh()
        weather.refresh()
    }

    /** Looks up the weather again, for instance once the athlete allowed location. */
    fun refreshWeather() = weather.refresh()

    /** Keeps the length of run the best time is looked for. */
    fun setRunLength(length: Duration) {
        viewModelScope.launch { preferences.setRunLength(length) }
    }

    /** Records how rested the athlete feels today, or forgets the answer when they pick it again. */
    fun rate(rating: Int) {
        viewModelScope.launch {
            val today = LocalDate.now(clock)
            val current = (state.value as? TodayUiState.Loaded)?.rested
            if (current == rating) wellness.clearRested(today) else wellness.setRested(today, rating)
        }
    }

    /** Rates the workouts of a gym session from 1 to 10. */
    fun rateGym(workoutIds: List<String>, effort: Int) {
        viewModelScope.launch { workoutIds.forEach { ratings.rate(it, effort) } }
    }

    /** The newest gym session from yesterday or today, unless one of its workouts is rated. */
    private fun gymToRate(sessions: List<TrainingSession>, rated: Map<String, Int>, today: LocalDate): GymToRate? {
        val session = EffortRepository.toRate(sessions, rated, today, clock.zone) ?: return null
        val end = session.workouts.maxOf { it.end }
        return GymToRate(
            sessionId = session.id,
            workoutIds = session.workouts.map { it.id },
            start = session.start,
            zoneOffset = session.workouts.first().zoneOffset,
            durationMillis = end.toEpochMilli() - session.start.toEpochMilli(),
        )
    }

    private class Inputs(
        val sleep: SleepHistory,
        val loads: List<WorkoutLoad>,
        val sessions: List<TrainingSession>,
        val anchors: AnchorTimeline,
        val rested: Map<LocalDate, Int>,
    ) {
        val nights: List<Night> get() = sleep.nights
    }

    private suspend fun build(inputs: Inputs): TodayUiState.Loaded {
        val today = LocalDate.now(clock)
        val daily = TrainingLoads.daily(inputs.loads)
        val form = FitnessModel.series(daily, until = today)
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val formByDate = form.associateBy { it.date }
        val history = (TILE_DAYS - 1 downTo 0).map { back ->
            val day = today.minusDays(back.toLong())
            Readiness.of(inputs.nights, formByDate[day], day, inputs.sleep.scores)
        }
        return TodayUiState.Loaded(
            today = today,
            readiness = history.last(),
            readinessHistory = history,
            nights = inputs.nights.filter { it.date > today.minusDays(NIGHT_DAYS.toLong()) },
            sleepScores = inputs.sleep.scores.filterKeys { it > today.minusDays(NIGHT_DAYS.toLong()) },
            form = form.takeLast(FORM_DAYS),
            week = TrainingLoads.weeks(inputs.loads, until = today, count = 1).firstOrNull(),
            weekLoads = List(7) { daily[monday.plusDays(it.toLong())] ?: 0.0 },
            weekSessions = inputs.sessions.count { session ->
                session.workouts.any(TrainingLoads::counts) && !TrainingLoads.dateOf(session.workouts.first(), clock.zone).isBefore(monday)
            },
            lastWorkout = lastWorkout(inputs.sessions, inputs.loads, inputs.anchors),
            heartRateValuesSet = inputs.anchors.at(today) != null,
            rested = inputs.rested[today],
            ranges = NightlyMetric.entries.associateWith { metric ->
                (TILE_DAYS - 1 downTo 0).map { back -> NightlyRange.of(inputs.nights, metric, today.minusDays(back.toLong())) }
            },
            rangeNights = NightlyMetric.entries.associateWith { NightlyRange.nightsBefore(inputs.nights, it, today) },
            sleepHealth = inputs.sleep.health.filterKeys { it > today.minusDays(TILE_DAYS.toLong()) },
            sleepDebts = inputs.sleep.debts.filterKeys { it > today.minusDays(TILE_DAYS.toLong()) },
        )
    }

    /** The newest session that counts as training; detected walks and rides do not. */
    private suspend fun lastWorkout(sessions: List<TrainingSession>, loads: List<WorkoutLoad>, anchors: AnchorTimeline): LastWorkout? {
        val session = sessions.firstOrNull { s -> s.workouts.any(TrainingLoads::counts) } ?: return null
        val streams = session.workouts.map { workouts.streams(it) }
        val byId = loads.associateBy { it.workoutId }
        val scored = session.workouts.mapNotNull { byId[it.id]?.scores }
        val withHr = session.workouts.filter { it.summary.averageHr != null }
        val hrMillis = withHr.sumOf { it.summary.durationMillis }
        val sessionAnchors = anchors.at(TrainingLoads.dateOf(session.workouts.first(), clock.zone))
        return LastWorkout(
            sessionId = session.id,
            titles = session.workouts.mapNotNull { it.title?.takeIf(String::isNotBlank) }.distinct(),
            sport = session.sport,
            start = session.start,
            zoneOffset = session.workouts.first().zoneOffset,
            movingMillis = session.workouts.sumOf { it.summary.durationMillis },
            distanceMeters = session.workouts.mapNotNull { it.summary.distanceMeters }.takeIf { it.isNotEmpty() }?.sum(),
            averageHr = if (hrMillis == 0L) {
                null
            } else {
                (withHr.sumOf { it.summary.averageHr!!.toDouble() * it.summary.durationMillis } / hrMillis).roundToInt()
            },
            load = scored.takeIf { it.isNotEmpty() }?.sumOf { it.stressScore },
            routes = streams.map { it.route }.filterNot { it.isEmpty() },
            heartRate = HeartRateSeries.joined(streams.map { it.heartRate }),
            zones = sessionAnchors?.let { Zones.of(ZoneModel.LTHR_FIVE, it) },
            kind = if (session.sport == Sport.RUN) kinds.kindOf(session, anchors) else null,
            polarizedZones = sessionAnchors?.let { Zones.of(ZoneModel.POLARIZED_THREE, it) },
        )
    }

    /**
     * This flow, starting at once with the last value it had here, null at first: a forecast still being downloaded does
     * not keep the rest of Today waiting, and coming back to Today does not blank its card.
     */
    private fun <T : Any> Flow<T>.startingWithLast(): Flow<T?> {
        var last: T? = null
        return onEach { last = it }.onStart<T?> { emit(last) }
    }

    companion object {
        /** Days the tiles' mini charts show, labelled with weekday initials. */
        const val TILE_DAYS = 7
        const val NIGHT_DAYS = 14
        const val FORM_DAYS = 42
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
