package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/**
 * The app's own look: one light from the top left. What can be pressed stands up, what is chosen stays pressed in, and
 * a track that something slides in is cut into the surface ([Depth]). It can also be flat, with Material's components
 * as they are, or physical in its controls only ([Physicality]).
 */
internal class Tactile private constructor(dark: Boolean, colors: ColorScheme, private val depth: Depth) :
    Look(dark, colors, PacingLabTypography) {
    override val controls get() = depth.controls

    override val drawsPage get() = false

    override fun tabStrip() = Modifier.background(colors.surface)

    // Cards are Material's; a dashboard's wrapper lifts them off the page.

    /**
     * The hero sits on a container tinted with the palette's primary colour, so that the eye lands there first; every
     * other card is plain.
     */
    override fun cardFill(kind: CardKind): Color = when (kind) {
        CardKind.PLAIN -> face
        CardKind.HERO -> colors.primary.copy(alpha = HERO_TINT).compositeOver(face)
        CardKind.TILE -> colors.surfaceContainerLow
        CardKind.NOTICE -> colors.secondaryContainer
        CardKind.LIFTED -> colors.surfaceContainerHighest
    }

    private val face: Color get() = if (depth.cards) depth.card else colors.surfaceContainerLow

    /**
     * The thin outline of the hero; none when cards stand up: their lit edge and shadow draw the outline then, and a
     * second one would look like a frame.
     */
    override fun cardBorder(kind: CardKind): BorderStroke? =
        if (kind == CardKind.HERO && !depth.cards) BorderStroke(1.dp, colors.primary.copy(alpha = HERO_BORDER_ALPHA)) else null

    override val standingCards get() = depth.cards

    /** The shadow under the card and, over the card itself, its edge catching the light at the top left. */
    override fun standing() = Modifier.raised(RoundedCornerShape(cardCorner), depth, CARD_HEIGHT).drawWithContent {
        drawContent()
        drawRoundRect(
            Brush.linearGradient(0f to depth.rim, 0.5f to Color.Transparent),
            cornerRadius = CornerRadius(cardCorner.toPx()),
            style = Stroke(EDGE.toPx()),
        )
    }

    override fun lifted(shape: Shape, height: Dp) = Modifier.raised(shape, depth, height)

    // Keys.

    override fun keyFace(key: KeyState): Color = when (key.role) {
        KeyRole.ANSWER -> if (key.chosen) colors.secondaryContainer else depth.key

        KeyRole.TAB, KeyRole.PART, KeyRole.PLACE -> if (key.chosen) latched(depth.bar) else depth.bar

        KeyRole.FILLED -> if (key.enabled) colors.primary else unusable

        KeyRole.TONAL -> if (key.enabled) colors.secondaryContainer else unusable

        KeyRole.PLAIN, KeyRole.STEP -> if (key.enabled) depth.key else unusable

        KeyRole.CHIP -> when {
            !key.enabled -> unusable
            key.chosen -> colors.secondaryContainer
            else -> depth.key
        }

        KeyRole.JUMP -> depth.key

        KeyRole.FOLD -> if (key.chosen) latched(depth.key) else depth.key

        KeyRole.FLOATING -> colors.primaryContainer
    }

    private val unusable: Color get() = colors.onSurface.copy(alpha = DISABLED_FACE)

    /**
     * The face of a key held down: lower, so in the shade, and lit faintly in the palette's colour like a key with a
     * lamp behind it. In the dark theme the shade is what tells it from the keys standing up, which catch the light.
     */
    private fun latched(face: Color): Color = lerp(lerp(face, depth.groove, SHADE), colors.primary, depth.lit)

    override fun keyInk(key: KeyState): Color = when {
        !key.enabled -> colors.onSurface.copy(alpha = DISABLED_INK)

        else -> when (key.role) {
            KeyRole.ANSWER -> if (key.chosen) colors.onSecondaryContainer else colors.onSurface
            KeyRole.TAB, KeyRole.PART, KeyRole.PLACE -> if (key.chosen) colors.primary else colors.onSurfaceVariant
            KeyRole.FILLED -> colors.onPrimary
            KeyRole.TONAL -> colors.onSecondaryContainer
            KeyRole.PLAIN, KeyRole.FOLD -> colors.primary
            KeyRole.CHIP -> if (key.chosen) colors.onSecondaryContainer else colors.onSurfaceVariant
            KeyRole.JUMP, KeyRole.STEP -> colors.onSurfaceVariant
            KeyRole.FLOATING -> colors.onPrimaryContainer
        }
    }

    override fun partDetailInk(chosen: Boolean): Color = colors.onSurfaceVariant

    override fun keyWeight(key: KeyState): FontWeight = when {
        !key.chosen -> FontWeight.Medium
        key.role == KeyRole.ANSWER -> FontWeight.Bold
        else -> FontWeight.SemiBold
    }

    /** Up, a key casts the two shadows and catches the light on its edge; down, the shadows fall inside it. */
    override fun key(key: KeyState, face: Color, down: Float): Modifier {
        val shape = keyShape(key.role)
        val travel = travel(key.role)
        return Modifier
            .raised(shape, depth, travel * (1 - down))
            .clip(shape)
            .then(if (key.role in CONVEX_KEYS && !key.down) Modifier.background(convex(face)) else Modifier.background(face))
            .sunken(shape, depth, travel * PRESSED * down, coloured = coloured(key))
            .then(if (key.down) Modifier else Modifier.rim(shape, depth))
    }

    /** A filled key is slightly convex: a touch lighter at the top, as if the light caught its curve. */
    private fun convex(face: Color) = Brush.verticalGradient(listOf(lerp(face, Color.White, CONVEX), face))

    private fun coloured(key: KeyState): Boolean = when (key.role) {
        KeyRole.ANSWER -> key.chosen
        KeyRole.CHIP -> key.chosen && key.enabled
        KeyRole.FILLED, KeyRole.TONAL, KeyRole.FLOATING -> true
        else -> false
    }

    private fun keyShape(role: KeyRole): Shape = when (role) {
        KeyRole.ANSWER, KeyRole.TAB, KeyRole.PART, KeyRole.FOLD -> KEY_SHAPE
        KeyRole.PLACE, KeyRole.FLOATING -> LARGE_KEY_SHAPE
        KeyRole.FILLED, KeyRole.TONAL, KeyRole.PLAIN, KeyRole.STEP -> CircleShape
        KeyRole.CHIP, KeyRole.JUMP -> CHIP_SHAPE
    }

    private fun travel(role: KeyRole): Dp = when (role) {
        KeyRole.PLACE -> 4.dp
        KeyRole.STEP -> 2.5.dp
        KeyRole.FLOATING -> 6.dp
        else -> 3.dp
    }

    /** The bar stands up from the page: its shadow falls up onto the content above it. */
    override fun bar() = Modifier
        .dropShadow(RectangleShape, Shadow(radius = 14.dp, color = depth.shadowDark.copy(alpha = 0.3f), offset = DpOffset(0.dp, -3.dp)))
        .background(depth.bar)

    // Grooves and what slides in them.

    override fun choiceTrack() = Modifier.clip(CircleShape).background(depth.groove).sunken(CircleShape, depth, 3.dp)

    override fun choiceThumb() = knob(depth.key, 2.5.dp)

    override val choiceInset get() = 4.dp

    override fun choiceInk(chosen: Boolean) = if (chosen) colors.primary else colors.onSurfaceVariant

    override fun choiceWeight(chosen: Boolean) = if (chosen) FontWeight.SemiBold else FontWeight.Medium

    override fun switchTrackColor(on: Boolean) = if (on) colors.primary else depth.trough

    override fun switchKnobColor(on: Boolean) = if (on) depth.key else depth.knobOff

    override fun switchTrack(color: Color, on: Boolean) =
        Modifier.clip(CircleShape).background(color).sunken(CircleShape, depth, 2.5.dp, coloured = on)

    override fun switchKnob(color: Color, on: Boolean) = knob(color, 2.5.dp)

    override fun sliderTrack() = Modifier.clip(CircleShape).background(depth.trough).sunken(CircleShape, depth, 2.dp)

    override fun sliderFill(enabled: Boolean) = Modifier
        .clip(CircleShape)
        .background(if (enabled) colors.primary else colors.onSurface.copy(alpha = DISABLED_INK))
        .sunken(CircleShape, depth, 2.dp, coloured = true)

    override fun sliderKnob(enabled: Boolean) = knob(if (enabled) depth.key else depth.groove, if (enabled) 3.dp else 0.dp)

    private fun knob(face: Color, height: Dp) =
        Modifier.raised(CircleShape, depth, height).clip(CircleShape).background(face).rim(CircleShape, depth)

    override fun progressTrack() = Modifier.clip(CircleShape).background(depth.trough)

    /** The shade of the groove's edge falls over the fill too, so that it lies in the groove. */
    override fun progressOver() = Modifier.sunken(CircleShape, depth, 2.dp, coloured = true)

    override fun field(shape: Shape, edge: Color?) = Modifier.well(shape, depth, edge)

    // Slabs: a dialog's window ends at its edge, so its height shows as a bevel inside the edge.

    override fun onDialog(): Look = Tactile(dark, colors, depth.onDialog())

    override fun dialogEdge(shape: Shape) = Modifier.bevel(shape, depth, SLAB_HEIGHT).rim(shape, depth)

    override fun menuEdge(shape: Shape) = Modifier.bevelOver(shape, depth, 4.dp).rim(shape, depth)

    override fun sheetEdge(shape: Shape) = Modifier.bevelOver(shape, depth, SLAB_HEIGHT).rim(shape, depth)

    override fun sheetHandle() = Modifier.clip(CircleShape).background(depth.trough).sunken(CircleShape, depth, 1.5.dp)

    /** A snackbar's colours are the inverse of the page's, so its edge takes a light and a shade of its own. */
    override fun snackbar(shape: Shape) = Modifier.raised(shape, depth, SLAB_HEIGHT).bevelOver(shape, SNACKBAR_LIGHT, SNACKBAR_SHADE, 3.dp)

    override fun pill(color: Color) = Modifier.background(color.copy(alpha = PILL_TINT), RoundedCornerShape(50))

    override fun chosenDay(shape: Shape) = Modifier.well(shape, depth)

    /** A round key in the colour: standing up, or pressed in when chosen. */
    override fun swatch(color: Color, chosen: Boolean) = if (depth.controls) {
        Modifier
            .raised(CircleShape, depth, if (chosen) 0.dp else SWATCH_HEIGHT)
            .clip(CircleShape)
            .background(color)
            .sunken(CircleShape, depth, if (chosen) SWATCH_HEIGHT else 0.dp, coloured = true)
            .then(if (chosen) Modifier else Modifier.rim(CircleShape, depth))
    } else {
        Modifier.background(color, CircleShape)
    }

    companion object {
        /**
         * With physical cards the light page takes the palette's container tone: a card's light shadow needs something
         * darker than white around it.
         */
        fun of(palette: ColorScheme, dark: Boolean, physicality: Physicality): Tactile {
            val colors = if (physicality == Physicality.CARDS && !dark) {
                palette.copy(background = palette.surfaceContainer, surface = palette.surfaceContainer, surfaceBright = palette.surface)
            } else {
                palette
            }
            return Tactile(dark, colors, Depth.of(colors, dark, physicality))
        }

        private val KEY_SHAPE = RoundedCornerShape(12.dp)
        private val LARGE_KEY_SHAPE = RoundedCornerShape(16.dp)
        private val CHIP_SHAPE = RoundedCornerShape(8.dp)
        private val CONVEX_KEYS = setOf(KeyRole.FILLED, KeyRole.TONAL, KeyRole.FLOATING)
        private val CARD_HEIGHT = 4.dp
        private val EDGE = 1.dp
        private val SLAB_HEIGHT = 6.dp
        private val SWATCH_HEIGHT = 3.dp
        private val SNACKBAR_LIGHT = Color.White.copy(alpha = 0.28f)
        private val SNACKBAR_SHADE = Color.Black.copy(alpha = 0.35f)

        /** How far the shadows of a pressed key reach into it, as a share of its travel. */
        private const val PRESSED = 0.85f
        private const val SHADE = 0.55f
        private const val CONVEX = 0.14f
        private const val HERO_TINT = 0.12f
        private const val HERO_BORDER_ALPHA = 0.32f
        private const val PILL_TINT = 0.22f
        private const val DISABLED_FACE = 0.12f
        private const val DISABLED_INK = 0.38f
    }
}
