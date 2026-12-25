package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Panes of frosted glass over a soft field of colour, their edges catching the light at two corners. The panes are
 * frosted enough for charts and small text to read as they do on paper; only the bar at the bottom blurs what passes
 * under it.
 *
 * @property solid it draws on a dialog, which is one solid pane: keys on it need a tint, not more white.
 */
internal class Glass(dark: Boolean, private val dyes: Dyes, private val solid: Boolean = false) : Look(dark, colors(dark, dyes), Type) {
    private val dye = dyes.of(dark)
    private val ink = colors.onSurface
    private val pane = if (dark) Color(0xC215141F) else Color(0xC4FFFFFF)
    private val key = when {
        solid -> dye.accent.copy(alpha = 0.10f).compositeOver(colors.surfaceContainerHigh)
        dark -> Color(0x1FFFFFFF)
        else -> Color(0xA8FFFFFF)
    }
    private val groove = if (dark) Color(0x50000000) else ink.copy(alpha = 0.07f)
    private val edge = when {
        solid -> dye.accent.copy(alpha = 0.45f)
        dark -> Color(0x52FFFFFF)
        else -> Color.White
    }

    /** The light running round a pane: bright at the top left and the bottom right. */
    private val light = Brush.linearGradient(
        0f to edge,
        0.38f to edge.copy(alpha = edge.alpha * 0.15f),
        0.66f to edge.copy(alpha = edge.alpha * 0.15f),
        1f to edge,
    )

