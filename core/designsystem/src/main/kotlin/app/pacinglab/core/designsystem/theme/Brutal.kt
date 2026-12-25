package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Neubrutalism: thick outlines, hard shadows without blur and flat bright colour. A key stands on its shadow and moves
 * into it when it is pressed or chosen; the main card wears its title on a strip of the accent.
 */
internal class Brutal(dark: Boolean, dyes: Dyes) : Look(dark, colors(dark, dyes), Type, ROUNDED) {
    private val dye = dyes.of(dark)
    private val line = colors.onSurface
    private val card = colors.surface
    private val blank = if (dark) Color(0xFF2E2E2E) else Color.White

    /** Dark, a black shadow would be lost on the page: the accent casts it. */
    private val shadow = if (dark) dye.accent else line

    override val accent get() = dye.accent
    override val onAccent get() = dye.onAccent

    override fun page() = Modifier.background(colors.background)
    override fun sheet() = Modifier.background(card).drawBehind { drawRect(line, size = size.copy(height = LINE.toPx())) }

    override val screenTitle get() = Screen
    override val pageTitle get() = Page
    override val groupTitle get() = Group

    override fun card(place: CardPlace): Modifier = when {
        place.nested -> Modifier.background(blank, CARD).border(2.dp, line, CARD)

        place.kind == CardKind.HERO ->
            Modifier
                .shifted(CARD, shadow, CARD_SHADOW)
                .background(card, CARD)
                .titleStrip(place.header)
                .border(LINE, line, CARD)

        else -> {
            val face = when (place.kind) {
                CardKind.NOTICE -> colors.secondaryContainer
                CardKind.LIFTED -> lerp(card, accent, 0.3f)
                else -> card
            }
            Modifier.shifted(CARD, shadow, CARD_SHADOW).background(face, CARD).border(LINE, line, CARD)
        }
    }

    private fun Modifier.titleStrip(header: () -> Rect?) = drawWithCache {
        val bottom = header()?.bottom
        val corner = CornerRadius(CORNER.toPx())
        val strip = bottom?.let {
            Path().apply { addRoundRect(RoundRect(Rect(0f, 0f, size.width, it), topLeft = corner, topRight = corner)) }
        }
        onDrawBehind {
            if (strip != null) {
                drawPath(strip, accent)
                drawRect(line, Offset(0f, bottom), size.copy(height = LINE.toPx()))
            }
        }
    }

    override val cardCorner get() = CORNER
    override fun cardTitleRoom(kind: CardKind) = if (kind == CardKind.HERO) 6.dp else 0.dp
    override val cardTitle get() = CardTitle
    override fun cardTitleInk(kind: CardKind) = if (kind == CardKind.HERO) onAccent else line
    override fun cardIconInk(kind: CardKind) = if (kind == CardKind.HERO) onAccent else colors.onSurfaceVariant

    override fun keyFace(key: KeyState): Color {
        val face = when (key.role) {
            KeyRole.PLACE -> if (key.chosen) accent else Color.Transparent

            KeyRole.FILLED, KeyRole.FLOATING -> accent

            // Pale in the dark as well, under dark words: mixed into black, the bright colour turns to mud.
            KeyRole.TONAL -> lerp(Color.White, accent, TONAL)

            else -> if (key.chosen) accent else blank
        }
        return when {
            !key.enabled -> card
            key.role == KeyRole.PLACE && key.pressed && !key.chosen -> line.copy(alpha = 0.12f)
            else -> face
        }
    }

    override fun keyInk(key: KeyState): Color = when {
        !key.enabled -> line.copy(alpha = DISABLED)
        key.chosen || key.role == KeyRole.FILLED || key.role == KeyRole.FLOATING || key.role == KeyRole.TONAL -> onAccent
        key.role == KeyRole.PLACE -> colors.onSurfaceVariant
        else -> line
    }

