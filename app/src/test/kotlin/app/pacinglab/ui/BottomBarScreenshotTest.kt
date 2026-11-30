package app.pacinglab.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.pacinglab.core.designsystem.theme.PacingLabTheme
import app.pacinglab.navigation.TopLevelDestination
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The tabs at the bottom of the app, with a strip of page above them for the bar's own shadow. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w384dp-h832dp-xxhdpi", application = Application::class)
class BottomBarScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun bar(dark: Boolean, current: TopLevelDestination) {
        compose.setContent {
            PacingLabTheme(darkTheme = dark) {
                Box(Modifier.background(MaterialTheme.colorScheme.surface).padding(top = 24.dp)) { Destinations(current, onSelect = {}) }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    @Test
    fun today() = bar(dark = false, TopLevelDestination.TODAY)

    @Test
    fun todayDark() = bar(dark = true, TopLevelDestination.TODAY)

    @Test
    fun training() = bar(dark = false, TopLevelDestination.TRAINING)

    @Test
    fun trainingDark() = bar(dark = true, TopLevelDestination.TRAINING)

    @Test
    fun performance() = bar(dark = false, TopLevelDestination.PERFORMANCE)

    @Test
    fun performanceDark() = bar(dark = true, TopLevelDestination.PERFORMANCE)

    @Test
    fun body() = bar(dark = false, TopLevelDestination.BODY)

    @Test
    fun bodyDark() = bar(dark = true, TopLevelDestination.BODY)

    @Test
    fun sleep() = bar(dark = false, TopLevelDestination.SLEEP)

    @Test
    fun sleepDark() = bar(dark = true, TopLevelDestination.SLEEP)
}