    override fun page() = Modifier.background(colors.background).drawWithCache {
        val (first, second, third) = dye.tones
        fun glow(color: Color, x: Float, y: Float, radius: Dp) =
            Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), Offset(size.width * x, size.height * y), radius.toPx())
        val glows = listOf(
            glow(first, 0f, 0.04f, 300.dp),
            glow(second, 1f, 0.32f, 310.dp),
            glow(third, 0f, 0.68f, 320.dp),
            glow(first, 1f, 1f, 300.dp),
        )
        onDrawBehind { glows.forEach { drawRect(it) } }
    }

    override fun sheet() = Modifier.background(pane, SHEET).border(1.dp, light, SHEET)

    override val groupTitle get() = Group

    override fun card(place: CardPlace): Modifier {
        val shape = if (place.nested) INNER else CARD
        val fill = when {
            place.nested -> key
            place.kind == CardKind.HERO -> dye.accent.copy(alpha = HERO_TINT).compositeOver(pane)
            place.kind == CardKind.NOTICE -> colors.secondaryContainer
            place.kind == CardKind.LIFTED -> colors.surfaceContainerHigh
            else -> pane
        }
        return Modifier.background(fill, shape).border(1.dp, light, shape)
    }

    override val cardCorner get() = 22.dp

    override fun keyFace(key: KeyState): Color {
        val face = when (key.role) {
            KeyRole.ANSWER, KeyRole.CHIP -> if (key.chosen) dye.accent else this.key
            KeyRole.TAB, KeyRole.PART, KeyRole.FOLD -> if (key.chosen) tint else this.key
            KeyRole.PLACE -> if (key.chosen) tint else Color.Transparent
            KeyRole.FILLED, KeyRole.FLOATING -> dye.accent
            KeyRole.TONAL -> tint
            KeyRole.PLAIN, KeyRole.JUMP, KeyRole.STEP -> this.key
        }
        return when {
            !key.enabled -> ink.copy(alpha = 0.08f)
            !key.pressed || key.chosen -> face
            face == dye.accent -> face.pressed(dye.onAccent)
            else -> dye.accent.copy(alpha = 0.18f).compositeOver(face)
        }
    }

    /** On a dialog nothing may show through a key: one floats over the scrolling text. */
    private val tint = dye.accent.copy(alpha = TINT).let { if (solid) it.compositeOver(colors.surfaceContainerHigh) else it }

    private fun quiet(key: KeyState) = if (key.pressed) ink else colors.onSurfaceVariant

    override fun keyInk(key: KeyState): Color = when {
        !key.enabled -> ink.copy(alpha = DISABLED)

        else -> when (key.role) {
            KeyRole.ANSWER -> if (key.chosen) dye.onAccent else ink
            KeyRole.CHIP -> if (key.chosen) dye.onAccent else quiet(key)
            KeyRole.TAB, KeyRole.PART, KeyRole.PLACE -> if (key.chosen) strong else quiet(key)
            KeyRole.FILLED, KeyRole.FLOATING -> dye.onAccent
            KeyRole.TONAL -> strong
            KeyRole.PLAIN, KeyRole.FOLD -> colors.primary
            KeyRole.JUMP, KeyRole.STEP -> quiet(key)
        }
    }

    /** The accent as words on its own tint. */
    private val strong = lerp(dye.accent, ink, 0.25f)

    override fun key(key: KeyState, face: Color, down: Float): Modifier {
        val shape = shape(key.role)
        val glass = Modifier.background(face, shape)
        return when {
            key.role == KeyRole.PLACE && !key.chosen -> glass

            key.role == KeyRole.FLOATING ->
                Modifier.dropShadow(
                    shape,
                    Shadow(radius = 14.dp, color = Color.Black.copy(alpha = 0.22f), offset = DpOffset(0.dp, 5.dp)),
                ).then(glass)

            // On a white pane a white key would be lost without a line around it.
            !dark && !solid && face == this.key -> glass.border(1.dp, ink.copy(alpha = 0.16f), shape)

            else -> glass.border(1.dp, light, shape)
        }
    }

    private fun shape(role: KeyRole): Shape = when (role) {
        KeyRole.PLACE -> RoundedCornerShape(26.dp)
        KeyRole.FLOATING -> RoundedCornerShape(28.dp)
        else -> CircleShape
    }

    override fun bar() = Modifier
        .background(if (dark) Color(0xB015141F) else Color(0xB0FFFFFF), BAR)
        // Over white cards the light edge alone would not part the bar from them.
        .border(1.dp, if (dark) light else SolidColor(ink.copy(alpha = 0.14f)), BAR)
    override val barMargin get() = 12.dp
    override val barShape get() = BAR
    override val barHeight get() = 68.dp
    override val barKeyHeight get() = 56.dp
    override val barKeyGap get() = 4.dp

    override fun choiceTrack() = Modifier.background(groove, CircleShape)
    override fun choiceThumb() = Modifier.pearl(if (dark) Color(0xFF45435A) else Color.White)
    override val choiceInset get() = 4.dp
    override fun choiceInk(chosen: Boolean) = if (chosen) strong else colors.onSurfaceVariant
    override fun choiceWeight(chosen: Boolean) = if (chosen) FontWeight.SemiBold else FontWeight.Medium

    override fun switchTrackColor(on: Boolean) = if (on) dye.accent else ink.copy(alpha = 0.22f)
    override fun switchKnobColor(on: Boolean) = if (on && dark) dye.onAccent else Color.White
    override fun switchTrack(color: Color, on: Boolean) = Modifier.background(color, CircleShape)
    override fun switchKnob(color: Color, on: Boolean) = Modifier.pearl(color)

    override fun sliderTrack() = Modifier.background(ink.copy(alpha = 0.14f), CircleShape)
    override fun sliderFill(enabled: Boolean) = Modifier.background(if (enabled) dye.accent else ink.copy(alpha = DISABLED), CircleShape)
    override fun sliderKnob(enabled: Boolean) = Modifier.pearl(if (enabled) Color.White else colors.surfaceVariant)

    /** A solid bead with a soft shadow, for what slides. */
    private fun Modifier.pearl(color: Color) =
        dropShadow(CircleShape, Shadow(radius = 6.dp, color = Color.Black.copy(alpha = 0.22f), offset = DpOffset(0.dp, 2.dp)))
            .background(color, CircleShape)

    override fun progressTrack() = Modifier.clip(CircleShape).background(ink.copy(alpha = 0.14f))
    override val meterHeight get() = 6.dp
    override fun meter(fraction: Float, color: Color) =
        Modifier.clip(CircleShape).background(colors.surfaceVariant).filledTo(fraction, color)

    override fun field(shape: Shape, edge: Color?) = Modifier
        .background(if (dark) ink.copy(alpha = 0.08f) else Color.White.copy(alpha = if (solid) 1f else key.alpha), FIELD)
        .border(if (edge != null) 2.dp else 1.dp, if (edge != null) SolidColor(edge) else light, FIELD)

    override fun onDialog(): Look = Glass(dark, dyes, solid = true)
    override fun dialogEdge(shape: Shape) = rim(shape)
    override fun menuEdge(shape: Shape) = rim(shape)
    override fun sheetEdge(shape: Shape) = rim(shape)
    private fun rim(shape: Shape) = Modifier.border(1.dp, light, shape)
    override fun sheetHandle() = Modifier.background(ink.copy(alpha = 0.3f), CircleShape)
    override fun snackbar(shape: Shape) =
        Modifier.dropShadow(shape, Shadow(radius = 14.dp, color = Color.Black.copy(alpha = 0.25f), offset = DpOffset(0.dp, 4.dp)))

    override fun lifted(shape: Shape, height: Dp) = Modifier.dropShadow(
        CARD,
        Shadow(
            radius = height * 2,
            color = Color.Black.copy(
                alpha = if (height >
                    0.dp
                ) {
                    0.25f
                } else {
                    0f
                },
            ),
            offset = DpOffset(0.dp, height / 2),
        ),
    )

    override fun pill(color: Color) = Modifier.background(color.copy(alpha = 0.20f), CircleShape)
    override fun chosenDay(shape: Shape) = Modifier.background(tint, shape)
    override fun swatch(color: Color, chosen: Boolean) = Modifier.background(color, CircleShape).border(1.dp, light, CircleShape)

    companion object {
        val Aurora = dyes(
            Dye(Color(0xFF4A35C8), Color.White, listOf(Color(0xFFC9B8FF), Color(0xFFA9D4FF), Color(0xFFFFC9DE))),
            Dye(Color(0xFFC5BCFF), Color(0xFF1B1050), listOf(Color(0xFF43359C), Color(0xFF175179), Color(0xFF6A2C57))),
        )
        val Fjord = dyes(
            Dye(Color(0xFF00607C), Color.White, listOf(Color(0xFFA8E3EA), Color(0xFFB4D0FF), Color(0xFFC4F0D4))),
            Dye(Color(0xFF8FDCEE), Color(0xFF00303D), listOf(Color(0xFF0F5563), Color(0xFF22437E), Color(0xFF1C5A45))),
        )
        val Dusk = dyes(
            Dye(Color(0xFFA03A1E), Color.White, listOf(Color(0xFFFFCFAE), Color(0xFFFFBCCB), Color(0xFFD8C4FF))),
            Dye(Color(0xFFFFB59C), Color(0xFF4B1200), listOf(Color(0xFF7A3A1C), Color(0xFF6C2746), Color(0xFF3F3175))),
        )

        private fun dyes(light: Dye, dark: Dye) = Dyes(light, dark, second = light.tones[1])

        private fun colors(dark: Boolean, dyes: Dyes): ColorScheme {
            val dye = dyes.of(dark)
            val ink = if (dark) Color(0xFFEFEDF7) else Color(0xFF17161F)
            val card = if (dark) Color(0xFF1B1A26) else Color(0xFFFBFAFE)
            return lookColors(
                dark = dark,
                page = if (dark) Color(0xFF0D0C14) else Color(0xFFF4F2FA),
                card = card,
                slab = if (dark) Color(0xFF23222F) else Color(0xFFF8F6FD),
                ink = ink,
                muted = if (dark) Color(0xFFC0BDCF) else Color(0xFF474554),
                accentInk = dye.accent,
                onAccentInk = dye.onAccent,
                dye = dye,
                chosen = dye.accent.copy(alpha = TINT).compositeOver(card),
                onChosen = ink,
                track = if (dark) Color(0xFF3A3849) else Color(0xFFDEDBE9),
                line = if (dark) Color(0xFF4A4859) else Color(0xFFC9C6D6),
                inverseAccent = dyes.of(!dark).accent,
            )
        }

        private val Type = lookTypography(Faces.Figtree, titles = { it.copy(fontWeight = FontWeight.SemiBold) }).let {
            it.copy(
                displayMedium = it.displayMedium.copy(
                    fontSize = 52.sp,
                    lineHeight = 56.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-0.02).em,
                ),
                displaySmall = it.displaySmall.copy(fontWeight = FontWeight.Light, letterSpacing = (-0.01).em),
            )
        }
        private val Group = Type.titleMedium.copy(fontSize = 18.sp)

        private val CARD = RoundedCornerShape(22.dp)
        private val INNER = RoundedCornerShape(16.dp)
        private val FIELD = RoundedCornerShape(16.dp)
        private val BAR = RoundedCornerShape(32.dp)
        private val SHEET = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        private const val TINT = 0.18f
        private const val HERO_TINT = 0.08f
    }
}
