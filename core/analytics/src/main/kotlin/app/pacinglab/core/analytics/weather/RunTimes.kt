package app.pacinglab.core.analytics.weather

import app.pacinglab.core.analytics.recovery.Night
import app.pacinglab.core.analytics.recovery.SleepTiming
import app.pacinglab.core.analytics.recovery.SleepWindow
import app.pacinglab.core.model.SunTimes
import app.pacinglab.core.model.WeatherCondition
import app.pacinglab.core.model.WeatherReading
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** How well a time suits a run. */
enum class RunLevel { GOOD, FAIR, POOR }

/** What can speak against running at a time, in the order the card names them. */
enum class RunConcern { ICE, SNOW, RAIN, WIND, HEAT, COLD, DARK, BEDTIME }

/** Why a time is not offered at all. */
enum class RunClosed { PAST, WORK, THUNDER }

/**
 * A quarter of an hour under way on a run.
 *
 * @property rain in millimetres an hour, snow as the water it holds; [rainChance] in per cent.
 * @property snowing what falls is snow.
 * @property concerns what makes this time fair or poor; empty at a good one.
 * @property closed why no run may cover this time, or null.
 */
data class RunMoment(
    val start: Instant,
    val temperature: Double,
    val windSpeed: Double,
    val windGusts: Double?,
    val rain: Double,
    val rainChance: Int,
    val snowing: Boolean,
    val wbgt: Double,
    val dark: Boolean,
    val concerns: Map<RunConcern, RunLevel> = emptyMap(),
    val closed: RunClosed? = null,
) {
    val end: Instant get() = start.plus(RunTimes.STEP)
    val level: RunLevel get() = concerns.values.maxOrNull() ?: RunLevel.GOOD
}

/** A run from the first of [moments] to the end of the last. Each condition is as bad as at its worst moment. */
data class RunSlot(val moments: List<RunMoment>) {
    init {
        require(moments.isNotEmpty()) { "A run needs time" }
    }

    val start: Instant get() = moments.first().start
    val end: Instant get() = moments.last().end

    val concerns: Map<RunConcern, RunLevel> = RunConcern.entries.mapNotNull { concern ->
        moments.mapNotNull { it.concerns[concern] }.maxOrNull()?.let { concern to it }
    }.toMap()

    val level: RunLevel get() = concerns.values.maxOrNull() ?: RunLevel.GOOD

    val temperature: Double get() = moments.sumOf { it.temperature } / moments.size

    /** The strongest mean wind and gust along the way, m/s. */
    val windSpeed: Double get() = moments.maxOf { it.windSpeed }
    val windGusts: Double? get() = moments.mapNotNull { it.windGusts }.maxOrNull()

    /** Rain over the run in millimetres, its heaviest rate in millimetres an hour and the highest chance of it. */
    val rain: Double get() = moments.sumOf { it.rain } * RunTimes.STEP.toMinutes() / 60
    val heaviestRain: Double get() = moments.maxOf { it.rain }
    val rainChance: Int get() = moments.maxOf { it.rainChance }
    val snowing: Boolean get() = moments.any { it.snowing }

    /** Some of the run, or all of it, is in the dark. */
    val dark: Boolean get() = moments.any { it.dark }

    /** What warmth and wind cost a run on a course that returns to its start, in per cent of its speed; for comparing times only. */
    val cost: Double = moments.sumOf { RunTimes.warmthCost(it.wbgt) + RunTimes.windCost(it.windSpeed) } / moments.size

    /** The chance and the amount of rain on one coarse scale. */
    internal val rainStep: Int = rainChance / 10 + floor(rain / RunTimes.LIGHT_RAIN + 1e-9).toInt()
}

