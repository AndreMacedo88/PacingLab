package app.pacinglab.feature.sleep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.pacinglab.core.analytics.recovery.FeelingAgreement
import app.pacinglab.core.analytics.recovery.Night
import app.pacinglab.core.analytics.recovery.SleepContinuity
import app.pacinglab.core.analytics.recovery.SleepHistory
import app.pacinglab.core.analytics.recovery.SleepScore
import app.pacinglab.core.analytics.recovery.SleepingHeartRate
import app.pacinglab.core.designsystem.theme.PacingLabTheme
import app.pacinglab.core.model.BriefAwakening
import app.pacinglab.core.model.HeartRateSeries
import app.pacinglab.core.model.SleepStage
import app.pacinglab.core.model.SleepStageType
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w384dp-h3000dp-xxhdpi")
class SleepScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val cest = ZoneOffset.ofHours(2)
    private val last = LocalDate.of(2026, 10, 21)

    /**
     * A night of about five sleep cycles: deep sleep early, REM growing towards the morning, a couple of
     * short awakenings; [shiftMinutes] moves bedtime, [shortenMinutes] cuts the morning. The record starts
     * and ends awake in bed, which the night leaves out as Nights.of does.
     */
    private fun night(date: LocalDate, shiftMinutes: Long, shortenMinutes: Long = 0, index: Int = 0): Night {
        val bedtime = Instant.parse("${date.minusDays(1)}T21:05:00Z").plus(Duration.ofMinutes(shiftMinutes))
        val plan = buildList {
            add(SleepStageType.AWAKE to 18L)
            for (cycle in 0 until 5) {
                add(SleepStageType.LIGHT to 30L + cycle * 3)
                add(SleepStageType.DEEP to (40L - cycle * 9).coerceAtLeast(6))
                add(SleepStageType.LIGHT to 14L)
                add(SleepStageType.REM to 10L + cycle * 8)
                if (cycle == 2 || cycle == 4) add(SleepStageType.AWAKE to 4L + index % 3)
            }
            add(SleepStageType.LIGHT to (25L - shortenMinutes).coerceAtLeast(5))
            add(SleepStageType.AWAKE to 12L)
        }
        var t = bedtime
        val record = plan.map { (type, minutes) -> SleepStage(t, t.plus(Duration.ofMinutes(minutes)), type).also { t = it.end } }
        val onset = record.first { it.type != SleepStageType.AWAKE }.start
        val final = record.last { it.type != SleepStageType.AWAKE }.end
        val stages = record.filter { it.start >= onset && it.end <= final }
        val asleep = stages.filter { it.type != SleepStageType.AWAKE }.sumOf { Duration.between(it.start, it.end).toMillis() }
        val wake = stages.filter { it.type == SleepStageType.AWAKE }
        return Night(
            date = date,
            start = onset,
            end = final,
            asleepMillis = asleep,
            stageMillis = stages.groupBy { it.type }.mapValues { (_, s) -> s.sumOf { Duration.between(it.start, it.end).toMillis() } },
            hrvMs = 60.0 + 6 * sin(index * 1.3),
            restingHr = 56.0 + sin(index * 0.9),
            respiratoryRate = 12.3 + 0.4 * sin(index * 0.7),
            continuity = SleepContinuity(
                wakeAfterOnsetMillis = wake.sumOf { Duration.between(it.start, it.end).toMillis() },
                longAwakenings = wake.count { Duration.between(it.start, it.end) >= Duration.ofMinutes(5) },
            ),
            zone = cest,
            stages = stages,
            sleepingHeartRate = SleepingHeartRate.of(heartRate(onset, final, index)),
        )
    }

    /** A sample every 10 s: falling from about 60 to the low 50s by the middle of the night, then rising slowly. */
    private fun heartRate(from: Instant, to: Instant, index: Int): HeartRateSeries {
        val n = (Duration.between(from, to).seconds / 10).toInt()
        return HeartRateSeries(
            LongArray(n) { from.toEpochMilli() + it * 10_000L },
            IntArray(n) { i ->
                val x = i.toDouble() / n
                (60 - 14 * sin(Math.PI * minOf(x * 1.6, 1.0) / 2) + 6 * x * x + 2 * sin(i / 37.0 + index)).toInt()
            },
        )
    }

    private val nights = (29 downTo 0).map { back ->
        val i = 29 - back
        night(
            last.minusDays(back.toLong()),
            shiftMinutes = (25 * sin(i * 1.1)).toLong(),
            shortenMinutes = if (i % 5 ==
                3
            ) {
                20
            } else {
                0
            },
            index = i,
        )
    }

    private val loaded = SleepHistory.of(nights).let { history ->
        SleepUiState.Loaded(
            history.nights,
            history.scores,
            history.needs,
            rested = mapOf(nights.last().date to 4),
            health = history.health,
            debts = history.debts,
        )
    }

    @Test
    fun lastNight() = capture(loaded)

    @Test
    fun lastNightDark() = capture(loaded, darkTheme = true)

    @Test
    fun patterns() = capture(loaded, view = SleepView.PATTERNS)

    @Test
    fun patternsDark() = capture(loaded, darkTheme = true, view = SleepView.PATTERNS)

    /** Opened from the search at the morning question: Night, scrolled to it. */
    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun openedAtTheMorningQuestion() = capture(loaded, focus = SleepCardKind.RESTED.id)

    /**
     * With the Google Health API connected: SpO2 and skin temperature join the body card, and brief
     * awakenings get a lane of their own (one or two in each stretch of light and REM sleep).
     */
    @Test
    fun withGoogleHealthValues() = capture(
        loaded.copy(
            nights = loaded.nights.mapIndexed { i, night ->
                night.copy(
                    // Two measures outside their range on the last night, for the card's warning.
                    oxygenSaturation = if (i == loaded.nights.lastIndex) 93.9 else 95.4 + 0.6 * sin(i * 0.8),
                    skinTemperature = if (i == loaded.nights.lastIndex) 0.6 else 0.15 * sin(i * 1.1),
                    briefAwakenings = night.stages.filter { it.type == SleepStageType.LIGHT || it.type == SleepStageType.REM }
                        .flatMapIndexed { k, stage ->
                            val first = stage.start.plus(Duration.ofMinutes(4))
                            val one = BriefAwakening(first, first.plus(Duration.ofMinutes(1L + k % 3)))
                            if (stage.type ==
                                SleepStageType.REM
                            ) {
                                listOf(one, BriefAwakening(stage.end.minusSeconds(150), stage.end.minusSeconds(90)))
                            } else {
                                listOf(one)
                            }
                        },
                )
            },
        ),
    )

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun noNights() = capture(SleepUiState.Loaded(emptyList(), emptyMap(), emptyMap()))

    @Test
    fun arrowsStepThroughNights() {
        compose.setContent {
            PacingLabTheme { SleepScreen(state = loaded, onOpenSettings = {}) }
        }
        compose.onNodeWithText("Wednesday 21 October").assertExists()

        compose.onNodeWithContentDescription("Previous night").performClick()
        compose.onNodeWithText("Tuesday 20 October").assertExists()
        compose.onNodeWithContentDescription("Next night").performClick()
        compose.onNodeWithText("Wednesday 21 October").assertExists()
    }

    /** Eighteen rated mornings in which the score loosely follows the feeling. */
    private val agreement: FeelingAgreement = run {
        val pairs = listOf(
            84 to 4, 71 to 3, 66 to 2, 88 to 5, 79 to 4, 74 to 4, 69 to 3, 82 to 3, 91 to 5,
            62 to 2, 77 to 3, 85 to 4, 73 to 4, 80 to 5, 68 to 3, 58 to 1, 76 to 3, 87 to 4,
        )
        val days = pairs.indices.map { last.minusDays((pairs.size - 1 - it).toLong()) }
        FeelingAgreement.of(
            days.zip(pairs).associate { (day, pair) -> day to SleepScore(pair.first, 1.0, 1.0) },
            days.zip(pairs).associate { (day, pair) -> day to pair.second },
        )
    }

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun feelingAndScore() = captureFeeling(darkTheme = false)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun feelingAndScoreDark() = captureFeeling(darkTheme = true)

    private fun captureFeeling(darkTheme: Boolean) {
        compose.setContent {
            PacingLabTheme(darkTheme = darkTheme) {
                // The newest morning is shown and rated, so its dot is ringed.
                val morning = agreement.mornings.last()
                Surface {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        RestedQuestionCard(morning.date, morning.rested, onRate = {}, today = morning.date)
                        FeelingCard(agreement, morning.date)
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    private fun capture(state: SleepUiState, darkTheme: Boolean = false, view: SleepView = SleepView.NIGHT, focus: String? = null) {
        compose.setContent {
            PacingLabTheme(darkTheme = darkTheme) { SleepScreen(state = state, onOpenSettings = {}, initialView = view, focus = focus) }
        }
        compose.onRoot().captureRoboImage()
    }
}
