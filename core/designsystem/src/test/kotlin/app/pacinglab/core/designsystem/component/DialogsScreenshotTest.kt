package app.pacinglab.core.designsystem.component

import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.ui.test.junit4.v2.createComposeRule
import app.pacinglab.core.designsystem.theme.PacingLabTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The app's dialogs in the default look: a question with two answers, three actions that must wrap, and a date. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w384dp-h832dp-xxhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class DialogsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun confirm() = confirmDialog(dark = false)

    @Test
    fun confirmDark() = confirmDialog(dark = true)

    @Test
    fun threeActions() = threeActionsDialog(dark = false)

    @Test
    fun threeActionsDark() = threeActionsDialog(dark = true)

    @Test
    fun date() = dateDialog(dark = false)

    @Test
    fun dateDark() = dateDialog(dark = true)

    private fun confirmDialog(dark: Boolean) {
        compose.setContent {
            PacingLabTheme(darkTheme = dark) {
                SlabDialog(
                    onDismissRequest = {},
                    title = { Text("Delete this test?") },
                    text = { Text("The model forgets it, and alertness is worked out again without it.") },
                    confirmButton = { DialogButton(onClick = {}, main = true) { Text("Delete") } },
                    dismissButton = { DialogButton(onClick = {}) { Text("Cancel") } },
                )
            }
        }
        captureScreenRoboImage()
    }

    private fun threeActionsDialog(dark: Boolean) {
        compose.setContent {
            PacingLabTheme(darkTheme = dark) {
                SlabDialog(
                    onDismissRequest = {},
                    title = { Text("New values") },
                    text = { Text("Maximum heart rate 186 bpm from 1 December.") },
                    confirmButton = { DialogButton(onClick = {}, main = true, enabled = false) { Text("Save") } },
                    dismissButton = {
                        DialogButton(onClick = {}) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                        DialogButton(onClick = {}) { Text("Cancel") }
                    },
                )
            }
        }
        captureScreenRoboImage()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    private fun dateDialog(dark: Boolean) {
        compose.setContent {
            PacingLabTheme(darkTheme = dark) {
                SlabDatePickerDialog(
                    onDismissRequest = {},
                    confirmButton = { DialogButton(onClick = {}, main = true) { Text("OK") } },
                    dismissButton = { DialogButton(onClick = {}) { Text("Cancel") } },
                ) { DatePicker(state = rememberDatePickerState(initialSelectedDateMillis = DAY)) }
            }
        }
        captureScreenRoboImage()
    }

    private companion object {
        /** 15 June 2020, midnight UTC: a month without today in it, so the picture stays the same. */
        const val DAY = 1_592_179_200_000L
    }
}
