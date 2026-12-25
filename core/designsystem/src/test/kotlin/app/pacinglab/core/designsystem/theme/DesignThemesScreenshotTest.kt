package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.pacinglab.core.designsystem.chart.DataScreen
import app.pacinglab.core.designsystem.chart.Sparkline
import app.pacinglab.core.designsystem.component.AppFrame
import app.pacinglab.core.designsystem.component.CardHeader
import app.pacinglab.core.designsystem.component.ChoiceRow
import app.pacinglab.core.designsystem.component.ColourSwatch
import app.pacinglab.core.designsystem.component.DashboardCard
import app.pacinglab.core.designsystem.component.DialogButton
import app.pacinglab.core.designsystem.component.EffortPicker
import app.pacinglab.core.designsystem.component.FloatingKeyButton
import app.pacinglab.core.designsystem.component.IconKey
import app.pacinglab.core.designsystem.component.JumpChips
import app.pacinglab.core.designsystem.component.KeyBar
import app.pacinglab.core.designsystem.component.KeyButton
import app.pacinglab.core.designsystem.component.LatchChip
import app.pacinglab.core.designsystem.component.Meter
import app.pacinglab.core.designsystem.component.OutlinedKeyButton
import app.pacinglab.core.designsystem.component.PageScaffold
import app.pacinglab.core.designsystem.component.PageTopBar
import app.pacinglab.core.designsystem.component.ProgressGroove
import app.pacinglab.core.designsystem.component.RangePill
import app.pacinglab.core.designsystem.component.RestedPicker
import app.pacinglab.core.designsystem.component.ScrollableTabs
import app.pacinglab.core.designsystem.component.SectionHeading
import app.pacinglab.core.designsystem.component.SlabDialog
import app.pacinglab.core.designsystem.component.SliderGroove
import app.pacinglab.core.designsystem.component.SliderKnob
import app.pacinglab.core.designsystem.component.SubTabs
import app.pacinglab.core.designsystem.component.ThemedCard
import app.pacinglab.core.designsystem.component.ToggleSwitch
import app.pacinglab.core.designsystem.component.TonalKeyButton
import app.pacinglab.core.designsystem.component.WellTextField
import app.pacinglab.core.designsystem.icon.PacingLabIcons
import app.pacinglab.core.model.RangeStanding
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A page with every part a design theme draws, in each theme's first colour, light and dark: its page, bars, cards,
 * controls and type. The app's own screens are recorded in the default theme only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w384dp-h1820dp-xxhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class DesignThemesScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun swiss() = gallery(ThemePalette.SWISS_RED, dark = false)

    @Test
    fun swissDark() = gallery(ThemePalette.SWISS_RED, dark = true)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun swissDialog() = dialog(ThemePalette.SWISS_RED, dark = false)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun swissDialogDark() = dialog(ThemePalette.SWISS_RED, dark = true)

    @Test
    fun brutal() = gallery(ThemePalette.BRUTAL_LEMON, dark = false)

    @Test
    fun brutalDark() = gallery(ThemePalette.BRUTAL_LEMON, dark = true)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun brutalDialog() = dialog(ThemePalette.BRUTAL_LEMON, dark = false)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun brutalDialogDark() = dialog(ThemePalette.BRUTAL_LEMON, dark = true)

    @Test
    fun glass() = gallery(ThemePalette.GLASS_AURORA, dark = false)

    @Test
    fun glassDark() = gallery(ThemePalette.GLASS_AURORA, dark = true)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun glassDialog() = dialog(ThemePalette.GLASS_AURORA, dark = false)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun glassDialogDark() = dialog(ThemePalette.GLASS_AURORA, dark = true)

    @Test
    fun console() = gallery(ThemePalette.CONSOLE_AMBER, dark = false)

    @Test
    fun consoleDark() = gallery(ThemePalette.CONSOLE_AMBER, dark = true)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun consoleDialog() = dialog(ThemePalette.CONSOLE_AMBER, dark = false)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun consoleDialogDark() = dialog(ThemePalette.CONSOLE_AMBER, dark = true)

    @Test
    fun aero() = gallery(ThemePalette.AERO_SKY, dark = false)

    @Test
    fun aeroDark() = gallery(ThemePalette.AERO_SKY, dark = true)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun aeroDialog() = dialog(ThemePalette.AERO_SKY, dark = false)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun aeroDialogDark() = dialog(ThemePalette.AERO_SKY, dark = true)

    @Test
    fun riso() = gallery(ThemePalette.RISO_BLUE_PINK, dark = false)

    @Test
    fun risoDark() = gallery(ThemePalette.RISO_BLUE_PINK, dark = true)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun risoDialog() = dialog(ThemePalette.RISO_BLUE_PINK, dark = false)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun risoDialogDark() = dialog(ThemePalette.RISO_BLUE_PINK, dark = true)

    @Test
    fun instrument() = gallery(ThemePalette.INSTRUMENT_YELLOW, dark = false)

    @Test
    fun instrumentDark() = gallery(ThemePalette.INSTRUMENT_YELLOW, dark = true)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun instrumentDialog() = dialog(ThemePalette.INSTRUMENT_YELLOW, dark = false)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun instrumentDialogDark() = dialog(ThemePalette.INSTRUMENT_YELLOW, dark = true)

    @Test
    fun deco() = gallery(ThemePalette.DECO_GOLD, dark = false)

    @Test
    fun decoDark() = gallery(ThemePalette.DECO_GOLD, dark = true)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun decoDialog() = dialog(ThemePalette.DECO_GOLD, dark = false)

    @Test
    @Config(qualifiers = "w384dp-h832dp-xxhdpi")
    fun decoDialogDark() = dialog(ThemePalette.DECO_GOLD, dark = true)

    private fun gallery(palette: ThemePalette, dark: Boolean) {
        compose.setContent { PacingLabTheme(darkTheme = dark, palette = palette) { Gallery(palette) } }
        compose.onRoot().captureRoboImage()
    }

    private fun dialog(palette: ThemePalette, dark: Boolean) {
        compose.setContent {
            PacingLabTheme(darkTheme = dark, palette = palette) {
                SlabDialog(
                    onDismissRequest = {},
                    title = { Text("Heart rate") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Values count from the day you enter.")
                            WellTextField(value = "186", onValueChange = {}, label = { Text("Max HR") }, suffix = { Text("bpm") })
                            RestedPicker(rating = 4, onRate = {})
                        }
                    },
                    confirmButton = { DialogButton(onClick = {}, main = true) { Text("Save") } },
                    dismissButton = { DialogButton(onClick = {}) { Text("Cancel") } },
                )
            }
        }
        captureScreenRoboImage()
    }
}