    override fun keyWeight(key: KeyState): FontWeight = when {
        key.chosen -> FontWeight.Black
        key.role == KeyRole.ANSWER -> FontWeight.ExtraBold
        else -> FontWeight.Bold
    }

    override fun key(key: KeyState, face: Color, down: Float): Modifier = when {
        key.role != KeyRole.PLACE ->
            Modifier.block(shape(key.role), face, if (key.enabled) line else lerp(card, line, DISABLED), travel(key.role), down)

        key.chosen -> Modifier.background(face, CARD).border(LINE, line, CARD)

        else -> Modifier.background(face, CARD)
    }

    override fun keyShift(key: KeyState) = if (key.role == KeyRole.PLACE) DpOffset.Zero else travel(key.role).let { DpOffset(it, it) }

    private fun shape(role: KeyRole) = if (role == KeyRole.CHIP || role == KeyRole.JUMP) CHIP else CARD

    private fun travel(role: KeyRole): Dp = when (role) {
        KeyRole.CHIP, KeyRole.JUMP, KeyRole.STEP -> 2.dp
        KeyRole.FLOATING -> 5.dp
        else -> 3.dp
    }

    /** A face with its outline on a hard shadow [height] away, [down] from 0 (standing off it) to 1 (lying on it). */
    private fun Modifier.block(shape: RoundedCornerShape, face: Color, edge: Color, height: Dp, down: Float) = drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val radius = shape.topStart.toPx(size, this)
        val stroke = LINE.toPx()
        val travel = height.toPx()
        onDrawBehind {
            translate(travel, travel) { drawOutline(outline, edge) }
            translate(travel * down, travel * down) {
                drawOutline(outline, face)
                drawRoundRect(
                    edge,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(radius - stroke / 2),
                    style = Stroke(stroke),
                )
            }
        }
    }

    override fun bar() = Modifier
        .background(if (dark) Color(0xFF181818) else card)
        .drawBehind { drawRect(line, size = size.copy(height = LINE.toPx())) }
    override val barKeyHeight get() = 60.dp
    override val barKeyGap get() = 6.dp

    override fun choiceTrack() = Modifier.background(blank, CARD).border(LINE, line, CARD)
    override fun choiceThumb() = Modifier.background(accent, CARD).border(LINE, line, CARD)
    override fun choiceInk(chosen: Boolean) = if (chosen) onAccent else line
    override fun choiceWeight(chosen: Boolean) = if (chosen) FontWeight.ExtraBold else FontWeight.SemiBold

    override fun switchTrackColor(on: Boolean) = if (on) accent else lerp(card, line, 0.18f)
    override fun switchKnobColor(on: Boolean) = Color.White
    override fun switchTrack(color: Color, on: Boolean) = Modifier.background(color, CARD).border(LINE, line, CARD)
    override fun switchKnob(color: Color, on: Boolean) = Modifier.background(color, CHIP).border(LINE, OUTLINE, CHIP)

    override fun sliderTrack() = Modifier.background(blank, BAR).border(2.dp, line, BAR)
    override fun sliderFill(enabled: Boolean) =
        Modifier.background(if (enabled) accent else colors.surfaceVariant, BAR).border(2.dp, line, BAR)
    override fun sliderKnob(enabled: Boolean) = Modifier.block(CHIP, if (enabled) accent else card, line, 2.dp, if (enabled) 0f else 1f)

    override fun progressTrack() = Modifier.background(blank)
    override fun progressOver() = Modifier.border(1.5.dp, line)
    override val roundBars get() = false
    override val meterHeight get() = 12.dp
    override fun meter(fraction: Float, color: Color) = Modifier.background(blank).filledTo(fraction, color).border(2.dp, line)

    override fun field(shape: Shape, edge: Color?) = Modifier.background(blank, CARD).border(
        if (edge !=
            null
        ) {
            FOCUS
        } else {
            LINE
        },
        edge ?: line,
        CARD,
    )

    override fun dialogEdge(shape: Shape) = Modifier.border(LINE, line, shape)
    override fun menuEdge(shape: Shape) = Modifier.border(LINE, line, shape)
    override fun sheetEdge(shape: Shape) = Modifier.border(LINE, line, shape)
    override fun sheetHandle() = Modifier.background(line, BAR)
    override fun snackbar(shape: Shape) = Modifier.shifted(shape, dye.accent, DpOffset(4.dp, 4.dp))

    override fun lifted(shape: Shape, height: Dp) = Modifier

    override fun pill(color: Color) = Modifier.background(color.copy(alpha = 0.22f), CHIP).border(1.5.dp, line, CHIP)
    override val pillStart get() = 8.dp
    override fun badge(own: Shape): Shape = CHIP
    override fun chosenDay(shape: Shape) = Modifier.background(lerp(card, accent, 0.4f), shape)
    override fun swatch(color: Color, chosen: Boolean) = Modifier.background(color, CHIP).border(LINE, line, CHIP)

    companion object {
        // Above the colours, which are made with it.
        private val OUTLINE = Color(0xFF111111)

        val Lemon = dyes(0xFFFFD84D, lightPage = 0xFFC9B8FF, darkPage = 0xFF17151F)
        val Mint = dyes(0xFF7DFFB6, lightPage = 0xFFFFC9E6, darkPage = 0xFF141A17)
        val Coral = dyes(0xFFFF8F70, lightPage = 0xFFBFE6FF, darkPage = 0xFF1B1614)

        private fun dyes(accent: Long, lightPage: Long, darkPage: Long) = Dyes(
            light = Dye(Color(accent), OUTLINE, listOf(Color(lightPage))),
            dark = Dye(Color(accent), OUTLINE, listOf(Color(darkPage))),
            second = Color(lightPage),
        )

        private fun colors(dark: Boolean, dyes: Dyes): ColorScheme {
            val dye = dyes.of(dark)
            val ink = if (dark) Color(0xFFF7F3EA) else OUTLINE
            val card = if (dark) Color(0xFF232323) else Color(0xFFFFFDF5)
            return lookColors(
                dark = dark,
                page = dye.tones.first(),
                card = card,
                slab = card,
                ink = ink,
                muted = if (dark) Color(0xFFC4C0B8) else Color(0xFF3F3D3A),
                accentInk = ink,
                onAccentInk = card,
                dye = dye,
                chosen = dye.accent,
                onChosen = dye.onAccent,
                track = if (dark) Color(0xFF45433F) else Color(0xFFE2DED2),
                line = if (dark) Color(0xFF6B6862) else Color(0xFFAFAB9F),
                inverseAccent = if (dark) OUTLINE else dye.accent,
            )
        }

        private val Type = lookTypography(
            Faces.Archivo,
            heads = { it.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em) },
            titles = { it.copy(fontWeight = FontWeight.Bold) },
            labels = { it.copy(fontWeight = FontWeight.SemiBold) },
        ).let {
            it.copy(
                displayMedium = it.displayMedium.copy(
                    fontSize = 54.sp,
                    lineHeight = 56.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.03).em,
                ),
                displaySmall = it.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.03).em),
            )
        }
        private val Screen = Type.titleLarge.copy(fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.02).em)
        private val Page = Type.titleLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.02).em)
        private val Group = Page.copy(fontSize = 20.sp)
        private val CardTitle = Type.titleSmall.copy(fontWeight = FontWeight.ExtraBold)

        private val CORNER = 8.dp
        private val CARD = RoundedCornerShape(CORNER)
        private val CHIP = RoundedCornerShape(6.dp)
        private val BAR = RoundedCornerShape(3.dp)
        private val ROUNDED = Shapes(extraSmall = CARD, small = CARD, medium = CARD, large = CARD, extraLarge = RoundedCornerShape(10.dp))
        private val LINE = 2.5.dp
        private val FOCUS = 4.dp
        private val CARD_SHADOW = DpOffset(5.dp, 5.dp)
        private const val TONAL = 0.4f
    }
}
