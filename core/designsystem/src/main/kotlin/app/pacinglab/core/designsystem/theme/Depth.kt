package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.InnerShadowPainter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/**
 * How physical the app looks. Everything physical is lit from the top left: what can be pressed stands up from
 * what it sits on, what is chosen stays pressed in, and a track that something slides in is pressed into the
 * surface. Charts, figures, pills and text always stay flat, so that nothing that carries a value changes.
 */
enum class Physicality {
    /** Material's flat look. */
    FLAT,

    /** Navigation and controls are physical: the bottom keys, switches between views, ratings, buttons and toggles. */
    CONTROLS,

    /** The controls, and the cards of the dashboards stand up from a page one step deeper. */
    CARDS,
}

/**
 * The colours of the physical look, worked out from the palette so that every palette and both themes get the
 * same light. The dark shadow takes the page's own hue (a grey shadow looks dirty on a tinted page); in the dark
 * theme the light shadow is faint and a thin rim of light along the top left edge carries most of the shape.
 *
 * @property groove the floor of a track pressed into a surface.
 * @property trough the floor of a switch's or a slider's track: darker than [groove], so that an empty track and a
 *   switch that is off still show clearly against a card, where a white knob would otherwise melt into it.
 * @property key the face of a key or of the thumb in a track.
 * @property knobOff the knob of a switch that is off: in the dark theme a dark knob in a dark trough is hard to see,
 *   so it takes the outline colour there, as Material's own switch does.
 * @property bar the bottom bar and its keys.
 * @property card the face of a dashboard card when cards are physical.
 * @property lit how much of the palette's colour lights a key held down: less in the dark theme, where a light
 *   accent would make the key brighter than the keys standing up, and so read as raised.
 * @property dialogKey the face of a key on a dialog, which is lighter than a card: one step lighter again.
 * @property well the floor of a text field pressed into the surface: a step darker than a dialog or a card in the light
 *   theme, the darkest surface in the dark one.
 */
@Immutable
class Depth internal constructor(
    val physicality: Physicality,
    val shadowDark: Color,
    val shadowLight: Color,
    val rim: Color,
    val groove: Color,
    val trough: Color,
    val key: Color,
    val knobOff: Color,
    val bar: Color,
    val card: Color,
    val lit: Float,
    val dialogKey: Color,
    val well: Color,
) {
    /** Whether controls are physical. */
    val controls: Boolean get() = physicality != Physicality.FLAT

    /** Whether dashboard cards stand up. */
    val cards: Boolean get() = physicality == Physicality.CARDS

    /** The same light for what sits on a dialog: its keys take [dialogKey]. */
    fun onDialog(): Depth =
        Depth(physicality, shadowDark, shadowLight, rim, groove, trough, dialogKey, knobOff, bar, card, lit, dialogKey, well)

    internal companion object {
        val Flat = Depth(
            Physicality.FLAT,
            Color.Transparent,
            Color.Transparent,
            Color.Transparent,
            Color.Unspecified,
            Color.Unspecified,
            Color.Unspecified,
            Color.Unspecified,
            Color.Unspecified,
            Color.Unspecified,
            0f,
            Color.Unspecified,
            Color.Unspecified,
        )

        fun of(scheme: ColorScheme, dark: Boolean, physicality: Physicality): Depth = when {
            physicality == Physicality.FLAT -> Flat

            dark -> Depth(
                physicality = physicality,
                shadowDark = Color.Black.copy(alpha = 0.62f),
                shadowLight = scheme.onSurface.copy(alpha = 0.07f),
                rim = scheme.onSurface.copy(alpha = 0.13f),
                groove = scheme.surfaceContainerLowest,
                trough = scheme.surfaceContainerHighest,
                key = scheme.surfaceContainerHigh,
                knobOff = scheme.outline,
                bar = scheme.surfaceContainer,
                card = scheme.surfaceContainerLow,
                lit = 0.06f,
                dialogKey = scheme.surfaceContainerHighest,
                well = scheme.surfaceContainerLowest,
            )

            else -> Depth(
                physicality = physicality,
                shadowDark = lerp(scheme.surfaceContainerHighest, scheme.onSurface, 0.38f).copy(alpha = 0.55f),
                shadowLight = Color.White.copy(alpha = 0.95f),
                rim = Color.White.copy(alpha = 0.85f),
                groove = scheme.surfaceContainerHigh,
                trough = scheme.outlineVariant,
                key = scheme.surfaceContainerLowest,
                knobOff = scheme.surfaceContainerLowest,
                bar = scheme.surfaceContainer,
                card = scheme.surfaceBright,
                lit = 0.10f,
                dialogKey = scheme.surfaceContainerLowest,
                well = scheme.surfaceContainerHighest,
            )
        }
    }
}

/** The physical look in use; flat outside [PacingLabTheme]. */
val LocalDepth = staticCompositionLocalOf { Depth.Flat }

/**
 * Lifted [height] off what it sits on: a soft dark shadow below right and a light one above left. Goes before the
 * clip and the background. Nothing is drawn under half a dp, so an animated height can settle at zero.
 */
