package app.pacinglab.core.analytics.recovery

import app.pacinglab.core.analytics.session.SessionAnalyzer.within
import app.pacinglab.core.model.BriefAwakening
import app.pacinglab.core.model.DailyVitals
import app.pacinglab.core.model.Measurement
import app.pacinglab.core.model.SleepSession
import app.pacinglab.core.model.SleepStage
import app.pacinglab.core.model.SleepStageType
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * One night: the main sleep and what the watch measured during it, dated by the morning it ended.
 *
 * The night runs from falling asleep (the first sleep stage) to the final awakening (the end of the last
 * one). Time awake in bed before and after is left out of every measure and chart: the watch cannot tell
 * reading in bed from trying to sleep, and lying in after waking says nothing about the sleep. A record
 * without stages is taken whole.
 *
 * @property start falling asleep.
 * @property end the final awakening.
 * @property asleepMillis time asleep (light, deep, REM or unspecified sleep); the whole session when
 *   it has no stages.
 * @property hrvMs heart rate variability (RMSSD) of the night: the watch app's own nightly value when the
 *   Google Health API supplies it, else the median of the watch's five-minute values during the sleep,
 *   which is how Fitbit reports its nightly HRV. Null when the values cover less than
 *   [Nights.MIN_HRV_COVERAGE] of the time asleep and the app's value is missing.
 * @property hrvPartial the watch shared five-minute HRV for only part of the night, too little for a
 *   nightly value.
 * @property restingHr resting heart rate the watch derived from the sleep.
 * @property continuity how unbroken the sleep was; null when the watch recorded no stages.
 * @property zone where the night was spent, for clock times.
 * @property stages the stages as the watch recorded them between [start] and [end], in time order.
 * @property sleepingHeartRate heart rate between [start] and [end]; null when it was not recorded.
 * @property oxygenSaturation average SpO2 of the night in per cent, from the Google Health API.
 * @property skinTemperature skin temperature relative to the watch app's baseline in degrees Celsius,
 *   from the Google Health API.
 * @property briefAwakenings awakenings too short for the awake stage, from the Google Health API; shown,
 *   not scored (brief arousals are part of normal sleep). Null when that source has none for the night.
 */
data class Night(
    val date: LocalDate,
    val start: Instant,
    val end: Instant,
    val asleepMillis: Long,
    val stageMillis: Map<SleepStageType, Long>,
    val hrvMs: Double?,
    val restingHr: Double?,
    val respiratoryRate: Double?,
    val continuity: SleepContinuity? = null,
    val zone: ZoneId = ZoneOffset.UTC,
    val stages: List<SleepStage> = emptyList(),
    val sleepingHeartRate: SleepingHeartRate? = null,
    val hrvPartial: Boolean = false,
    val oxygenSaturation: Double? = null,
    val skinTemperature: Double? = null,
    val briefAwakenings: List<BriefAwakening>? = null,
) {
    /** The middle of the time between falling asleep and the final awakening, for sleep regularity. */
    val midpoint: Instant get() = Instant.ofEpochMilli((start.toEpochMilli() + end.toEpochMilli()) / 2)

    /** [midpoint] as a clock time where the night was spent, in minutes after midnight. */
    val midpointMinuteOfDay: Int get() = midpoint.atZone(zone).toLocalTime().toSecondOfDay() / 60

    /** Time asleep as spans of epoch milliseconds (end exclusive): the asleep stages, or the whole record without stages. */
    fun asleepSpans(): List<LongRange> = if (stages.isEmpty()) {
        listOf(start.toEpochMilli() until end.toEpochMilli())
    } else {
        stages.filter { it.type in Nights.ASLEEP }.map { it.start.toEpochMilli() until it.end.toEpochMilli() }
    }
}

/**
 * The continuity measures of the National Sleep Foundation's sleep quality consensus (Ohayon 2017) that
 * lie between falling asleep and the final awakening. The other two, time to fall asleep and the share
 * of time in bed spent asleep, count from the moment the sleeper tries to sleep, which a watch cannot see.
 *
 * @property wakeAfterOnsetMillis awake time between falling asleep and the final awakening.
 * @property longAwakenings awakenings of five minutes or more after falling asleep.
 */
