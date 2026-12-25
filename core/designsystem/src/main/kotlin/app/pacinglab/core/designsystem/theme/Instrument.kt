package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * A measuring instrument, after the radios and hi-fi that Dieter Rams drew for Braun: a matt housing with fine printed
 * scales, keys that light a small lamp when they are chosen, one signal colour, and every chart on a dark screen set
 * into the housing, in light as in dark.
 *
 * @param inside this is what stands on such a screen, where nothing is set in any deeper.
 */
internal class Instrument(dark: Boolean, private val dyes: Dyes, private val inside: Boolean = false) :
    Look(dark, if (inside) screenColors(dyes) else colors(dark, dyes), Type, Corners) {
    private val dye = dyes.of(dark)
    private val ink = colors.onSurface
    private val card = colors.surface
    private val blank = if (dark) Color(0xFF3F4246) else Color(0xFFF9F8F5)
    private val groove = if (dark) Color(0xFF151618) else Color(0xFFCBC8BF)

    /** The dark line where two parts of the housing meet, and the light along an upper edge. */
    private val seam = Color.Black.copy(alpha = if (dark) 0.55f else 0.24f)
    private val light = Color.White.copy(alpha = if (dark) 0.12f else 0.75f)

    override val accent get() = dye.accent
    override val onAccent get() = dye.onAccent

    override fun page() = Modifier.background(colors.background)

    override val screenTitle get() = Screen
    override val pageTitle get() = typography.titleLarge
    override val groupTitle get() = typography.titleMedium

    override val screen: Look? by lazy { if (inside) null else Instrument(dark = true, dyes = dyes, inside = true) }

    /** Set in: a dark edge all round, and the light that falls on the lower lip of the opening. */
    override fun screenFace() = Modifier
        .shifted(CARD, light, DpOffset(0.dp, 1.dp))
        .background(SCREEN, CARD)
        .innerShadow(CARD, Shadow(radius = 5.dp, color = Color.Black.copy(alpha = 0.7f), offset = DpOffset(0.dp, 2.dp)))
        .border(1.dp, Color.Black, CARD)

    /** A plate of the housing. The main one carries a lamp that is on. */
    override fun card(place: CardPlace): Modifier {
        val face = when (place.kind) {
            CardKind.NOTICE -> colors.secondaryContainer
            CardKind.LIFTED -> blank
            else -> card
        }
        if (place.nested) return Modifier.border(1.dp, colors.outlineVariant, CARD)
        val plate = Modifier.plate(CARD, face)
        return if (place.kind == CardKind.HERO) {
            plate.drawBehind { lamp(Offset(16.dp.toPx(), 0f), Size(HERO_LAMP.toPx(), LAMP.toPx() + 1.dp.toPx()), lit = true) }
        } else {
            plate
        }
    }

    private fun Modifier.plate(shape: Shape, face: Color) =
        dropShadow(shape, Shadow(radius = 2.dp, color = Color.Black.copy(alpha = if (dark) 0.5f else 0.22f), offset = DpOffset(0.dp, 1.dp)))
            .background(face, shape)
            .topLight(shape)
            .border(1.dp, seam.copy(alpha = seam.alpha / 2), shape)

    private fun Modifier.topLight(shape: Shape) =
        innerShadow(shape, Shadow(radius = 0.5.dp, color = light, offset = DpOffset(0.dp, 1.5.dp)))

    override val cardCorner get() = CORNER
    override fun cardTitleInk(kind: CardKind) = ink
    override val mapShape: Shape get() = RoundedCornerShape(3.dp)

    override fun keyFace(key: KeyState): Color {
        val face = when (key.role) {
            KeyRole.FILLED, KeyRole.FLOATING -> dye.accent

            // Dark, the signal colour goes to the words: mixed into the grey of a key it turns to mud.
            KeyRole.TONAL -> if (dark) blank else lerp(blank, dye.accent, 0.32f)

            KeyRole.PLACE -> if (key.chosen) blank else colors.surfaceContainer

            else -> blank
        }
        return when {
            !key.enabled -> lerp(card, blank, 0.4f)
            key.role in SIGNAL -> if (key.pressed) face.pressed(dye.onAccent) else face
            key.pressed || key.chosen -> lerp(face, Color.Black, if (dark) 0.22f else 0.07f)
            else -> face
        }
    }

    override fun keyInk(key: KeyState): Color = when {
        !key.enabled -> ink.copy(alpha = DISABLED)
        key.role in SIGNAL -> dye.onAccent
        key.chosen -> ink
        key.role == KeyRole.TONAL && dark -> lerp(dye.accent, Color.White, 0.3f)
        key.role == KeyRole.PLACE || key.role == KeyRole.TAB || key.role == KeyRole.PART -> colors.onSurfaceVariant
        else -> ink
    }

    override fun keyWeight(key: KeyState) = if (key.chosen) FontWeight.Bold else FontWeight.Medium

    override fun key(key: KeyState, face: Color, down: Float): Modifier {
        val shape = when (key.role) {
            KeyRole.STEP -> CircleShape
            KeyRole.FLOATING -> RoundedCornerShape(10.dp)
            else -> KEY
        }
        val height = if (key.enabled) 1f - down else 0f
        return Modifier
            .shifted(shape, seam, DpOffset(0.dp, TRAVEL * height))
            .background(face, shape)
            .then(if (height > 0.5f) Modifier.topLight(shape) else Modifier)
            .then(if (key.enabled) Modifier.innerShadow(shape, pressedShadow(down)) else Modifier)
            .border(1.dp, if (key.enabled) seam else seam.copy(alpha = seam.alpha / 2), shape)
            .then(if (key.role in LAMPS && key.enabled) Modifier.keyLamp(key) else Modifier)
    }

    private fun pressedShadow(down: Float) =
        Shadow(radius = 3.dp, color = Color.Black.copy(alpha = (if (dark) 0.6f else 0.3f) * down), offset = DpOffset(0.dp, 1.5.dp))

    /** The lamp under a key's words, over them in the bar, where the name stands at the bottom. */
    private fun Modifier.keyLamp(key: KeyState) = drawBehind {
        val low = key.role == KeyRole.CHIP || key.role == KeyRole.FOLD
        val lamp = Size(minOf(KEY_LAMP.toPx(), size.width * 0.4f), LAMP.toPx())
        val inset = (if (low) 3.dp else 4.5.dp).toPx()
        val y = if (key.role == KeyRole.PLACE) inset else size.height - inset - lamp.height
        lamp(Offset((size.width - lamp.width) / 2, y), lamp, key.chosen)
    }

    private fun DrawScope.lamp(at: Offset, lamp: Size, lit: Boolean) {
        val round = CornerRadius(lamp.height / 2)
        if (lit && dark) {
            val glow = 3.dp.toPx()
            val halo = Size(lamp.width + glow * 2, lamp.height + glow * 2)
            drawRoundRect(dye.accent.copy(alpha = 0.25f), at - Offset(glow, glow), halo, CornerRadius(halo.height / 2))
        }
        drawRoundRect(if (lit) dye.accent else groove, at, lamp, round)
        // A light lamp needs an edge on a light housing.
        if (!dark) drawRoundRect(Color.Black.copy(alpha = if (lit) 0.45f else 0.15f), at, lamp, round, style = Stroke(0.75.dp.toPx()))
    }

    override fun bar() = Modifier.background(colors.surfaceContainer).drawBehind {
        drawRect(seam, size = size.copy(height = 1.dp.toPx()))
        drawRect(light, Offset(0f, 1.dp.toPx()), size.copy(height = 1.dp.toPx()))
    }
    override val barKeyGap get() = 6.dp

    override fun choiceTrack() = Modifier.trough(KEY, groove)
    override fun choiceThumb() = Modifier
        .shifted(THUMB, seam, DpOffset(0.dp, 1.dp))
        .background(blank, THUMB)
        .topLight(THUMB)
        .border(1.dp, seam.copy(alpha = seam.alpha / 2), THUMB)
        .drawBehind {
            val lamp = Size(KEY_LAMP.toPx(), LAMP.toPx())
            lamp(Offset((size.width - lamp.width) / 2, size.height - lamp.height - 3.dp.toPx()), lamp, lit = true)
        }
    override val choiceInset get() = 3.dp
    override fun choiceInk(chosen: Boolean) = if (chosen) ink else colors.onSurfaceVariant.let { if (dark) it else lerp(it, ink, 0.6f) }
    override fun choiceWeight(chosen: Boolean) = if (chosen) FontWeight.Bold else FontWeight.Medium

    private fun Modifier.trough(shape: Shape, color: Color) = shifted(shape, light, DpOffset(0.dp, 1.dp))
        .background(color, shape)
        .innerShadow(
            shape,
            Shadow(radius = 3.dp, color = Color.Black.copy(alpha = if (dark) 0.8f else 0.35f), offset = DpOffset(0.dp, 1.dp)),
        )

    override fun switchTrackColor(on: Boolean) = if (on) dye.accent else groove
    override fun switchKnobColor(on: Boolean) = blank
    override fun switchTrack(color: Color, on: Boolean) =
        Modifier.trough(CircleShape, color).border(1.dp, if (on) seam else seam.copy(alpha = seam.alpha / 2), CircleShape)
    override fun switchKnob(color: Color, on: Boolean) = Modifier.knob(color)

    /** A round knob with a line that points to where it stands. */
    private fun Modifier.knob(face: Color) =
        dropShadow(CircleShape, Shadow(radius = 2.5.dp, color = Color.Black.copy(alpha = 0.45f), offset = DpOffset(0.dp, 1.5.dp)))
            .background(face, CircleShape)
            .topLight(CircleShape)
            .border(1.dp, seam, CircleShape)
            .drawBehind {
                val line = 2.dp.toPx()
                drawLine(ink, Offset(center.x, size.height * 0.18f), Offset(center.x, size.height * 0.5f), line, StrokeCap.Round)
            }

    /** The groove and, printed under it, its scale. */
    override fun sliderTrack() = Modifier
        .drawBehind { scale(top = size.height + 3.dp.toPx(), marks = SLIDER_MARKS, long = 4.dp.toPx(), ink = colors.onSurfaceVariant) }
        .trough(CircleShape, groove)
    override fun sliderFill(enabled: Boolean) =
        Modifier.background(if (enabled) dye.accent else colors.outline.copy(alpha = DISABLED), CircleShape).border(1.dp, seam, CircleShape)
    override fun sliderKnob(enabled: Boolean) = Modifier.knob(if (enabled) blank else card)

    /** [marks] fine lines below [top] from one end to the other; the first, the middle and the last are longer. */
    private fun DrawScope.scale(top: Float, marks: Int, long: Float, ink: Color) {
        val line = 1.dp.toPx()
        for (i in 0..marks) {
            val x = line / 2 + (size.width - line) * i / marks
            val length = if (i % (marks / 2) == 0) long else long * 0.6f
            drawLine(ink.copy(alpha = 0.7f), Offset(x, top), Offset(x, top + length), line)
        }
    }

    override fun progressTrack() = Modifier.trough(CircleShape, groove)

    /** The bar over a scale of tenths. */
    override val meterHeight get() = 12.dp
    override fun meter(fraction: Float, color: Color) = Modifier.drawBehind {
        val bar = 6.dp.toPx()
        val round = CornerRadius(1.5.dp.toPx())
        drawRoundRect(groove, size = size.copy(height = bar), cornerRadius = round)
        drawRoundRect(color, size = Size(size.width * fraction.coerceIn(0f, 1f), bar), cornerRadius = round)
        scale(top = bar + 2.dp.toPx(), marks = METER_MARKS, long = size.height - bar - 2.dp.toPx(), ink = colors.onSurfaceVariant)
    }

    override fun field(shape: Shape, edge: Color?) = Modifier
        .trough(KEY, if (dark) groove else blank)
        .border(if (edge != null) 2.dp else 1.dp, edge ?: colors.onSurfaceVariant.copy(alpha = 0.7f), KEY)

    override fun dialogEdge(shape: Shape) = Modifier.topLight(shape).border(1.dp, seam, shape)
    override fun menuEdge(shape: Shape) = Modifier.border(1.dp, seam, shape)
    override fun sheetEdge(shape: Shape) = Modifier.topLight(shape).border(1.dp, seam, shape)
    override fun sheetHandle() = Modifier.trough(CircleShape, groove)
    override fun snackbar(shape: Shape) =
        Modifier.dropShadow(shape, Shadow(radius = 6.dp, color = Color.Black.copy(alpha = 0.35f), offset = DpOffset(0.dp, 2.dp)))

    override fun lifted(shape: Shape, height: Dp) = Modifier.dropShadow(
        CARD,
        Shadow(
            radius = height * 1.5f,
            color = Color.Black.copy(alpha = if (height > 0.dp) 0.35f else 0f),
            offset = DpOffset(0.dp, height / 2),
        ),
    )

    override fun pill(color: Color) = Modifier.background(color.copy(alpha = if (dark) 0.22f else 0.18f), RoundedCornerShape(4.dp))
    override fun badge(own: Shape): Shape = if (own == CircleShape) own else KEY
    override fun chosenDay(shape: Shape) = Modifier.background(colors.secondaryContainer, KEY)
    override fun swatch(color: Color, chosen: Boolean) = Modifier
        .dropShadow(CircleShape, Shadow(radius = 2.dp, color = Color.Black.copy(alpha = 0.4f), offset = DpOffset(0.dp, 1.dp)))
        .background(color, CircleShape)
        .innerShadow(CircleShape, Shadow(radius = 1.dp, color = Color.White.copy(alpha = 0.45f), offset = DpOffset(0.dp, 1.5.dp)))
        .border(1.dp, seam, CircleShape)

    companion object {
        /** The yellow of the hands and scales on Braun's clocks. */
        val Yellow = dyes(fill = 0xFFF5B800, on = 0xFF111111, words = 0xFF6B5000, dark = 0xFFFFC72E)
        val Orange = dyes(fill = 0xFFF04E14, on = 0xFF111111, words = 0xFFA33100, dark = 0xFFFF7236)
        val Green = Dyes(
            light = Dye(Color(0xFF1F7A3A), Color.White, listOf(Color(0xFF1A6B32))),
            dark = Dye(Color(0xFF4FCF74), Color(0xFF111111), listOf(Color(0xFF4FCF74))),
        )

        /** The signal colour as a [fill] and as a colour of [words] in light, and what it is in [dark]. */
        private fun dyes(fill: Long, on: Long, words: Long, dark: Long) = Dyes(
            light = Dye(Color(fill), Color(on), listOf(Color(words))),
            dark = Dye(Color(dark), Color(on), listOf(Color(dark))),
        )

        private fun colors(dark: Boolean, dyes: Dyes): ColorScheme {
            val dye = dyes.of(dark)
            val card = if (dark) Color(0xFF2B2D30) else Color(0xFFF0EEE9)
            val ink = if (dark) Color(0xFFECEBE7) else Color(0xFF22211F)
            return lookColors(
                dark = dark,
                page = if (dark) Color(0xFF1B1C1E) else Color(0xFFDCD9D2),
                card = card,
                slab = if (dark) Color(0xFF26282B) else Color(0xFFE6E3DD),
                ink = ink,
                muted = if (dark) Color(0xFFBAB8B2) else Color(0xFF55524C),
                accentInk = dye.tones[0],
                onAccentInk = if (dark) Color(0xFF111111) else Color.White,
                dye = dye,
                chosen = lerp(card, dye.accent, if (dark) 0.28f else 0.36f),
                onChosen = ink,
                track = if (dark) Color(0xFF45484C) else Color(0xFFD3D0C8),
                line = if (dark) Color(0xFF45484C) else Color(0xFFC4C1B8),
                inverseAccent = dyes.of(!dark).tones[0],
            )
        }

        private fun screenColors(dyes: Dyes) = lookColors(
            dark = true,
            page = SCREEN,
            card = SCREEN,
            slab = SCREEN,
            ink = Color(0xFFF3F2EE),
            muted = Color(0xFFC5C7CA),
            accentInk = dyes.dark.accent,
            onAccentInk = Color(0xFF111111),
            dye = dyes.dark,
            chosen = Color(0xFF34383D),
            onChosen = Color(0xFFF3F2EE),
            track = Color(0xFF34383D),
            line = Color(0xFF3A3E44),
            inverseAccent = dyes.light.tones[0],
        )

        private val Type = lookTypography(
            Faces.Barlow,
            scale = 1.02f,
            heads = { it.copy(fontWeight = FontWeight.Medium, letterSpacing = (-0.01).em) },
            titles = { it.copy(fontWeight = FontWeight.SemiBold) },
        )
        private val Screen = Type.titleLarge.copy(fontSize = 24.sp)

        private val SCREEN = Color(0xFF15171A)
        private val CORNER = 6.dp
        private val CARD = RoundedCornerShape(CORNER)
        private val KEY = RoundedCornerShape(5.dp)
        private val THUMB = RoundedCornerShape(3.dp)
        private val Corners = Shapes(
            extraSmall = RoundedCornerShape(4.dp),
            small = RoundedCornerShape(5.dp),
            medium = CARD,
            large = RoundedCornerShape(8.dp),
            extraLarge = RoundedCornerShape(10.dp),
        )
        private val TRAVEL = 2.dp
        private val LAMP = 3.dp
        private val KEY_LAMP = 14.dp
        private val HERO_LAMP = 28.dp
        private const val SLIDER_MARKS = 20
        private const val METER_MARKS = 10

        /** The keys in the signal colour, and those that light a lamp when they are chosen. */
        private val SIGNAL = setOf(KeyRole.FILLED, KeyRole.FLOATING)
        private val LAMPS = setOf(KeyRole.ANSWER, KeyRole.TAB, KeyRole.PART, KeyRole.PLACE, KeyRole.CHIP, KeyRole.FOLD)
    }
}
