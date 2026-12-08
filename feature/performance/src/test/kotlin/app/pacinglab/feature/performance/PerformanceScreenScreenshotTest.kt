package app.pacinglab.feature.performance

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import app.pacinglab.core.analytics.performance.AerobicEfficiency
import app.pacinglab.core.analytics.performance.BestPair
import app.pacinglab.core.analytics.performance.CriticalSpeed
import app.pacinglab.core.analytics.performance.CriticalSpeedGap
import app.pacinglab.core.analytics.performance.CriticalSpeedResult
import app.pacinglab.core.analytics.performance.DanielsGilbert
import app.pacinglab.core.analytics.performance.DecouplingPoint
import app.pacinglab.core.analytics.performance.EfficiencyPoint
import app.pacinglab.core.analytics.performance.Effort
import app.pacinglab.core.analytics.performance.EffortBests
import app.pacinglab.core.analytics.performance.EffortSource
import app.pacinglab.core.analytics.performance.FitbitDailyVo2Max
import app.pacinglab.core.analytics.performance.FitbitVo2Max
import app.pacinglab.core.analytics.performance.FitnessAge
import app.pacinglab.core.analytics.performance.MarathonShapes
import app.pacinglab.core.analytics.performance.RaceDistance
import app.pacinglab.core.analytics.performance.RacePredictions
import app.pacinglab.core.analytics.performance.RunDistance
import app.pacinglab.core.analytics.performance.RunEfforts
import app.pacinglab.core.analytics.performance.TrainingPaceCalculator
import app.pacinglab.core.analytics.performance.Vo2MaxPoint
import app.pacinglab.core.analytics.performance.Vo2MaxSource
import app.pacinglab.core.analytics.performance.Vo2MaxTrend
import app.pacinglab.core.analytics.session.RepRecovery
import app.pacinglab.core.analytics.zones.Zones
import app.pacinglab.core.data.repository.EfficiencyHistory
import app.pacinglab.core.data.repository.RunningPerformance
import app.pacinglab.core.data.repository.SessionRecoveryPoint
import app.pacinglab.core.data.repository.Vo2MaxHistory
import app.pacinglab.core.data.repository.Vo2MaxMethod
import app.pacinglab.core.data.repository.Vo2MaxOverview
import app.pacinglab.core.designsystem.theme.PacingLabTheme
import app.pacinglab.core.model.HeartRateAnchors
import app.pacinglab.core.model.RaceResult
import app.pacinglab.core.model.ZoneModel
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.util.Locale
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w384dp-h4400dp-xxhdpi")
class PerformanceScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 10, 21)

    /** Four months of PacingLab estimates around a slow rise from 54 to 57, and one lab test. */
    private val labTest = Vo2MaxPoint(today.minusDays(30), 56.5, Vo2MaxSource.TEST)
    private val pacingLabPoints: List<Vo2MaxPoint> = (0 until 120 step 3).map { d ->
        Vo2MaxPoint(today.minusDays(120L - d), 54.0 + 3.0 * d / 120 + 2.5 * sin(d * 1.9), Vo2MaxSource.PACINGLAB)
    } + labTest

    /** The same runs on Daniels' scale, several points lower, and a 5 km race. */
    private val race = RaceResult(today.minusDays(12), 5_000.0, 19 * 60 + 40.0)
    private val danielsPoints: List<Vo2MaxPoint> = pacingLabPoints.filter { it.source == Vo2MaxSource.PACINGLAB }
        .map { Vo2MaxPoint(it.date, it.value - 6.5, Vo2MaxSource.DANIELS) } +
        Vo2MaxPoint(race.date, DanielsGilbert.vdot(race.meters, race.seconds)!!, Vo2MaxSource.RACE)

    /** Google's score after five GPS runs, and the runs' own values. */
    private val googleRuns = listOf(100L to 55.4, 70L to 56.6, 45L to 58.1, 20L to 53.8, 6L to 57.9).map { (back, v) ->
        Vo2MaxPoint(today.minusDays(back), v, Vo2MaxSource.FITBIT)
    }
    private val googleDaily = listOf(
        FitbitDailyVo2Max(today.minusDays(130), 52.2, 2.0),
        FitbitDailyVo2Max(today.minusDays(99), 52.9, 1.1),
        FitbitDailyVo2Max(today.minusDays(69), 53.6, 0.9),
        FitbitDailyVo2Max(today.minusDays(44), 54.5, 0.8),
        FitbitDailyVo2Max(today.minusDays(19), 54.4, 0.7),
        FitbitDailyVo2Max(today.minusDays(5), 54.8, 0.6),
    )

    private fun overview(method: Vo2MaxMethod) = Vo2MaxOverview(
        method = method,
        histories = mapOf(
            Vo2MaxMethod.PACINGLAB to Vo2MaxHistory(pacingLabPoints.sortedBy { it.date }, Vo2MaxTrend.of(pacingLabPoints, today)),
            Vo2MaxMethod.DANIELS to
                Vo2MaxHistory(danielsPoints.sortedBy { it.date }, Vo2MaxTrend.of(danielsPoints, today), Vo2MaxMethod.DANIELS),
            Vo2MaxMethod.GOOGLE to Vo2MaxHistory(
                (googleRuns + labTest).sortedBy { it.date },
                FitbitVo2Max.trend(googleDaily, today),
                Vo2MaxMethod.GOOGLE,
            ),
        ),
        labTests = listOf(labTest),
        races = listOf(race),
    )

    /** Easy runs every few days over five months, getting a little faster. */
    private val efficiencyPoints = (150 downTo 0 step 4).map { back ->
        EfficiencyPoint(today.minusDays(back.toLong()), 2.55 + 0.0012 * (150 - back) + 0.05 * sin(back * 0.9), 6 + back % 5)
    }

    private fun effort(id: String, daysAgo: Long, source: EffortSource, seconds: Double, meters: Double) =
        Effort(id, today.minusDays(daysAgo), source, 0, seconds, meters)

    /** GPS runs at easy to moderate pace and faster interval reps measured by the watch alone. */
    private val bests = EffortBests(
        distances = mapOf(
            RaceDistance.M400 to BestPair(
                effort("g1", 40, EffortSource.GPS, 92.0, 400.0),
                effort("w1", 9, EffortSource.WATCH, 84.0, 400.0),
            ),
            RaceDistance.K1 to
                BestPair(effort("g1", 40, EffortSource.GPS, 257.0, 1_000.0), effort("w2", 58, EffortSource.WATCH, 228.0, 1_000.0)),
            RaceDistance.K3 to
                BestPair(effort("g2", 70, EffortSource.GPS, 925.0, 3_000.0), effort("w3", 22, EffortSource.WATCH, 848.0, 3_000.0)),
            RaceDistance.K5 to
                BestPair(effort("g3", 70, EffortSource.GPS, 1_617.0, 5_000.0), effort("w3", 22, EffortSource.WATCH, 1_453.0, 5_000.0)),
            RaceDistance.K10 to BestPair(effort("g3", 70, EffortSource.GPS, 3_383.0, 10_000.0), null),
        ),
        durations = listOf(
            Triple(60, 4.6 * 60, 4.9 * 60),
            Triple(120, 4.25 * 120, 4.6 * 120),
            Triple(180, 4.1 * 180, 4.46 * 180),
            Triple(300, 3.75 * 300, 4.05 * 300),
            Triple(420, 3.38 * 420, 3.57 * 420),
            Triple(600, 3.37 * 600, 3.66 * 600),
            Triple(720, 3.32 * 720, 3.46 * 720),
            Triple(1_200, 3.13 * 1_200, 3.49 * 1_200),
            Triple(1_800, 3.09 * 1_800, 3.43 * 1_800),
            Triple(3_600, 2.94 * 3_600, null),
        ).associate { (t, gps, watch) ->
            t to
                BestPair(
                    effort("g$t", 30, EffortSource.GPS, t.toDouble(), gps),
                    watch?.let {
                        effort("w$t", 20, EffortSource.WATCH, t.toDouble(), it)
                    },
                )
        },
    )

    private val gap = CriticalSpeedResult(null, CriticalSpeedGap.NO_LONG_EFFORT, listOf(effort("w1", 9, EffortSource.WATCH, 180.0, 802.0)))

    private val fitted = CriticalSpeed.of(
        listOf(
            RunEfforts(
                emptyMap(),
                emptyMap(),
                mapOf(
                    180 to effort("t1", 12, EffortSource.GPS, 180.0, 905.0),
                    420 to effort("t1", 12, EffortSource.GPS, 420.0, 1_830.0),
                    720 to effort("t2", 5, EffortSource.GPS, 720.0, 2_990.0),
                ),
            ),
        ),
        today,
    )

    private fun loaded(criticalSpeed: CriticalSpeedResult) = PerformanceUiState.Loaded(
        today = today,
        vo2max = overview(Vo2MaxMethod.PACINGLAB),
        efficiency = EfficiencyHistory(efficiencyPoints, AerobicEfficiency.trend(efficiencyPoints, today), referenceHr = 142),
        running = RunningPerformance(
            allTime = bests,
            recent = bests,
            criticalSpeed = criticalSpeed,
            predictions = RacePredictions.of(49.6, criticalSpeed.fit, shape),
            vdot = 49.6,
            shape = shape,
            paces = TrainingPaceCalculator.of(49.6),
            decoupling = listOf(
                DecouplingPoint(today.minusDays(400), "d1", 0.7),
                DecouplingPoint(today.minusDays(320), "d2", 6.1),
                DecouplingPoint(today.minusDays(240), "d3", 2.1),
                DecouplingPoint(today.minusDays(60), "d4", 2.0),
            ),
        ),
        fitness = FitnessComparison(FitnessAge.of(55.6), age = 40, averageAtAge = FitnessAge.average(40.0)),
        recoveries = listOf(24.0, 23.0, 26.5, 22.0, 27.0, 25.0, 28.5, 27.0, 30.0, 29.0).mapIndexed { i, drop ->
            SessionRecoveryPoint(today.minusDays(100L - 10 * i), "r$i", RepRecovery(drop, 4, 178))
        },
        heartRateValues = HeartRateAnchors(maxHr = 186, thresholdHr = 167, restingHr = 52).let { anchors ->
            HeartRateValues(
                anchors = anchors,
                zones = Zones.of(ZoneModel.LTHR_FIVE, anchors),
                maxSource = ValueSource.MAX_ESTIMATE,
                thresholdSource = ValueSource.THRESHOLD_ESTIMATE,
                restingSource = ValueSource.NIGHTS,
            )
        },
    )

    /** Twenty weeks of 30 km with a 16 km long run every other week. */
    private val shape = MarathonShapes.of(
        (0 until 140).mapNotNull { back ->
            when {
                back % 14 == 0 -> RunDistance(today.minusDays(back.toLong()), 16_000.0)
                back % 7 in setOf(2, 4, 6) -> RunDistance(today.minusDays(back.toLong()), 8_000.0)
                else -> null
            }
        },
        49.6,
        today,
    )

    @Test
    fun beforeCriticalSpeed() = capture(loaded(gap))

    @Test
    fun withCriticalSpeed() = capture(loaded(fitted))

    @Test
    fun withCriticalSpeedDark() = capture(loaded(fitted), darkTheme = true)

    /** Opened from Today's 5 km tile: scrolled to the race predictions, which flash once. */
    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun openedAtRaces() {
        compose.setContent {
            PacingLabTheme { PerformanceScreen(loaded(fitted), onOpenWorkout = {}, focus = PerformanceCardKind.RACES.id) }
        }
        compose.onRoot().captureRoboImage()
    }

    @Test
    fun theZonesCardOpensHeartRateAndZones() {
        var opened = false
        compose.setContent {
            PacingLabTheme { PerformanceScreen(loaded(fitted), onOpenWorkout = {}, onOpenPhysiology = { opened = true }) }
        }

        compose.onNodeWithText("Heart rate zones").performScrollTo().performClick()

        assertThat(opened).isEqualTo(true)
    }

    @Test
    fun aBestEffortOpensItsRun() {
        var opened: String? = null
        compose.setContent {
            PacingLabTheme { PerformanceScreen(loaded(gap), onOpenWorkout = { opened = it }) }
        }

        compose.onNodeWithText("3:48").performScrollTo().performClick()

        assertThat(opened).isEqualTo("w2")
    }

    /** Paces from about 5:00 to 9:00 /km, where whole-minute pace lines crowd at the slow end. */
    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun efficiencyWithSlowRuns() {
        val points = listOf(380L to 1.95, 200L to 2.7, 150L to 3.2, 120L to 2.55, 100L to 2.4, 70L to 2.65).map { (back, speed) ->
            EfficiencyPoint(today.minusDays(back), speed, 8)
        }
        compose.setContent {
            PacingLabTheme {
                Surface {
                    EfficiencyCard(
                        EfficiencyHistory(points, AerobicEfficiency.trend(points, today), referenceHr = 142),
                        today,
                        Locale.UK,
                        Modifier.padding(16.dp),
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    /** The VO2max card on Google's score: the line holds between runs, the runs' own values as filled dots. */
    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun vo2maxByGoogle() = captureVo2Max(Vo2MaxMethod.GOOGLE)

    /** The VO2max card on Daniels' scale, with a race; fitness age says it still comes from PacingLab. */
    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun vo2maxByDaniels() = captureVo2Max(Vo2MaxMethod.DANIELS)

    @Test
    fun theSwitchChoosesAMethodAndARaceIsEnteredAsItsVdot() {
        var chosen: Vo2MaxMethod? = null
        var saved: RaceResult? = null
        compose.setContent {
            PacingLabTheme {
                Surface {
                    Vo2MaxCard(
                        overview(Vo2MaxMethod.PACINGLAB),
                        today,
                        Locale.UK,
                        actions = Vo2MaxActions(onSelectMethod = { chosen = it }, onSaveRace = { saved = it }),
                    )
                }
            }
        }

        compose.onNodeWithText("Daniels").performClick()
        compose.onNodeWithText("Add a test or race").performClick()
        compose.onNodeWithText("Race").performClick()
        compose.onNodeWithText("Distance").performTextInput("5")
        compose.onNodeWithText("Time").performTextInput("19:57")
        compose.onNodeWithText("VDOT 50.0").assertExists()
        compose.onNodeWithText("Save").performClick()

        assertThat(chosen).isEqualTo(Vo2MaxMethod.DANIELS)
        assertThat(saved).isEqualTo(RaceResult(today, 5_000.0, 19 * 60 + 57.0))
    }

    @Test
    fun typedRacesAreRead() {
        assertThat(raceOf(today, "21,1", "1:32:05")).isEqualTo(RaceResult(today, 21_100.0, 5_525.0))
        assertThat(raceOf(today, "5", "19:57.5")).isEqualTo(RaceResult(today, 5_000.0, 1_197.5))
        assertThat(raceOf(today, "5", "1975")).isEqualTo(null)
        assertThat(raceOf(today, "5", "19:75")).isEqualTo(null)
        assertThat(raceOf(today, "", "19:57")).isEqualTo(null)
    }

    private fun captureVo2Max(method: Vo2MaxMethod) {
        compose.setContent {
            PacingLabTheme {
                Surface {
                    Vo2MaxCard(
                        overview(method),
                        today,
                        Locale.UK,
                        Modifier.padding(16.dp),
                        fitness = FitnessComparison(FitnessAge.of(55.6), age = 40, averageAtAge = FitnessAge.average(40.0)),
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    private fun capture(state: PerformanceUiState, darkTheme: Boolean = false) {
        compose.setContent {
            PacingLabTheme(darkTheme = darkTheme) { PerformanceScreen(state, onOpenWorkout = {}) }
        }
        compose.onRoot().captureRoboImage()
    }
}
