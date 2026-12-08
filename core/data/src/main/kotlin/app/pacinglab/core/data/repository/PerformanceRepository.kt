package app.pacinglab.core.data.repository

import app.pacinglab.core.analytics.geo.speeds
import app.pacinglab.core.analytics.intervals.SprintDetection
import app.pacinglab.core.analytics.load.AnchorTimeline
import app.pacinglab.core.analytics.load.TrainingLoads
import app.pacinglab.core.analytics.performance.AerobicDecoupling
import app.pacinglab.core.analytics.performance.AerobicEfficiency
import app.pacinglab.core.analytics.performance.BestEfforts
import app.pacinglab.core.analytics.performance.CriticalSpeed
import app.pacinglab.core.analytics.performance.CriticalSpeedGap
import app.pacinglab.core.analytics.performance.CriticalSpeedResult
import app.pacinglab.core.analytics.performance.DanielsGilbert
import app.pacinglab.core.analytics.performance.DecouplingPoint
import app.pacinglab.core.analytics.performance.EfficiencyDay
import app.pacinglab.core.analytics.performance.EfficiencyPoint
import app.pacinglab.core.analytics.performance.EffortBests
import app.pacinglab.core.analytics.performance.EffortSource
import app.pacinglab.core.analytics.performance.FitbitDailyVo2Max
import app.pacinglab.core.analytics.performance.FitbitVo2Max
import app.pacinglab.core.analytics.performance.MarathonShape
import app.pacinglab.core.analytics.performance.MarathonShapes
import app.pacinglab.core.analytics.performance.RacePrediction
import app.pacinglab.core.analytics.performance.RacePredictions
import app.pacinglab.core.analytics.performance.RunDistance
import app.pacinglab.core.analytics.performance.RunEfforts
import app.pacinglab.core.analytics.performance.RunVo2Max
import app.pacinglab.core.analytics.performance.TrainingPaceCalculator
import app.pacinglab.core.analytics.performance.TrainingPaces
import app.pacinglab.core.analytics.performance.Vo2MaxPoint
import app.pacinglab.core.analytics.performance.Vo2MaxSource
import app.pacinglab.core.analytics.performance.Vo2MaxTrend
import app.pacinglab.core.analytics.weather.HeatAdjustment
import app.pacinglab.core.analytics.weather.HeatStress
import app.pacinglab.core.analytics.workout.StreamCleaning
import app.pacinglab.core.analytics.workout.TrainingSessions
import app.pacinglab.core.data.weather.SessionWeatherRepository
import app.pacinglab.core.database.store.DailyVitalsStore
import app.pacinglab.core.database.store.MeasurementStore
import app.pacinglab.core.database.store.RaceResultStore
import app.pacinglab.core.database.store.WorkoutStore
import app.pacinglab.core.model.HeartRateAnchors
import app.pacinglab.core.model.Measurement
import app.pacinglab.core.model.MeasurementKind
import app.pacinglab.core.model.RaceResult
import app.pacinglab.core.model.Sport
import app.pacinglab.core.model.Workout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * VO2max as one method tells it: its values and the line through them.
 *
 * @property points oldest first; the estimates from runs are one per day, combined from that day's runs.
 * @property trend PacingLab's and Daniels' Kalman trend through [points], or Google Health's own score.
 */
data class Vo2MaxHistory(val points: List<Vo2MaxPoint>, val trend: Vo2MaxTrend?, val method: Vo2MaxMethod = Vo2MaxMethod.PACINGLAB) {
    companion object {
        val EMPTY = Vo2MaxHistory(emptyList(), null)
    }
}

/**
 * VO2max by every method, the one the screens show, and what the athlete entered.
 *
 * @property labTests lab tests, oldest first; they join PacingLab's line and show on Google's chart.
 * @property races races and time trials, oldest first; their VDOT joins Daniels' line.
 */
data class Vo2MaxOverview(
    val method: Vo2MaxMethod,
    val histories: Map<Vo2MaxMethod, Vo2MaxHistory>,
    val labTests: List<Vo2MaxPoint> = emptyList(),
    val races: List<RaceResult> = emptyList(),
) {
    val shown: Vo2MaxHistory get() = of(method)

    fun of(method: Vo2MaxMethod): Vo2MaxHistory = histories[method] ?: Vo2MaxHistory(emptyList(), null, method)
}

/**
 * Aerobic efficiency of every run with enough steady easy running, and its six-week trend.
 *
 * @property referenceHr the heart rate today's threshold puts the reference at, or null without one.
 */