data class SleepContinuity(val wakeAfterOnsetMillis: Long, val longAwakenings: Int)

object Nights {
    /** Sleeps shorter than this are naps. */
    val MIN_NIGHT: Duration = Duration.ofHours(3)

    /** Awakenings at least this long count towards the consensus limit of one per night. */
    val LONG_AWAKENING: Duration = Duration.ofMinutes(5)

    /** Fewer HRV values than this (half an hour of sleep) give no nightly HRV. */
    const val MIN_HRV_SAMPLES = 6

    /**
     * Share of the time asleep the five-minute HRV values must cover for a nightly value. On complete
     * nights they cover 100-115 %. On 23 and 27 October 2026 Fitbit shared only the first one to three
     * hours (37 and 14 values, in Health Connect and in its own cloud alike) while its app showed a
     * value for the whole night; the median of those fragments was 46 and 33 ms against Fitbit's 71
     * and 58. A night below this share has no HRV rather than a wrong one.
     */
    const val MIN_HRV_COVERAGE = 0.6

    private const val HRV_WINDOW_MILLIS = 5 * 60_000L

    /**
     * Fitbit stamps nightly values (resting heart rate, breathing rate) with the end of the sleep. A
     * resting heart rate stamped elsewhere was derived from daytime wear and runs 10 to 20 bpm higher,
     * so only values this close to the end of a sleep belong to it.
     */
    val NIGHT_VALUE_TOLERANCE: Duration = Duration.ofHours(1)

    internal val ASLEEP = setOf(SleepStageType.LIGHT, SleepStageType.DEEP, SleepStageType.REM, SleepStageType.ASLEEP_UNSPECIFIED)

    /**
     * The main sleep of each morning (the longest sleep ending that day, if it is not a nap), oldest
     * first, with its HRV, resting heart rate and breathing rate.
     */
    fun of(
        sleeps: List<SleepSession>,
        hrv: List<Measurement>,
        restingHr: List<Measurement>,
        respiratoryRate: List<Measurement>,
        zone: ZoneId,
    ): List<Night> {
        val hrvByTime = hrv.sortedBy { it.time }
        val restingByTime = restingHr.sortedBy { it.time }
        val breathingByTime = respiratoryRate.sortedBy { it.time }
        return sleeps
            .map { it to asleep(it) }
            .filter { (_, asleep) -> asleep >= MIN_NIGHT.toMillis() }
            .groupBy { (sleep, _) -> sleep.end.atZone(sleep.zoneOffset ?: zone).toLocalDate() }
            .map { (date, candidates) ->
                val (sleep, asleep) = candidates.maxBy { it.second }
                val (start, end) = sleepPeriod(sleep)
                val stages = sleep.stages.sortedBy { it.start }
                    .filter { it.end > start && it.start < end }
                    .map { it.copy(start = maxOf(it.start, start), end = minOf(it.end, end)) }
                // HRV and the nightly values belong to the whole record, as the watch app reports them.
                val hrvValues = hrvByTime.during(sleep.start, sleep.end).map { it.value }
                val covered = hrvValues.size * HRV_WINDOW_MILLIS >= MIN_HRV_COVERAGE * asleep
                Night(
                    date = date,
                    start = start,
                    end = end,
                    asleepMillis = asleep,
                    stageMillis = stageTotals(stages),
                    hrvMs = if (covered) median(hrvValues, MIN_HRV_SAMPLES) else null,
                    hrvPartial = hrvValues.isNotEmpty() && !covered,
                    restingHr = nearestToEnd(restingByTime, sleep.end),
                    respiratoryRate = nearestToEnd(breathingByTime, sleep.end),
                    continuity = continuity(stages),
                    zone = sleep.zoneOffset ?: zone,
                    stages = stages,
                    sleepingHeartRate = SleepingHeartRate.of(sleep.heartRate.within(start.toEpochMilli(), end.toEpochMilli())),
                )
            }
            .sortedBy { it.date }
    }

