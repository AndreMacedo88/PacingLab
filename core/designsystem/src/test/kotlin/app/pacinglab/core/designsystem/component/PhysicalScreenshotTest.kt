package app.pacinglab.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.pacinglab.core.designsystem.icon.PacingLabIcons
import app.pacinglab.core.designsystem.theme.PacingLabTheme
import app.pacinglab.core.designsystem.theme.Physicality
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every physical control in each look, light and dark: the screens are recorded in the default look only, so these
 * keep the flat look (Material's own components) and the controls-only look in view.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w384dp-h1640dp-xxhdpi")
class PhysicalScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun gallery(physicality: Physicality, dark: Boolean) {
        compose.setContent {
            PacingLabTheme(darkTheme = dark, physicality = physicality) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubTabs(listOf("Sessions", "Load"), selected = 0, onSelect = {})
                        JumpChips(listOf("Physiology", "Racing", "Records"), onJump = {})
                        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ChoiceRow(count = 2, selected = 0, onSelect = {}) { Text(listOf("List", "Calendar")[it]) }
                            DashboardCard {
                                Card(colors = dashboardCardColors(hero = true), border = heroBorder()) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text("A card", style = MaterialTheme.typography.titleMedium)
                                        SpanButtons(listOf(Span.WEEK, Span.MONTH, Span.THREE_MONTHS, Span.YEAR), Span.MONTH, onSelect = {})
                                        RestedPicker(rating = 4, onRate = {})
                                        EffortPicker(rating = null, onRate = {})
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                KeyButton(onClick = {}) { Text("Start") }
                                TonalKeyButton(onClick = {}) { Text("Connect") }
                                OutlinedKeyButton(onClick = {}) { Text("Sync now") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                ToggleSwitch(checked = true)
                                ToggleSwitch(checked = false)
                                KeyButton(onClick = {}, enabled = false) { Text("Disabled") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LatchChip(selected = true, onClick = {}, label = "Intervals", checkMark = true)
                                LatchChip(selected = false, onClick = {}, label = "Walks")
                                LatchChip(selected = false, onClick = {}, label = "Speed", enabled = false)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("22–28 Oct", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                                IconKey(onClick = {}) { Icon(painterResource(PacingLabIcons.ChevronLeft), contentDescription = null) }
                                IconKey(onClick = {
                                }, enabled = false) { Icon(painterResource(PacingLabIcons.ChevronRight), contentDescription = null) }
                            }
                            ProgressGroove(Modifier.fillMaxWidth(), progress = { 0.4f })
                            WellTextField(value = "186", onValueChange = {
                            }, label = { Text("Max HR") }, suffix = { Text("bpm") }, singleLine = true)
                            WellTextField(value = "", onValueChange = {}, label = { Text("Resting HR") }, singleLine = true)
                            FloatingKeyButton(
                                onClick = {},
                                icon = { Icon(painterResource(PacingLabIcons.Add), contentDescription = null) },
                                text = { Text("New values") },
                            )
                            SlabSnackbar(Pinned)
                        }
                        ScrollableTabs(count = 3, selected = 1, onSelect = {
                        }) { Text(listOf("Whole session", "Run", "Interval workout")[it]) }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    private object Pinned : SnackbarData {
        override val visuals = object : SnackbarVisuals {
            override val message = "Pinned to Today"
            override val actionLabel = "Undo"
            override val withDismissAction = false
            override val duration = SnackbarDuration.Short
        }

        override fun performAction() = Unit

        override fun dismiss() = Unit
    }

    @Test
    fun flat() = gallery(Physicality.FLAT, dark = false)

    @Test
    fun flatDark() = gallery(Physicality.FLAT, dark = true)

    @Test
    fun controls() = gallery(Physicality.CONTROLS, dark = false)

    @Test
    fun controlsDark() = gallery(Physicality.CONTROLS, dark = true)

    @Test
    fun cards() = gallery(Physicality.CARDS, dark = false)

    @Test
    fun cardsDark() = gallery(Physicality.CARDS, dark = true)
}