/** The hours of one day that count: the athlete is up from [wake] and asleep again from [asleep]. */
data class RunDayBounds(val date: LocalDate, val wake: Instant, val asleep: Instant, val working: Boolean) {
    companion object {
        /** Without any nights: asleep from 23:00 to 07:00, as minutes from noon. */
        private val USUAL = SleepWindow(nights = 0, onset = 11 * 60, wake = 19 * 60)

        /**
         * [date] between the usual times of waking and falling asleep, which differ before free days and workdays.
         *
         * @param lastNight the night that ended on [date], when it is known: then it gives the time of waking.
         */
        fun of(date: LocalDate, timing: SleepTiming?, freeDays: Set<DayOfWeek>, lastNight: Night?, zone: ZoneId): RunDayBounds {
            fun night(morning: LocalDate): SleepWindow {
                val free = morning.dayOfWeek in freeDays
                return (if (free) timing?.free ?: timing?.work else timing?.work ?: timing?.free) ?: USUAL
            }
            fun noonOf(day: LocalDate) = day.atTime(LocalTime.NOON).atZone(zone)
            return RunDayBounds(
                date = date,
                wake = lastNight?.end ?: noonOf(date.minusDays(1)).plusMinutes(night(date).wake.toLong()).toInstant(),
                asleep = noonOf(date).plusMinutes(night(date.plusDays(1)).onset.toLong()).toInstant(),
                working = date.dayOfWeek !in freeDays,
            )
        }
    }
}

/**
 * One day's times for a run.
 *
 * @property moments its quarters of an hour from the first to the last that a run may cover, closed ones included.
 * @property slots every run that fits, by start.
 * @property best the one to take; null when none fits.
 * @property window from the earliest start to the latest end of the runs around [best] that are as good; just [best]
 *   when it stands out.
 */
data class RunDay(
    val date: LocalDate,
    val moments: List<RunMoment>,
    val slots: List<RunSlot>,
    val best: RunSlot?,
    val window: Pair<Instant, Instant>?,
) {
    /** So many starts are as good as the best that naming one would claim more than the forecast knows. */
    val anyTime: Boolean
        get() = best != null && window != null &&
            Duration.between(window.first, window.second) >= Duration.between(best.start, best.end).plus(RunTimes.WIDE)

    /** The run that covers [time] most evenly: the one whose middle is nearest. */
    fun slotAround(time: Instant): RunSlot? = slots.minByOrNull {
        abs(it.start.toEpochMilli() + it.end.toEpochMilli() - 2 * time.toEpochMilli())
    }
}

/**
 * When to go for a run of a given length, from the forecast, daylight and the athlete's sleep.
 *
 * Every quarter of an hour is judged on each condition as good, fair or poor, and a run is as good as its worst quarter
 * on its worst condition: no weights that would have to be made up, and the reason can always be named. Runs that come
 * out alike are told apart by how many conditions speak against them, then by rain, then by what warmth and wind cost,
 * and last by how near they are to the hours the athlete is sharpest. That only breaks ties: people last longer in the
 * afternoon than in the morning (Kang 2023), but time trials show it less clearly, and training at one time of day has
 * not been shown to do more than at another (Bruggisser 2023).
 *
 * @property ranToday the athlete has run today, so [shown] looks at tomorrow.
 */
data class RunTimes(val length: Duration, val today: RunDay, val tomorrow: RunDay, val ranToday: Boolean) {
    /** The day to plan for: today, or tomorrow once today has had its run or has no time left for one. */
    val shown: RunDay get() = if (!ranToday && today.best != null) today else tomorrow

    /** Tomorrow's best run when it is on a better level than today's, which is shown. */
    val betterTomorrow: RunDay?
        get() = tomorrow.takeIf { shown === today && it.best != null && it.best.level < today.best!!.level }