@Composable
private fun Gallery(palette: ThemePalette, modifier: Modifier = Modifier) {
    AppFrame(showBar = true, bar = { Tabs() }, snackbarHost = {}, modifier = modifier) { frame ->
        PageScaffold(
            modifier = Modifier.padding(frame),
            topBar = {
                PageTopBar(
                    title = {
                        Column {
                            Text("Today", style = LocalLook.current.screenTitle)
                            Text(
                                "Friday 25 December",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = { IconButton(onClick = {}) { Icon(painterResource(PacingLabIcons.Settings), contentDescription = null) } },
                )
            },
        ) { padding ->
            Column(
                Modifier.padding(padding).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SubTabs(listOf("Sessions", "Load"), selected = 0, onSelect = {})
                JumpChips(listOf("Physiology", "Racing", "Records"), onJump = {})
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Hero()
                    Tiles()
                    SectionHeading("Training")
                    Controls()
                    Fields()
                    ColoursAndActions(ThemePalette.of(palette.design))
                }
                ScrollableTabs(count = 3, selected = 1, onSelect = {}) { Text(listOf("Whole session", "Run", "Interval workout")[it]) }
                // Runs on under the bar where the bar floats.
                repeat(2) { Tiles(Modifier.padding(horizontal = 16.dp)) }
            }
        }
    }
}

@Composable
private fun Tabs(modifier: Modifier = Modifier) {
    val icons = listOf(
        PacingLabIcons.TodaySelected,
        PacingLabIcons.Training,
        PacingLabIcons.Performance,
        PacingLabIcons.Body,
        PacingLabIcons.Sleep,
    )
    KeyBar(count = 5, selected = 0, onSelect = {}, modifier = modifier) { i, _ ->
        Icon(painterResource(icons[i]), contentDescription = null)
        Text(listOf("Today", "Training", "Capacity", "Body", "Sleep")[i], style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun Tiles(modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile("Sleep score", "83", RangeStanding.IN_RANGE, Modifier.weight(1f))
        Tile("Resting HR", "56", RangeStanding.ABOVE, Modifier.weight(1f))
    }
}

@Composable
private fun Hero(modifier: Modifier = Modifier) {
    DashboardCard(modifier) {
        ThemedCard(kind = CardKind.HERO, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CardHeader(title = "Readiness", info = "How ready the body is.")
                Text("84", style = MaterialTheme.typography.displayMedium.tabularNumbers())
                Meter(0.84f, StatusColors.Good)
                Text(
                    "Recent 61 ms, normal 58–62",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RestedPicker(rating = 4, onRate = {})
                EffortPicker(rating = 7, onRate = {})
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ThemedCard(kind = CardKind.TILE, modifier = Modifier.weight(1f), sidePadding = 14.dp) {
                        Text("On a card", Modifier.padding(14.dp))
                    }
                    ThemedCard(kind = CardKind.TILE, modifier = Modifier.weight(1f), sidePadding = 14.dp) {
                        Text("Beside it", Modifier.padding(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(title: String, value: String, standing: RangeStanding, modifier: Modifier = Modifier) {
    DashboardCard(modifier) {
        ThemedCard(kind = CardKind.TILE, modifier = Modifier.fillMaxWidth(), onClick = {}, sidePadding = 14.dp) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.headlineSmall.tabularNumbers())
                DataScreen {
                    Sparkline(values = listOf(4.0, 6.0, 5.0, 7.0, 6.5, 8.0, 7.0), color = chartColors().series[0], band = 4.5..7.5)
                }
                RangePill(standing)
            }
        }
    }
}

@Composable
private fun Controls(modifier: Modifier = Modifier) {
    DashboardCard(modifier) {
        ThemedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CardHeader(title = "Fitness and form", info = "Six weeks against one.")
                ChoiceRow(count = 3, selected = 1, onSelect = {}) { Text(listOf("Week", "Month", "Year")[it]) }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KeyButton(onClick = {}) { Text("Start") }
                    TonalKeyButton(onClick = {}) { Text("Connect") }
                    OutlinedKeyButton(onClick = {}) { Text("Sync now") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    ToggleSwitch(checked = true)
                    ToggleSwitch(checked = false)
                    KeyButton(onClick = {}, enabled = false) { Text("Disabled") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LatchChip(selected = true, onClick = {}, label = "Intervals", checkMark = true)
                    LatchChip(selected = false, onClick = {}, label = "Walks")
                    LatchChip(selected = false, onClick = {}, label = "Speed", enabled = false)
                }
                Box(contentAlignment = Alignment.CenterStart) {
                    SliderGroove(fraction = 0.6f, enabled = true)
                    SliderKnob(enabled = true, modifier = Modifier.padding(start = 200.dp))
                }
                ProgressGroove(Modifier.fillMaxWidth(), progress = { 0.4f })
            }
        }
    }
}

@Composable
private fun Fields(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WellTextField(value = "186", onValueChange = {}, label = { Text("Max HR") }, suffix = { Text("bpm") }, singleLine = true)
        WellTextField(value = "20", onValueChange = {}, label = { Text("Resting HR") }, isError = true, singleLine = true)
    }
}

@Composable
private fun ColoursAndActions(palettes: List<ThemePalette>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        palettes.take(2).forEachIndexed { i, palette ->
            ColourSwatch(palette.swatch, chosen = i == 0, second = palette.secondSwatch)
        }
        IconKey(onClick = {}) { Icon(painterResource(PacingLabIcons.ChevronLeft), null, Modifier.size(24.dp)) }
        IconKey(onClick = {}, enabled = false) { Icon(painterResource(PacingLabIcons.ChevronRight), null, Modifier.size(24.dp)) }
        FloatingKeyButton(
            onClick = {},
            icon = { Icon(painterResource(PacingLabIcons.Add), contentDescription = null) },
            text = { Text("Add") },
        )
    }
}
