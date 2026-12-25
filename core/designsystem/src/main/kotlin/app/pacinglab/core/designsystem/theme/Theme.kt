package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * The colours the app can wear: each belongs to a [design] theme and dresses it for light and dark. Chart, zone and
 * status colours do not change with it: they carry meaning.
 *
 * @property swatch the colour that stands for the palette in the settings.
 * @property secondSwatch the colour beside it, for a theme that is made of two.
 */
enum class ThemePalette(val design: DesignTheme, val swatch: Color, val secondSwatch: Color?, internal val look: (LookSetting) -> Look) {
    INDIGO(IndigoLight, IndigoDark),
    AMBER(AmberLight, AmberDark),
    GREEN(GreenLight, GreenDark),
    BLUE(BlueLight, BlueDark),

    SWISS_RED(DesignTheme.SWISS, Swiss.Red),
    SWISS_COBALT(DesignTheme.SWISS, Swiss.Cobalt),
    SWISS_MUNICH(DesignTheme.SWISS, Swiss.Munich),
    SWISS_INK(DesignTheme.SWISS, Swiss.Ink),

    BRUTAL_LEMON(DesignTheme.BRUTAL, Brutal.Lemon),
    BRUTAL_MINT(DesignTheme.BRUTAL, Brutal.Mint),
    BRUTAL_CORAL(DesignTheme.BRUTAL, Brutal.Coral),

    GLASS_AURORA(DesignTheme.GLASS, Glass.Aurora),
    GLASS_FJORD(DesignTheme.GLASS, Glass.Fjord),
    GLASS_DUSK(DesignTheme.GLASS, Glass.Dusk),

    CONSOLE_AMBER(DesignTheme.CONSOLE, Console.Amber),
    CONSOLE_PHOSPHOR(DesignTheme.CONSOLE, Console.Phosphor),
    CONSOLE_ICE(DesignTheme.CONSOLE, Console.Ice),

    AERO_SKY(DesignTheme.AERO, Aero.Sky),
    AERO_LAGOON(DesignTheme.AERO, Aero.Lagoon),
    AERO_SUNRISE(DesignTheme.AERO, Aero.Sunrise),

    RISO_BLUE_PINK(DesignTheme.RISO, Riso.BluePink),
    RISO_GREEN_ORANGE(DesignTheme.RISO, Riso.GreenOrange),
    RISO_PRUSSIAN_VERMILION(DesignTheme.RISO, Riso.PrussianVermilion),

    INSTRUMENT_YELLOW(DesignTheme.INSTRUMENT, Instrument.Yellow),
    INSTRUMENT_ORANGE(DesignTheme.INSTRUMENT, Instrument.Orange),
    INSTRUMENT_GREEN(DesignTheme.INSTRUMENT, Instrument.Green),

    DECO_GOLD(DesignTheme.DECO, Deco.Gold),
    DECO_EMERALD(DesignTheme.DECO, Deco.Emerald),
    DECO_SAPPHIRE(DesignTheme.DECO, Deco.Sapphire),
    ;

    /** Tactile's palettes are full Material 3 schemes generated from one seed each (see Palettes.kt). */
    constructor(light: ColorScheme, dark: ColorScheme) : this(
        DesignTheme.TACTILE,
        light.primaryContainer,
        null,
        { Tactile.of(if (it.dark) dark else light, it.dark, it.physicality) },
    )

    constructor(design: DesignTheme, dyes: Dyes) : this(
        design,
        dyes.light.accent,
        dyes.second,
        { setting ->
            when (design) {
                DesignTheme.TACTILE -> error("Tactile is made from a whole colour scheme")
                DesignTheme.SWISS -> Swiss(setting.dark, dyes)
                DesignTheme.BRUTAL -> Brutal(setting.dark, dyes)
                DesignTheme.GLASS -> Glass(setting.dark, dyes)
                DesignTheme.CONSOLE -> Console(setting.dark, dyes, setting.density)
                DesignTheme.AERO -> Aero(setting.dark, dyes)
                DesignTheme.RISO -> Riso(setting.dark, dyes, setting.density)
                DesignTheme.INSTRUMENT -> Instrument(setting.dark, dyes)
                DesignTheme.DECO -> Deco(setting.dark, dyes)
            }
        },
    )

    companion object {
        /** The colours of one design theme, in the order the settings offer them. */
        fun of(design: DesignTheme): List<ThemePalette> = entries.filter { it.design == design }

        /**
         * The colours when no one chooses any. The build can pass `-Ppacinglab.palette=SWISS_RED` or
         * `-Ppacinglab.physicality=FLAT` to the tests, which renders every screenshot in that look for comparing them.
         */
        val Default: ThemePalette =
            System.getProperty("pacinglab.palette")?.let { name -> entries.firstOrNull { it.name == name } } ?: INDIGO
    }
}

/** What a look depends on besides its palette. [density] turns the shadows behind letters into pixels. */
internal class LookSetting(val dark: Boolean, val physicality: Physicality, val density: Density)

/**
 * Root theme for every PacingLab screen, in the design theme [palette] belongs to. Follows the system light/dark
 * setting unless told otherwise.
 *
 * @param physicality how physical Tactile's controls and cards look; the other design themes have one look each.
 */
@Composable
fun PacingLabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ThemePalette = ThemePalette.Default,
    physicality: Physicality = DEFAULT_PHYSICALITY,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val look = remember(palette, darkTheme, physicality, density) { palette.look(LookSetting(darkTheme, physicality, density)) }
    MaterialTheme(colorScheme = look.colors, typography = look.typography, shapes = look.shapes) {
        CompositionLocalProvider(LocalLook provides look, content = content)
    }
}

/** Tactile's depth when no one chooses one (owner, 2026-11-30), or the one the build passes to the tests. */
private val DEFAULT_PHYSICALITY: Physicality =
    System.getProperty("pacinglab.physicality")?.let { name -> Physicality.entries.firstOrNull { it.name == name } }
        ?: Physicality.CARDS