fun Modifier.raised(shape: Shape, depth: Depth, height: Dp): Modifier = if (height < 0.5.dp || !depth.controls) {
    this
} else {
    this
        .dropShadow(shape, Shadow(radius = height * 2, color = depth.shadowDark, offset = DpOffset(height * 0.6f, height * 0.8f)))
        .dropShadow(shape, Shadow(radius = height * 2, color = depth.shadowLight, offset = DpOffset(-height * 0.6f, -height * 0.6f)))
}

/**
 * Pressed [height] into the surface: the same light, falling inside. Goes after the background. A [coloured] face
 * (an accent track, a filled button) takes only the dark inner shadow: the light one would wash it out.
 */
fun Modifier.sunken(shape: Shape, depth: Depth, height: Dp, coloured: Boolean = false): Modifier = if (height < 0.5.dp || !depth.controls) {
    this
} else {
    val dark = innerShadow(shape, Shadow(radius = height * 1.5f, color = depth.shadowDark, offset = DpOffset(height * 0.5f, height * 0.6f)))
    if (coloured) {
        dark
    } else {
        dark.innerShadow(
            shape,
            Shadow(radius = height * 1.5f, color = depth.shadowLight, offset = DpOffset(-height * 0.5f, -height * 0.5f)),
        )
    }
}

/**
 * Standing [height] up, drawn inside its own edge: light along the top left, shade along the bottom right, as on the
 * bevelled edge of a raised slab. For a surface whose shadow would have nowhere to fall, such as a dialog, whose
 * window ends at its edge. Goes after the background.
 */
fun Modifier.bevel(shape: Shape, depth: Depth, height: Dp): Modifier = if (height < 0.5.dp || !depth.controls) {
    this
} else {
    this
        .innerShadow(shape, Shadow(radius = height * 1.5f, color = depth.shadowLight, offset = DpOffset(height * 0.5f, height * 0.5f)))
        .innerShadow(shape, Shadow(radius = height * 1.5f, color = depth.shadowDark, offset = DpOffset(-height * 0.5f, -height * 0.6f)))
}

/**
 * The light of [bevel], drawn over what the element holds rather than under it: for a surface that paints its own
 * background inside the modifier it is given, such as a menu, a bottom sheet or a snackbar.
 */
fun Modifier.bevelOver(shape: Shape, depth: Depth, height: Dp): Modifier =
    if (!depth.controls) this else bevelOver(shape, depth.shadowLight, depth.shadowDark, height)

/** [bevelOver] with the light and the shade given, for a surface in other colours than the page's, such as a snackbar. */
fun Modifier.bevelOver(shape: Shape, light: Color, dark: Color, height: Dp): Modifier =
    if (height < 0.5.dp) this else this then BevelOverElement(shape, light, dark, height)

private data class BevelOverElement(val shape: Shape, val light: Color, val dark: Color, val height: Dp) :
    ModifierNodeElement<BevelOverNode>() {
    override fun create() = BevelOverNode(shape, light, dark, height)

    override fun update(node: BevelOverNode) = node.update(shape, light, dark, height)
}

private class BevelOverNode(var shape: Shape, var light: Color, var dark: Color, var height: Dp) :
    Modifier.Node(),
    DrawModifierNode {
    private var painters: List<InnerShadowPainter>? = null

    fun update(shape: Shape, light: Color, dark: Color, height: Dp) {
        this.shape = shape
        this.light = light
        this.dark = dark
        this.height = height
        painters = null
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val shadows = requireGraphicsContext().shadowContext
        val drawn = painters ?: listOf(
            shadows.createInnerShadowPainter(
                shape,
                Shadow(
                    radius = height * 1.5f,
                    color = light,
                    offset = DpOffset(
                        height * 0.5f,
                        height * 0.5f,
                    ),
                ),
            ),
            shadows.createInnerShadowPainter(
                shape,
                Shadow(
                    radius = height * 1.5f,
                    color = dark,
                    offset = DpOffset(
                        -height * 0.5f,
                        -height * 0.6f,
                    ),
                ),
            ),
        ).also { painters = it }
        drawn.forEach { with(it) { draw(size) } }
    }
}

/**
 * A well pressed into the surface, such as a text field: its floor in [Depth.well] with the light falling inside, and
 * an [edge] when it should stand out (typing, an error). Goes before what the well holds.
 */
fun Modifier.well(shape: Shape, depth: Depth, edge: Color? = null): Modifier = if (!depth.controls) {
    this
} else {
    clip(shape)
        .background(depth.well)
        .sunken(shape, depth, WELL_DEPTH)
        .then(if (edge != null) Modifier.border(WELL_EDGE, edge, shape) else Modifier)
}

/**
 * A hairline of light along the top left edge, fading out towards the bottom right: the edge of something raised
 * catching the light. It keeps a raised shape readable in the dark theme, where shadows on a dark page barely show.
 */
fun Modifier.rim(shape: Shape, depth: Depth): Modifier = if (!depth.controls) {
    this
} else {
    border(RIM_WIDTH, Brush.linearGradient(0f to depth.rim, RIM_FADE to Color.Transparent), shape)
}

private val RIM_WIDTH = 1.dp
private val WELL_DEPTH = 2.5.dp
private val WELL_EDGE = 2.dp
private const val RIM_FADE = 0.55f