    companion object {
        /** Starts and lengths go in steps of a quarter of an hour. */
        val STEP: Duration = Duration.ofMinutes(15)
        val LENGTHS: ClosedRange<Duration> = STEP..Duration.ofHours(3)
        val DEFAULT_LENGTH: Duration = Duration.ofMinutes(45)

        /** Runs whose usual length is offered at first. */
        const val USUAL_RUNS = 10

        /** Starts spread over at least this long, all as good: "any time". */
        internal val WIDE: Duration = Duration.ofHours(1)

        /** Time to wake up before the first start. */
        private val AFTER_WAKING: Duration = Duration.ofHours(1)

        /**
         * Hard exercise that ends less than 4 h before the usual time of falling asleep goes with later and shorter
         * sleep, the more so the nearer it is (Leota 2025). Less than 2 h before, no run is offered.
         */
        private val BEDTIME_FAIR: Duration = Duration.ofHours(4)
        private val BEDTIME_CLOSED: Duration = Duration.ofHours(2)

        /** Rain in millimetres an hour, and its chance in per cent. */
        const val LIGHT_RAIN = 0.2
        const val RAIN = 1.0
        const val RAIN_CHANCE = 30

        /**
         * Mean wind 10 m above ground in whole m/s, the height of forecasts. Over open country with few buildings a runner
         * meets about 0.6 of it, so 6 m/s stand for less than the 4 m/s below which a wind tunnel study found no effect
         * beyond the usual variation (Yamashita 2024). Gusts from 17 m/s break branches.
         */
        const val WIND_FAIR = 7
        const val WIND_POOR = 11
        const val GUSTS_POOR = 17
        private const val WIND_AT_RUNNER = 0.6

        /** In WBGT: from 18 °C heart rate runs higher, from 23 °C heat illness becomes a risk ([HeatStressLevel]). */
        private const val WARM = 18.0
        private const val HOT = 23.0

        /** What the air feels like; from -27 °C exposed skin can freeze. */
        private const val COLD = -10
        private const val FREEZING = -27

        /** Rain over the hours before that leaves the ground wet, mm; and the snow that covers it, m. */
        private const val WET_GROUND = 0.2
        private val DRYING: Duration = Duration.ofHours(12)
        private const val SNOW_COVER = 0.01

        /** After sunset and before sunrise there is light enough to run by for about this long. */
        private val TWILIGHT: Duration = Duration.ofMinutes(30)

        /** A storm is over half an hour after the last thunder (Walsh 2013). */
        private val AFTER_THUNDER: Duration = Duration.ofMinutes(30)

        /** Speed lost per degree of WBGT outside the best range, per cent ([HeatAdjustment]). */
        internal fun warmthCost(wbgt: Double): Double =
            100 * HeatAdjustment.PER_DEGREE * maxOf(0.0, wbgt - HeatAdjustment.OPTIMUM_UPPER, HeatAdjustment.OPTIMUM_LOWER - wbgt)

        /**
         * The share of energy that wind adds on a course that returns to its start. Air resistance takes 7.5 % of the
         * energy at 6 m/s and grows with the square of the speed through the air (Pugh 1971), 0.21 % per (m/s)²; over
         * an equal way with and against a wind w, the mean of (v + w)² and (v - w)² is w² above v².
         */
        internal fun windCost(speed: Double): Double = 100 * 0.075 / 36 * (WIND_AT_RUNNER * speed) * (WIND_AT_RUNNER * speed)

        /** The usual length of a run from the [lengths] of recent ones, latest first: their median to the nearest quarter. */
        fun usualLength(lengths: List<Duration>): Duration {
            val recent = lengths.take(USUAL_RUNS).sorted()
            if (recent.isEmpty()) return DEFAULT_LENGTH
            val median = (recent[(recent.size - 1) / 2].toMinutes() + recent[recent.size / 2].toMinutes()) / 2.0
            return STEP.multipliedBy((median / STEP.toMinutes()).roundToInt().toLong()).coerceIn(LENGTHS)
        }

        /**
         * @param readings hourly weather, oldest first, with the hours before [now] that can have left the ground wet.
         * @param work hours without a run on working days, from the first time to the second; null to offer them too.
         * @param preferDaylight a run in the dark counts as fair at best.
         * @param sharpest the middle of the hours the athlete is sharpest, or null when it is not known.
         */
        fun of(
            readings: List<WeatherReading>,
            sun: List<SunTimes>,
            length: Duration,
            now: Instant,
            zone: ZoneId,
            today: RunDayBounds,
            tomorrow: RunDayBounds,
            work: Pair<LocalTime, LocalTime>? = null,
            preferDaylight: Boolean = true,
            ranToday: Boolean = false,
            sharpest: LocalTime? = null,
        ): RunTimes {
            val judge = Judge(readings, sun, now, zone, work, preferDaylight)
            return RunTimes(length, day(judge, today, length, sharpest), day(judge, tomorrow, length, sharpest), ranToday)
        }

        private fun day(judge: Judge, bounds: RunDayBounds, length: Duration, sharpest: LocalTime?): RunDay {
            val moments = judge.moments(bounds)
            val count = (length.toMinutes() / STEP.toMinutes()).toInt().coerceAtLeast(1)
            val slots = moments.windowed(count).filter { run ->
                run.all { it.closed == null } && run.zipWithNext().all { (a, b) -> a.end == b.start }
            }.map(::RunSlot)
            val target = sharpest?.let { bounds.date.atTime(it).atZone(judge.zone).toInstant().toEpochMilli() }
            val best = slots.minWithOrNull(
                compareBy<RunSlot> { it.against(RunLevel.POOR) }
                    .thenBy { it.against(RunLevel.FAIR) }
                    .thenBy { it.rainStep }
                    .thenBy { it.cost.roundToInt() }
                    .thenBy { slot -> target?.let { abs((slot.start.toEpochMilli() + slot.end.toEpochMilli()) / 2 - it) } ?: 0L }
                    .thenBy { it.start },
            )
            return RunDay(bounds.date, moments, slots, best, best?.let { window(slots, it) })
        }

        private fun RunSlot.against(level: RunLevel): Int = concerns.values.count { it == level }

        /** The unbroken stretch of starts around [best] that are as good: the same concerns, about as dry and as costly. */
        private fun window(slots: List<RunSlot>, best: RunSlot): Pair<Instant, Instant> {
            fun alike(slot: RunSlot) = slot.concerns == best.concerns && slot.rainStep <= best.rainStep + 1 && slot.cost <= best.cost + 1
            val at = slots.indexOf(best)
            var first = at
            while (first > 0 && alike(slots[first - 1]) && slots[first - 1].start.plus(STEP) == slots[first].start) first--
            var last = at
            while (last < slots.lastIndex && alike(slots[last + 1]) && slots[last].start.plus(STEP) == slots[last + 1].start) last++
            return slots[first].start to slots[last].end
        }

        /** Judges quarters of an hour against one forecast. */
        private class Judge(
            private val readings: List<WeatherReading>,
            private val sun: List<SunTimes>,
            private val now: Instant,
            val zone: ZoneId,
            private val work: Pair<LocalTime, LocalTime>?,
            private val preferDaylight: Boolean,
        ) {
            /** The day's quarters, from an hour after waking to the last a run may cover before bed. */
            fun moments(bounds: RunDayBounds): List<RunMoment> {
                val from = ceil(bounds.wake.plus(AFTER_WAKING))
                val until = bounds.asleep.minus(BEDTIME_CLOSED)
                return generateSequence(from) { it.plus(STEP) }
                    .takeWhile { !it.plus(STEP).isAfter(until) }
                    .mapNotNull { moment(it, bounds) }
                    .toList()
            }

            private fun moment(start: Instant, bounds: RunDayBounds): RunMoment? {
                val reading = readings.lastOrNull { it.time <= start }?.takeIf { start < it.time.plus(HOUR) } ?: return null
                val end = start.plus(STEP)
                val snowing = reading.condition == WeatherCondition.SNOW
                val moment = RunMoment(
                    start = start,
                    temperature = reading.temperature,
                    windSpeed = reading.windSpeed,
                    windGusts = reading.windGusts,
                    rain = reading.precipitation,
                    rainChance = reading.precipitationChance ?: 0,
                    snowing = snowing,
                    wbgt = HeatStress.wbgtOfDewPoint(reading.temperature, reading.dewPoint),
                    dark = dark(start, end, reading),
                )
                val concerns = buildMap {
                    putAll(ground(reading))
                    rain(moment)?.let { put(RunConcern.RAIN, it) }
                    wind(moment)?.let { put(RunConcern.WIND, it) }
                    if (moment.wbgt >= WARM) put(RunConcern.HEAT, if (moment.wbgt >= HOT) RunLevel.POOR else RunLevel.FAIR)
                    val felt = reading.apparentTemperature.roundToInt()
                    if (felt <= COLD) put(RunConcern.COLD, if (felt <= FREEZING) RunLevel.POOR else RunLevel.FAIR)
                    if (moment.dark && preferDaylight) put(RunConcern.DARK, RunLevel.FAIR)
                    if (end > bounds.asleep.minus(BEDTIME_FAIR)) put(RunConcern.BEDTIME, RunLevel.FAIR)
                }
                return moment.copy(concerns = concerns, closed = closed(start, end, bounds))
            }

            private fun rain(moment: RunMoment): RunLevel? = when {
                moment.rain >= RAIN -> RunLevel.POOR
                moment.rain >= LIGHT_RAIN || moment.rainChance >= RAIN_CHANCE -> RunLevel.FAIR
                else -> null
            }

            /** Judged in the whole metres per second the card shows. */
            private fun wind(moment: RunMoment): RunLevel? {
                val speed = moment.windSpeed.roundToInt()
                return when {
                    speed >= WIND_POOR || (moment.windGusts?.roundToInt() ?: 0) >= GUSTS_POOR -> RunLevel.POOR
                    speed >= WIND_FAIR -> RunLevel.FAIR
                    else -> null
                }
            }

            /** Ice where the ground is frozen and has been rained on, now or in the hours before; snow where it lies or falls. */
            private fun ground(reading: WeatherReading): Map<RunConcern, RunLevel> {
                val lying = (reading.snowDepth ?: 0.0) >= SNOW_COVER
                val recent = readings.filter { it.time <= reading.time && it.time > reading.time.minus(DRYING) }
                val (snow, rain) = recent.partition { it.condition == WeatherCondition.SNOW }
                val frozen = (reading.groundTemperature ?: return if (lying) SNOWED else emptyMap()) <= 0
                return when {
                    frozen && rain.sumOf { it.precipitation } >= WET_GROUND -> mapOf(RunConcern.ICE to RunLevel.POOR)
                    lying || (frozen && snow.sumOf { it.precipitation } >= WET_GROUND) -> SNOWED
                    else -> emptyMap()
                }
            }

            private fun dark(start: Instant, end: Instant, reading: WeatherReading): Boolean = if (sun.isEmpty()) {
                !reading.daylight
            } else {
                sun.none { start >= it.sunrise.minus(TWILIGHT) && end <= it.sunset.plus(TWILIGHT) }
            }

            private fun closed(start: Instant, end: Instant, bounds: RunDayBounds): RunClosed? = when {
                start < now -> RunClosed.PAST
                thunder(start) -> RunClosed.THUNDER
                bounds.working && work != null && overlaps(start, end, bounds.date, work) -> RunClosed.WORK
                else -> null
            }

            /** Thunder in the hour of [start], or until half an hour before it. */
            private fun thunder(start: Instant): Boolean = readings.any {
                it.condition == WeatherCondition.THUNDERSTORM && start >= it.time && start < it.time.plus(HOUR).plus(AFTER_THUNDER)
            }

            private fun overlaps(start: Instant, end: Instant, date: LocalDate, hours: Pair<LocalTime, LocalTime>): Boolean =
                end > date.atTime(hours.first).atZone(zone).toInstant() && start < date.atTime(hours.second).atZone(zone).toInstant()

            /** The next quarter of an hour on the clock. */
            private fun ceil(time: Instant): Instant {
                val step = STEP.seconds
                return Instant.ofEpochSecond(Math.ceilDiv(time.epochSecond + if (time.nano > 0) 1 else 0, step) * step)
            }
        }

        private val HOUR: Duration = Duration.ofHours(1)
        private val SNOWED = mapOf(RunConcern.SNOW to RunLevel.FAIR)
    }
}