    /**
     * [nights] with the watch app's own values of the same mornings: its HRV replaces the median of the
     * 5-minute values (so both apps show the same number, partial nights included), its resting heart
     * rate and breathing rate fill gaps, and SpO2, skin temperature and brief awakenings (those within
     * the night's record) are added.
     */
    fun withVitals(nights: List<Night>, vitals: List<DailyVitals>): List<Night> {
        if (vitals.isEmpty()) return nights
        val byDate = vitals.associateBy { it.date }
        return nights.map { night ->
            val day = byDate[night.date] ?: return@map night
            night.copy(
                hrvMs = day.hrvMs ?: night.hrvMs,
                hrvPartial = night.hrvPartial && day.hrvMs == null,
                restingHr = night.restingHr ?: day.restingHr,
                respiratoryRate = night.respiratoryRate ?: day.breathingRate,
                oxygenSaturation = day.oxygenSaturation,
                skinTemperature = day.skinTemperatureDeviation,
                briefAwakenings = day.briefAwakenings?.filter { it.end > night.start && it.start < night.end },
            )
        }
    }

    private fun asleep(sleep: SleepSession): Long = if (sleep.stages.isEmpty()) {
        Duration.between(sleep.start, sleep.end).toMillis()
    } else {
        sleep.stages.filter { it.type in ASLEEP }.sumOf { Duration.between(it.start, it.end).toMillis() }
    }

    /** From the first sleep stage to the end of the last one; the whole record without stages. */
    private fun sleepPeriod(sleep: SleepSession): Pair<Instant, Instant> {
        val asleep = sleep.stages.filter { it.type in ASLEEP }
        if (asleep.isEmpty()) return sleep.start to sleep.end
        return asleep.minOf { it.start } to asleep.maxOf { it.end }
    }

    /** Awakenings in [stages], which lie between falling asleep and the final awakening. */
    private fun continuity(stages: List<SleepStage>): SleepContinuity? {
        if (stages.none { it.type in ASLEEP }) return null
        // Consecutive awake stages form one awakening.
        val awakenings = mutableListOf<Long>()
        var current = 0L
        for (stage in stages) {
            if (stage.type in ASLEEP) {
                if (current > 0) awakenings += current
                current = 0
            } else if (stage.type == SleepStageType.AWAKE || stage.type == SleepStageType.OUT_OF_BED) {
                current += Duration.between(stage.start, stage.end).toMillis()
            }
        }
        if (current > 0) awakenings += current
        return SleepContinuity(
            wakeAfterOnsetMillis = awakenings.sum(),
            longAwakenings = awakenings.count { it >= LONG_AWAKENING.toMillis() },
        )
    }

    private fun stageTotals(stages: List<SleepStage>): Map<SleepStageType, Long> =
        stages.groupBy { it.type }.mapValues { (_, list) -> list.sumOf { Duration.between(it.start, it.end).toMillis() } }

    /** The value closest to [end] in [byTime], which is in time order. */
    private fun nearestToEnd(byTime: List<Measurement>, end: Instant): Double? = byTime
        .during(end - NIGHT_VALUE_TOLERANCE, end + NIGHT_VALUE_TOLERANCE)
        .minByOrNull { Duration.between(it.time, end).abs() }
        ?.value

    /** The part of a list in time order that lies from [from] to [to], both included. */
    private fun List<Measurement>.during(from: Instant, to: Instant): List<Measurement> {
        // The search never finds an exact match, so it returns where the first later value would go.
        val first = -binarySearch { if (it.time < from) -1 else 1 } - 1
        val end = -binarySearch { if (it.time <= to) -1 else 1 } - 1
        return subList(first, maxOf(first, end))
    }

    /** The median of [values], or null with fewer than [minimum] of them. */
    fun median(values: List<Double>, minimum: Int = 1): Double? {
        if (values.size < minimum || values.isEmpty()) return null
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
    }
}
