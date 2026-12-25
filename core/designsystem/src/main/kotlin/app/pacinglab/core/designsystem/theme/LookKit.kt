package app.pacinglab.core.designsystem.theme

import androidx.annotation.FontRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.pacinglab.core.designsystem.R

// What the drawn looks share: their colour roles, type and a few ways to draw a surface.

/**
 * One colour of a design theme, in light or dark: the [accent] fills, [onAccent] is written on it, and [tones] are
 * further colours that the theme gives a meaning of its own (a second ink, the colours of its page).
 */
internal class Dye(val accent: Color, val onAccent: Color, val tones: List<Color> = emptyList())

/** A colour of a design theme for [light] and [dark]. [second] stands beside its accent in the settings. */
internal class Dyes(val light: Dye, val dark: Dye, val second: Color? = null) {
    fun of(dark: Boolean): Dye = if (dark) this.dark else light
}

/**
 * Material's colour roles from the few colours a look is made of.
 *
 * @param card the solid colour nearest to its cards: charts ring their dots in it.
 * @param slab dialogs, menus and the search.
 * @param accentInk the accent as a colour of words and thin lines, which has to be readable on a card.
 * @param chosen the fill of small chosen things, and [onChosen] what is written on it.
 * @param track the unfilled part of bars.
 * @param line dividers and quiet outlines.
 * @param inverseAccent the accent on the inverse surface of a snackbar.
 */
internal fun lookColors(
    dark: Boolean,
    page: Color,
    card: Color,
    slab: Color,
    ink: Color,
    muted: Color,
    accentInk: Color,
    onAccentInk: Color,
    dye: Dye,
    chosen: Color,
    onChosen: Color,
    track: Color,
    line: Color,
    inverseAccent: Color,
): ColorScheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = accentInk,
    onPrimary = onAccentInk,
    primaryContainer = dye.accent,
    onPrimaryContainer = dye.onAccent,
    secondary = accentInk,
    onSecondary = onAccentInk,
    secondaryContainer = chosen,
    onSecondaryContainer = onChosen,
    // Notes that ask for attention, such as missing access.
    tertiary = if (dark) Color(0xFFFFB870) else Color(0xFF7A4100),
    onTertiary = if (dark) Color(0xFF3A1E00) else Color.White,
    error = if (dark) Color(0xFFFFB4AB) else Color(0xFFA8101A),
    onError = if (dark) Color(0xFF690005) else Color.White,
    background = page,
    onBackground = ink,
    surface = card,
    onSurface = ink,
    surfaceVariant = track,
    onSurfaceVariant = muted,
    outline = muted,
    outlineVariant = line,
    inverseSurface = ink,
    inverseOnSurface = card,
    inversePrimary = inverseAccent,
    surfaceDim = track,
    surfaceBright = card,
    surfaceContainerLowest = card,
    surfaceContainerLow = card,
    surfaceContainer = slab,
    surfaceContainerHigh = slab,
    surfaceContainerHighest = lerp(card, track, 0.5f),
    surfaceTint = accentInk,
)

/** The weights of a font that carries them all in one file. */
private fun variable(@FontRes file: Int, vararg weights: Int): FontFamily = FontFamily(
    weights.map { Font(file, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) },
)

/** The typefaces the design themes bring along, trimmed by tools/theme_fonts.py; all under the SIL Open Font License. */
internal object Faces {
    val InterTight = variable(R.font.inter_tight, 400, 500, 600, 700, 800)
    val Archivo = variable(R.font.archivo, 400, 500, 600, 700, 800, 900)
    val Figtree = variable(R.font.figtree, 300, 400, 500, 600, 700)
    val MPlusCode = variable(R.font.m_plus_1_code, 400, 500, 600, 700)
    val Bitter = variable(R.font.bitter, 600, 700, 800)
    val IstokWeb = FontFamily(Font(R.font.aero_sans_regular, FontWeight.Normal), Font(R.font.aero_sans_bold, FontWeight.Bold))
    val Barlow = FontFamily(
        Font(R.font.barlow_regular, FontWeight.Normal),
        Font(R.font.barlow_medium, FontWeight.Medium),
        Font(R.font.barlow_semibold, FontWeight.SemiBold),
        Font(R.font.barlow_bold, FontWeight.Bold),
    )
    val Jost = variable(R.font.jost, 300, 400, 500, 600, 700)

