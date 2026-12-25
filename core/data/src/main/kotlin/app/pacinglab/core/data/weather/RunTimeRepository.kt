package app.pacinglab.core.data.weather

import app.pacinglab.core.analytics.recovery.Night
import app.pacinglab.core.analytics.recovery.SleepTiming
import app.pacinglab.core.analytics.weather.RunDayBounds
import app.pacinglab.core.analytics.weather.RunTimes
import app.pacinglab.core.analytics.workout.TrainingSession
import app.pacinglab.core.data.repository.AlertnessRepository
import app.pacinglab.core.data.repository.NightRepository
import app.pacinglab.core.data.repository.UserPreferences
import app.pacinglab.core.data.repository.UserPreferencesRepository
import app.pacinglab.core.data.repository.WorkoutRepository
import app.pacinglab.core.model.Sport
import app.pacinglab.core.model.WeatherForecast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/** What the card for the best time to run has to show. */
sealed interface RunTimeState {
    /** Nothing to judge: [weather] tells why there is no forecast. */
    data class NoForecast(val weather: WeatherState) : RunTimeState

    /** @property outdated the forecast is from [fetched], because a new one could not be downloaded. */
    data class Ready(val times: RunTimes, val outdated: Boolean, val fetched: Instant) : RunTimeState
}

/** The best time to run ([RunTimes]) today or tomorrow, from the forecast, the athlete's nights and runs, and the settings. */
@Singleton
class RunTimeRepository @Inject constructor(
    private val weather: WeatherRepository,
    private val nights: NightRepository,
    private val workouts: WorkoutRepository,
    private val alertness: AlertnessRepository,
    private val preferences: UserPreferencesRepository,
    private val clock: Clock,
) {
    private class Athlete(
        val nights: List<Night>,
        val sessions: List<TrainingSession>,
        val preferences: UserPreferences,
        val sharpest: LocalTime?,
    )

    /** Worked out again with each forecast, each change of the athlete's data and each quarter of an hour that passes. */
    fun observe(): Flow<RunTimeState> = combine(
        weather.observe(),
        combine(
            nights.observeNights(),
            workouts.observeSessions(),
            preferences.preferences.distinctUntilChanged(),
            sharpest(),
            ::Athlete,
        ),
        quarters(),
    ) { state, athlete, _ ->
        when (state) {
            is WeatherState.Ready -> RunTimeState.Ready(times(state.forecast, athlete), state.outdated, state.forecast.fetched)
            else -> RunTimeState.NoForecast(state)
        }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    private fun times(forecast: WeatherForecast, athlete: Athlete): RunTimes {
        val now = clock.instant()
        val today = now.atZone(clock.zone).toLocalDate()
        val settings = athlete.preferences
        val timing = SleepTiming.of(athlete.nights, today, settings.freeDays)
        val runs = athlete.sessions.filter { it.sport == Sport.RUN }.sortedByDescending { it.start }
        return RunTimes.of(
            readings = forecast.earlier + forecast.hours,
            sun = forecast.sun,
            length = settings.runLength ?: RunTimes.usualLength(runs.map { Duration.between(it.start, it.end) }),
            now = now,
            zone = clock.zone,
            today = RunDayBounds.of(today, timing, settings.freeDays, athlete.nights.lastOrNull { it.date == today }, clock.zone),
            tomorrow = RunDayBounds.of(today.plusDays(1), timing, settings.freeDays, null, clock.zone),
            work = if (settings.skipWork) settings.workStart to settings.workEnd else null,
            preferDaylight = settings.preferDaylight,
            ranToday = runs.firstOrNull()?.let { it.start.atZone(clock.zone).toLocalDate() == today } == true,
            sharpest = athlete.sharpest,
        )
    }

    /** The middle of the hours in which the athlete is sharpest today; tomorrow's are taken to be the same. */
    private fun sharpest(): Flow<LocalTime?> = alertness.observe().map { history ->
        history.days[history.today]?.best?.let { (from, to) ->
            Instant.ofEpochMilli((from.toEpochMilli() + to.toEpochMilli()) / 2).atZone(clock.zone).toLocalTime()
        }
    }.distinctUntilChanged()

    private fun quarters(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            val step = RunTimes.STEP.toMillis()
            delay(step - clock.millis() % step)
        }
    }
}