data class EfficiencyHistory(val points: List<EfficiencyPoint>, val trend: List<EfficiencyDay>, val referenceHr: Int?) {
    companion object {
        val EMPTY = EfficiencyHistory(emptyList(), emptyList(), null)
    }
}

/**
 * What the athlete's runs say about racing.
 *
 * @property allTime best efforts over every run.
 * @property recent best efforts of the last [RECENT_EFFORT_DAYS] days, the three months the card names.
 * @property vdot today's VDOT from Daniels' trend, which the predictions and paces use: Daniels' equations were
 *   drawn from racing runners, so they expect VDOT rather than a lab VO2max.
 * @property decoupling every steady long run's decoupling, oldest first.
 * @property shape the marathon shape that tempers the predictions of long races; null without VDOT.
 * @property paces Daniels' training paces from today's VDOT.
 */
data class RunningPerformance(
    val allTime: EffortBests,
    val recent: EffortBests,
    val criticalSpeed: CriticalSpeedResult,
    val predictions: List<RacePrediction>,
    val vdot: Double?,
    val decoupling: List<DecouplingPoint>,
    val shape: MarathonShape? = null,
    val paces: TrainingPaces? = null,
) {
    companion object {
        val EMPTY = RunningPerformance(
            EffortBests.EMPTY,
            EffortBests.EMPTY,
            CriticalSpeedResult(null, CriticalSpeedGap.NO_SHORT_EFFORT, emptyList()),
            emptyList(),
            null,
            emptyList(),
        )
    }
}