    /** One weight, and digits of unequal widths: for titles, never for numbers. */
    val Limelight = FontFamily(Font(R.font.deco_display, FontWeight.Normal))
}

/**
 * Material's type scale in [body], with its figures, headlines and titles in [head]. Sizes and line heights stay, so
 * that a screen keeps its layout; [scale] makes up for a typeface that runs wide. Digits always have equal widths:
 * numbers sit in columns and change in place.
 */
internal fun lookTypography(
    body: FontFamily,
    head: FontFamily = body,
    scale: Float = 1f,
    heads: (TextStyle) -> TextStyle = { it },
    titles: (TextStyle) -> TextStyle = { it },
    bodies: (TextStyle) -> TextStyle = { it },
    labels: (TextStyle) -> TextStyle = { it },
): Typography {
    val base = Typography()
    fun TextStyle.inFace(face: FontFamily) =
        copy(fontFamily = face, fontSize = fontSize * scale, letterSpacing = letterSpacing * scale).tabularNumbers()
    return Typography(
        displayLarge = heads(base.displayLarge.inFace(head)),
        displayMedium = heads(base.displayMedium.inFace(head)),
        displaySmall = heads(base.displaySmall.inFace(head)),
        headlineLarge = heads(base.headlineLarge.inFace(head)),
        headlineMedium = heads(base.headlineMedium.inFace(head)),
        headlineSmall = heads(base.headlineSmall.inFace(head)),
        titleLarge = titles(base.titleLarge.inFace(head)),
        titleMedium = titles(base.titleMedium.inFace(body)),
        titleSmall = titles(base.titleSmall.inFace(body)),
        bodyLarge = bodies(base.bodyLarge.inFace(body)),
        bodyMedium = bodies(base.bodyMedium.inFace(body)),
        bodySmall = bodies(base.bodySmall.inFace(body)),
        labelLarge = labels(base.labelLarge.inFace(body)),
        labelMedium = labels(base.labelMedium.inFace(body)),
        labelSmall = labels(base.labelSmall.inFace(body)),
    )
}

private val SquareCorners = RoundedCornerShape(0.dp)

/** Material's shapes for a look without a round corner. */
internal val SquareShapes = Shapes(
    extraSmall = SquareCorners,
    small = SquareCorners,
    medium = SquareCorners,
    large = SquareCorners,
    extraLarge = SquareCorners,
)

/** How strongly something shows that cannot be used now. */
internal const val DISABLED = 0.38f

/** The shape filled with [color] behind the content and shifted by [offset]: a hard shadow, or a second ink. */
internal fun Modifier.shifted(shape: Shape, color: Color, offset: DpOffset): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    onDrawBehind { translate(offset.x.toPx(), offset.y.toPx()) { drawOutline(outline, color) } }
}

/** A bar's fill up to [fraction] (0 to 1) of its width. */
internal fun Modifier.filledTo(fraction: Float, color: Color): Modifier = drawWithCache {
    val end = size.copy(width = size.width * fraction.coerceIn(0f, 1f))
    onDrawBehind { drawRect(color, size = end) }
}

/** Blocks of [block] with gaps of [gap] between them, up to [fraction] of the width, as a terminal draws a bar. */
internal fun Modifier.blocks(fraction: Float, color: Color, block: Dp, gap: Dp): Modifier = drawWithCache {
    val step = (block + gap).toPx()
    val end = size.width * fraction.coerceIn(0f, 1f)
    onDrawBehind {
        var x = 0f
        while (x < end) {
            drawRect(color, topLeft = Offset(x, 0f), size = size.copy(width = minOf(block.toPx(), end - x)))
            x += step
        }
    }
}

/** A strong fill while a finger holds it: further from what is written on it, so that the words stay readable. */
internal fun Color.pressed(onIt: Color): Color = lerp(this, if (onIt.luminance() > 0.5f) Color.Black else Color.White, 0.16f)
