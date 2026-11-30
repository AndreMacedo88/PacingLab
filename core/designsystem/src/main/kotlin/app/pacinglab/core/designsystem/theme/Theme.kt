package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

/**
 * The accent colours the app can wear, each a full Material 3 scheme for light and dark generated from
 * one seed (see Palettes.kt). Chart, zone and status colours do not change with it: they carry meaning.
 */
enum class ThemePalette(internal val light: ColorScheme, internal val dark: ColorScheme) {
    INDIGO(IndigoLight, IndigoDark),
    AMBER(AmberLight, AmberDark),
    GREEN(GreenLight, GreenDark),
    BLUE(BlueLight, BlueDark),
}

/**
 * Root theme for every PacingLab screen. Follows the system light/dark setting unless told otherwise.
 *
 * @param physicality how physical controls and cards look (see [Physicality]). With physical cards the light
 *   page takes the palette's container tone: a card's light shadow needs something darker than white around it.
 */
@Composable
fun PacingLabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ThemePalette = ThemePalette.INDIGO,
    physicality: Physicality = DEFAULT_PHYSICALITY,
    content: @Composable () -> Unit,
) {
    val base = if (darkTheme) palette.dark else palette.light
    val scheme = remember(base, darkTheme, physicality) {
        if (physicality == Physicality.CARDS && !darkTheme) {
            base.copy(background = base.surfaceContainer, surface = base.surfaceContainer, surfaceBright = base.surface)
        } else {
            base
        }
    }
    val depth = remember(scheme, darkTheme, physicality) { Depth.of(scheme, darkTheme, physicality) }
    MaterialTheme(colorScheme = scheme, typography = PacingLabTypography) {
        CompositionLocalProvider(LocalDepth provides depth, content = content)
    }
}

/** The palette's seed colour, for showing the choice in settings. */
fun ThemePalette.swatch(): Color = light.primaryContainer

/**
 * The look when no one chooses one: physical controls and cards, the app's default (owner, 2026-11-30). The build can
 * pass `-Ppacinglab.physicality=FLAT` or `CONTROLS` to the tests, which renders every screenshot in that look for
 * comparing them.
 */
private val DEFAULT_PHYSICALITY: Physicality =
    System.getProperty("pacinglab.physicality")?.let { name -> Physicality.entries.firstOrNull { it.name == name } }
        ?: Physicality.CARDS