/**
 * Performance measures: VO2max by three methods (PacingLab's own estimate with lab tests, Google Health's score, and
 * Daniels' VDOT with races); aerobic efficiency; best efforts, critical speed, race predictions and aerobic
 * decoupling.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class PerformanceRepository @Inject constructor(
    private val workouts: WorkoutStore,
    private val measurements: MeasurementStore,
    private val races: RaceResultStore,
    trainingLoad: TrainingLoadRepository,
    dailyVitals: DailyVitalsStore,
    weather: SessionWeatherRepository,
    private val preferences: UserPreferencesRepository,
    excluded: ExcludedWorkoutRepository,
    private val clock: Clock,
) {
    /**
     * The runs that count, duplicates removed, with the ids of those the athlete left out of the estimates.
     * Duplicates go first, so that another app's copy of a left-out run does not take its place.
     */
    private class Runs(val all: List<Workout>, val leftOut: Set<String>) {
        val kept: List<Workout> get() = all.filter { it.id !in leftOut }
    }

    private val runs: Flow<Runs> = combine(workouts.observeAll(), excluded.observe()) { all, left ->
        Runs(TrainingSessions.removeDuplicates(all.filter { it.sport == Sport.RUN && TrainingLoads.counts(it) }), left)
    }

    /** WBGT of every run with weather, by workout id, to mark warm runs. */
    private val heat: Flow<Map<String, Double>> = weather.observeFound()
        .map { found -> found.mapValues { (_, w) -> HeatStress.wbgt(w.temperature, w.humidity) } }
        .distinctUntilChanged()

    /** The same, for the heat adjustment; empty when the athlete turned it off. */
    private val adjustingHeat: Flow<Map<String, Double>> =
        combine(heat, preferences.preferences.map { it.heatAdjustment }.distinctUntilChanged()) { wbgt, on -> if (on) wbgt else emptyMap() }

    private class Cached(val value: Double?, val windows: Int, val vdot: Double? = null)

    private data class Key(val workoutId: String, val lastModified: Instant, val anchors: HeartRateAnchors?)

    private val estimates = ConcurrentHashMap<Key, Cached>()

    /** Google Health's daily score and its single runs' values. */
    private class GoogleDays(val daily: List<FitbitDailyVo2Max>, val runs: List<Vo2MaxPoint>)

    private val google: Flow<GoogleDays> = dailyVitals.observe()
        .map { days ->
            GoogleDays(
                daily = days.mapNotNull { day -> day.vo2max?.let { v -> day.vo2maxVariance?.let { FitbitDailyVo2Max(day.date, v, it) } } },
                runs = days.mapNotNull { day -> day.runVo2max?.let { Vo2MaxPoint(day.date, it, Vo2MaxSource.FITBIT) } },
            )
        }

    /** Every method's history and what the athlete entered, before the screens' choice. */
    private class Vo2MaxMethods(
        val histories: Map<Vo2MaxMethod, Vo2MaxHistory>,
        val labTests: List<Vo2MaxPoint>,
        val races: List<RaceResult>,
    )

    private val methods: Flow<Vo2MaxMethods> = combine(
        combine(runs, trainingLoad.anchors, adjustingHeat, ::Triple),
        measurements.observeMeasurements(MeasurementKind.VO2_MAX, Instant.EPOCH, FAR_FUTURE),
        races.observe(),
        google,
    ) { (runs, timeline, wbgt), recorded, raced, google -> VoInputs(runs, timeline, wbgt, recorded, raced, google) }
        .mapLatest { inputs ->
            val today = LocalDate.now(clock)
            val (pacingLab, daniels) = ownPoints(inputs.runs, inputs.timeline, inputs.wbgt)
            val (labTests, fitbit) = inputs.recorded.map { m ->
                Vo2MaxPoint(
                    date = m.time.atZone(m.zoneOffset ?: clock.zone).toLocalDate(),
                    value = m.value,
                    source = if (m.origin == TEST_ORIGIN) Vo2MaxSource.TEST else Vo2MaxSource.FITBIT,
                )
            }.partition { it.source == Vo2MaxSource.TEST }
            val raced = inputs.races.sortedBy { it.date }
            val racePoints = raced.mapNotNull { race ->
                DanielsGilbert.vdot(race.meters, race.seconds)?.let { Vo2MaxPoint(race.date, it, Vo2MaxSource.RACE) }
            }
            fun computed(method: Vo2MaxMethod, points: List<Vo2MaxPoint>) =
                points.sortedBy { it.date }.let { Vo2MaxHistory(it, Vo2MaxTrend.of(it, today), method) }
            // Google's values are its own: its single runs where the API gave them, else what Health Connect has, which
            // after each run is already the filter's value. Runs left out of the estimates stay in, as Google kept them.
            val googleRuns = inputs.google.runs.ifEmpty { fitbit }
            val googleLine = FitbitVo2Max.trend(inputs.google.daily, today) ?: FitbitVo2Max.held(fitbit, today)
            Vo2MaxMethods(
                histories = mapOf(
                    Vo2MaxMethod.PACINGLAB to computed(Vo2MaxMethod.PACINGLAB, pacingLab + labTests),
                    Vo2MaxMethod.DANIELS to computed(Vo2MaxMethod.DANIELS, daniels + racePoints),
                    Vo2MaxMethod.GOOGLE to Vo2MaxHistory((googleRuns + labTests).sortedBy { it.date }, googleLine, Vo2MaxMethod.GOOGLE),
                ),
                labTests = labTests.sortedBy { it.date },
                races = raced,
            )
        }
        .flowOn(Dispatchers.Default)

    /**
     * PacingLab's and Daniels' value of every day with runs that count, from the same steady stretches. A day's runs
     * are averaged by their stretches; overlapping stretches of one day are not independent, so a well-covered day
     * counts as one estimate.
     */
    private suspend fun ownPoints(
        runs: Runs,
        timeline: AnchorTimeline,
        wbgt: Map<String, Double>,
    ): Pair<List<Vo2MaxPoint>, List<Vo2MaxPoint>> {
        class Estimate(val date: LocalDate, val value: Double, val vdot: Double, val windows: Int)
        val byDay = runs.kept.mapNotNull { workout ->
            val date = TrainingLoads.dateOf(workout, clock.zone)
            val anchors = timeline.at(date)
            val key = Key(workout.id, workout.lastModified, anchors)
            val cached = estimates[key] ?: run {
                val streams = workouts.cleanStreams(workout)
                // Runs before August 2026 came without a speed stream; their GPS track gives the same estimates.
                val speed = if (streams.speed.size > 0) streams.speed else streams.route.speeds()
                val estimate = anchors?.let {
                    RunVo2Max.of(streams.heartRate, speed, workout.start.toEpochMilli(), workout.end.toEpochMilli(), it)
                }
                Cached(estimate?.value, estimate?.windows ?: 0, estimate?.vdot).also { estimates[key] = it }
            }
            // Heat raises heart rate at a pace, so a warm run's estimate stands for a higher one in the cool.
            val heat = wbgt[workout.id]
            if (cached.value == null || cached.vdot == null) {
                null
            } else {
                Estimate(
                    date,
                    heat?.let { HeatAdjustment.vo2max(cached.value, it) } ?: cached.value,
                    heat?.let { HeatAdjustment.vdot(cached.vdot, it) } ?: cached.vdot,
                    cached.windows,
                )
            }
        }.groupBy { it.date }
        fun points(source: Vo2MaxSource, value: (Estimate) -> Double) = byDay.map { (date, day) ->
            val windows = day.sumOf { it.windows }
            Vo2MaxPoint(date, day.sumOf { value(it) * it.windows } / windows, source, weight = minOf(1.0, windows / FULL_WEIGHT_WINDOWS))
        }
        return points(Vo2MaxSource.PACINGLAB) { it.value } to points(Vo2MaxSource.DANIELS) { it.vdot }
    }

    /** VO2max by [method], whatever the screens show: calculations that need a particular one ask for it. */
    fun observeVo2Max(method: Vo2MaxMethod): Flow<Vo2MaxHistory> = methods.map { it.histories.getValue(method) }.distinctUntilChanged()

    /** VO2max by the method the athlete chose for the screens. */
    fun observeShownVo2Max(): Flow<Vo2MaxHistory> = observeVo2MaxOverview().map { it.shown }.distinctUntilChanged()

    /** Every method, the chosen one, and the tests and races entered: what the VO2max card shows. */
    fun observeVo2MaxOverview(): Flow<Vo2MaxOverview> =
        combine(methods, preferences.preferences.map { it.vo2maxMethod }.distinctUntilChanged()) { all, method ->
            Vo2MaxOverview(method, all.histories, all.labTests, all.races)
        }

    private data class VoInputs(
        val runs: Runs,
        val timeline: AnchorTimeline,
        val wbgt: Map<String, Double>,
        val recorded: List<Measurement>,
        val races: List<RaceResult>,
        val google: GoogleDays,
    )

    private val efficiencies = ConcurrentHashMap<Key, Cached>()

    private val efficiency: Flow<EfficiencyHistory> = combine(runs, trainingLoad.anchors, adjustingHeat) {
            runs,
            timeline,
            wbgt,
        ->
        Triple(runs, timeline, wbgt)
    }
        .mapLatest { (runs, timeline, wbgt) ->
            val points = runs.kept.mapNotNull { workout ->
                val date = TrainingLoads.dateOf(workout, clock.zone)
                val anchors = timeline.at(date) ?: return@mapNotNull null
                val key = Key(workout.id, workout.lastModified, anchors)
                val cached = efficiencies[key] ?: run {
                    val streams = workouts.cleanStreams(workout)
                    val speed = if (streams.speed.size > 0) streams.speed else streams.route.speeds()
                    val estimate = AerobicEfficiency.of(
                        streams.heartRate,
                        speed,
                        workout.start.toEpochMilli(),
                        workout.end.toEpochMilli(),
                        anchors.thresholdHr,
                    )
                    Cached(estimate?.speedAtReference, estimate?.windows ?: 0).also { efficiencies[key] = it }
                }
                cached.value?.let { speed ->
                    val runWbgt = wbgt[workout.id]
                    EfficiencyPoint(date, runWbgt?.let { speed * HeatAdjustment.speedFactor(it) } ?: speed, cached.windows, runWbgt)
                }
            }.sortedBy { it.date }
            val today = LocalDate.now(clock)
            EfficiencyHistory(
                points,
                AerobicEfficiency.trend(points, today),
                timeline.at(today)?.thresholdHr?.let(AerobicEfficiency::referenceHr),
            )
        }
        .flowOn(Dispatchers.Default)

    fun observeEfficiency(): Flow<EfficiencyHistory> = efficiency

    private class RunAnalysis(val efforts: RunEfforts, val decoupling: Double?)

    private val runAnalyses = ConcurrentHashMap<Key, RunAnalysis>()

    private val danielsHistory: Flow<Vo2MaxHistory> = observeVo2Max(Vo2MaxMethod.DANIELS)

    private val running: Flow<RunningPerformance> = combine(runs, trainingLoad.anchors, danielsHistory, heat) {
            counted,
            timeline,
            vo2,
            wbgt,
        ->
        RunningInputs(counted, timeline, vo2, wbgt)
    }
        .mapLatest { (counted, timeline, vo2, wbgt) ->
            val today = LocalDate.now(clock)
            val runs = counted.all
            val analysed = runs.map { workout ->
                val date = TrainingLoads.dateOf(workout, clock.zone)
                val anchors = timeline.at(date)
                val key = Key(workout.id, workout.lastModified, anchors)
                date to workout.id to (runAnalyses[key] ?: analyse(workout, date, anchors).also { runAnalyses[key] = it })
            }
            val efforts = analysed.map { it.second.efforts }
            // Best efforts are what the watch measured; critical speed and decoupling read heart rate as well.
            val estimating = analysed.filter { it.first.second !in counted.leftOut }
            val recentFrom = today.minusDays(RECENT_EFFORT_DAYS)
            val criticalSpeed = CriticalSpeed.of(estimating.map { it.second.efforts }, today)
            val vdot = vo2.trend?.current?.value
            val shape = vdot?.let { shapeOf(runs, it, today) }
            RunningPerformance(
                allTime = BestEfforts.best(efforts),
                recent = BestEfforts.best(analysed.filter { it.first.first > recentFrom }.map { it.second.efforts }),
                criticalSpeed = criticalSpeed,
                predictions = RacePredictions.of(vdot, criticalSpeed.fit, shape),
                vdot = vdot,
                shape = shape,
                paces = vdot?.let(TrainingPaceCalculator::of),
                decoupling = estimating.mapNotNull { (dated, analysis) ->
                    analysis.decoupling?.let { DecouplingPoint(dated.first, dated.second, it, wbgt[dated.second]) }
                }.sortedBy { it.date },
            )
        }
        .flowOn(Dispatchers.Default)

    fun observeRunning(): Flow<RunningPerformance> = running

    /**
     * The marathon shape at today's VDOT, which race predictions take into account: run distances only, so much
     * lighter than [observeRunning] for a caller that needs no best efforts.
     */
    fun observeShape(): Flow<MarathonShape?> = combine(runs, danielsHistory) { counted, vo2 ->
        vo2.trend?.current?.value?.let { shapeOf(counted.all, it, LocalDate.now(clock)) }
    }

    private fun shapeOf(runs: List<Workout>, vo2max: Double, today: LocalDate): MarathonShape {
        val distances = runs.mapNotNull { run ->
            run.summary.distanceMeters?.let { RunDistance(TrainingLoads.dateOf(run, clock.zone), it) }
        }
        return MarathonShapes.of(distances, vo2max, today)
    }

    private data class RunningInputs(val runs: Runs, val timeline: AnchorTimeline, val vo2: Vo2MaxHistory, val wbgt: Map<String, Double>)

    /**
     * Efforts come from the GPS track where there is one. Without it the watch's own speed is used, except
     * in sprint sessions: at sprint speed it reads far too high.
     */
    private suspend fun analyse(workout: Workout, date: LocalDate, anchors: HeartRateAnchors?): RunAnalysis {
        val streams = workouts.cleanStreams(workout)
        val start = workout.start.toEpochMilli()
        val end = workout.end.toEpochMilli()
        val gps = StreamCleaning.movingSpeeds(streams.route, StreamCleaning.maxStepSpeed(Sport.RUN))
        val (source, speed) = when {
            gps.size > 0 -> EffortSource.GPS to gps
            streams.speed.size > 0 && SprintDetection.detect(streams.speed, start, end) == null -> EffortSource.WATCH to streams.speed
            else -> return RunAnalysis(RunEfforts.EMPTY, null)
        }
        return RunAnalysis(
            BestEfforts.of(workout.id, date, source, speed, streams.heartRate, start, end, anchors),
            AerobicDecoupling.of(streams.heartRate, speed, start, end)?.percent,
        )
    }

    /** Records a lab or field test; a second test on the same day replaces the first. */
    suspend fun saveTest(date: LocalDate, value: Double) {
        val zone = clock.zone
        measurements.saveMeasurements(
            listOf(
                Measurement(
                    sourceRecordId = testId(date),
                    kind = MeasurementKind.VO2_MAX,
                    time = date.atTime(LocalTime.NOON).atZone(zone).toInstant(),
                    zoneOffset = date.atTime(LocalTime.NOON).atZone(zone).offset,
                    value = value,
                    origin = TEST_ORIGIN,
                ),
            ),
        )
    }

    suspend fun deleteTest(date: LocalDate) = measurements.delete(listOf(testId(date)))

    /** Records a race or all-out time trial; a second result over the same distance on a day replaces the first. */
    suspend fun saveRace(race: RaceResult) = races.save(listOf(race))

    suspend fun deleteRace(race: RaceResult) = races.delete(race.date, race.meters)

    suspend fun setMethod(method: Vo2MaxMethod) = preferences.setVo2MaxMethod(method)

    private fun testId(date: LocalDate) = "pacinglab:vo2max-test:$date"

    companion object {
        /** Origin of values the athlete entered, as opposed to those an app wrote to Health Connect. */
        const val TEST_ORIGIN = "app.pacinglab.test"

        /** The recent best efforts: three months, as the span buttons name them everywhere. */
        const val RECENT_EFFORT_DAYS = 91L

        /** Steady stretches at which a day's own estimate counts fully. */
        private const val FULL_WEIGHT_WINDOWS = 20.0

        private val FAR_FUTURE: Instant = Instant.parse("2200-01-01T00:00:00Z")
    }
}
