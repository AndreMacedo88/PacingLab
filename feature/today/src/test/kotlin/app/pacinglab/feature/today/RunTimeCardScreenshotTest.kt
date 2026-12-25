package app.pacinglab.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.pacinglab.core.data.weather.RunTimeState
import app.pacinglab.core.data.weather.WeatherState
import app.pacinglab.core.designsystem.theme.PacingLabTheme
import app.pacinglab.feature.today.SampleRunTimes.ready
import app.pacinglab.feature.today.SampleRunTimes.wet
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.LocalTime
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h1750dp-xxhdpi")
class RunTimeCardScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val calm = ready(minutes = 45)

    /** Rain until late morning and again from three, with a gap just long enough. */
    private val showers = ready(minutes = 105, now = "09:20") { h, r ->
        when (h) {
            in 6..8 -> r.wet(0.6, 70)
            in 9..11 -> r.wet(2.6, 90)
            12 -> r.wet(0.3, 45)
            in 15..16 -> r.wet(1.4, 65)
            in 17..19 -> r.wet(0.4, 40)
            else -> r.copy(precipitationChance = 10)
        }
    }

    /** A gale with rain all day, and a calm day after it. */
    private val storm = ready(minutes = 60, outdated = true) { h, r ->
        if (h < 24) r.wet(0.5 + (h % 5) * 0.6, 95).copy(windSpeed = 12.0, windGusts = 21.0) else r
    }

    /** Only the evening is left beside work, in frost after rain. */
    private val evening = ready(minutes = 30, work = LocalTime.of(8, 0) to LocalTime.of(16, 0), ranToday = true) { h, r ->
        if (h ==
            33
        ) {
            r.wet(0.8, 80)
        } else {
            r.copy(temperature = 1.0, apparentTemperature = -3.0, groundTemperature = if (h >= 42) -1.0 else 1.0)
        }
    }

    @Test
    fun runTimes() = capture(darkTheme = false)

    @Test
    fun runTimesDark() = capture(darkTheme = true)

    @Test
    fun theArrowsChangeTheLengthByAQuarter() {
        val lengths = mutableListOf<Long>()
        show(calm) { lengths += it.toMinutes() }

        compose.onNodeWithContentDescription("Longer run").performClick()
        compose.onNodeWithContentDescription("Shorter run").performClick()

        assertThat(lengths).containsExactly(60L, 30L)
    }

    @Test
    fun theShortestRunHasNoShorterOne() {
        show(ready(minutes = 15))

        compose.onNodeWithContentDescription("Shorter run").assertIsNotEnabled()
    }

    @Test
    fun aFingerOnTheStripReadsOutAnotherTimeWhileItIsThere() {
        show(showers)
        val strip = compose.onNodeWithContentDescription("Times for a run", substring = true)
        compose.onNodeWithText("13:15–15:00").assertIsDisplayed()

        // The day runs from 08:00 to 21:00; its right end is the last run before bed.
        strip.performTouchInput { down(Offset(width - 1f, height / 3f)) }
        compose.onNodeWithText("19:15–21:00").assertIsDisplayed()

        strip.performTouchInput { up() }
        compose.onNodeWithText("13:15–15:00").assertIsDisplayed()
    }

    @Test
    fun theStripStaysUnderTheFingerWhenMoreSpeaksAgainstATime() {
        show(calm)
        val strip = compose.onNodeWithContentDescription("Times for a run", substring = true)
        val before = strip.getUnclippedBoundsInRoot()

        strip.performTouchInput { down(Offset(width - 1f, height / 3f)) }

        compose.onNodeWithText("Dark").assertIsDisplayed()
        compose.onNodeWithText("Near bedtime").assertIsDisplayed()
        assertThat(strip.getUnclippedBoundsInRoot()).isEqualTo(before)
    }

    private fun show(state: RunTimeState, onLength: (Duration) -> Unit = {}) = compose.setContent {
        PacingLabTheme { RunTimeCard(state, Locale.UK, SampleRunTimes.zone, WeatherAccess(), onLength) }
    }

    private fun capture(darkTheme: Boolean) {
        compose.setContent {
            PacingLabTheme(darkTheme = darkTheme) {
                Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (state in listOf(calm, showers, storm, evening, ready(minutes = 180, now = "18:30", work = NIGHT_OWL))) {
                        RunTimeCard(state, Locale.UK, SampleRunTimes.zone, WeatherAccess(), onLength = {})
                    }
                    RunTimeCard(
                        RunTimeState.NoForecast(
                            WeatherState.NeedsLocation,
                        ),
                        Locale.UK,
                        SampleRunTimes.zone,
                        WeatherAccess(),
                        onLength = {
                        },
                    )
                    RunTimeCard(null, Locale.UK, SampleRunTimes.zone, WeatherAccess(), onLength = {})
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    private companion object {
        /** Work that leaves no stretch of three hours. */
        val NIGHT_OWL: Pair<LocalTime, LocalTime> = LocalTime.of(10, 0) to LocalTime.of(20, 0)
    }
}
