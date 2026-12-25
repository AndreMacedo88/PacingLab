package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * After the Swiss posters of the fifties and sixties: paper, black ink and one strong colour. Cards have no box, only a
 * rule above them; size and weight of the type do the rest, and the colour marks the main card and what is chosen.
 */
internal class Swiss(dark: Boolean, dyes: Dyes) : Look(dark, colors(dark, dyes), Type, SquareShapes) {
    private val dye = dyes.of(dark)
    private val paper = colors.surface
    private val ink = colors.onSurface

    override val accent get() = dye.accent
    override val onAccent get() = dye.onAccent

    override fun page() = Modifier.background(paper)

    override val screenTitle get() = Screen
    override val pageTitle get() = Page
    override val groupTitle get() = Group

    // Cards: a rule on top, the main card's a bar in the accent.

    override fun card(place: CardPlace): Modifier = when (place.kind) {
        CardKind.NOTICE -> Modifier.background(colors.secondaryContainer)

        CardKind.LIFTED -> Modifier.background(colors.surfaceContainerHigh).border(RULE, ink)

        else -> Modifier.drawBehind {
            when {
                place.nested -> drawTop(ink, HAIR)
                place.kind == CardKind.HERO -> drawTop(accent, BAR)
                else -> drawTop(ink, RULE)
            }
        }
    }

    override fun hasSides(kind: CardKind) = kind == CardKind.NOTICE || kind == CardKind.LIFTED

    override val cardCorner get() = 0.dp
    override val cardTitle get() = CardTitle
    override fun cardTitleInk(kind: CardKind) = ink
    override val cardTitleHeight get() = 40.dp

    // Keys: boxes of one line weight, joined where they answer one question.

    override fun keyFace(key: KeyState): Color {
        val face = when (key.role) {
            KeyRole.ANSWER -> if (key.chosen) accent else Color.Transparent
            KeyRole.TAB, KeyRole.PART, KeyRole.PLACE -> Color.Transparent
            KeyRole.FILLED, KeyRole.FLOATING -> accent
            KeyRole.TONAL -> ink
            KeyRole.CHIP -> if (key.chosen) ink else Color.Transparent
            KeyRole.PLAIN, KeyRole.JUMP, KeyRole.STEP -> Color.Transparent
            KeyRole.FOLD -> if (key.chosen) colors.surfaceVariant else Color.Transparent
        }
        return when {
            !key.enabled -> if (face == Color.Transparent) face else ink.copy(alpha = DISABLED_FACE)
            !key.pressed || key.chosen -> face
            face == Color.Transparent -> ink.copy(alpha = PRESSED)
            face == ink -> lerp(ink, paper, PRESSED)
            else -> face.pressed(onAccent)
        }
    }

    override fun keyInk(key: KeyState): Color = when {
        !key.enabled -> ink.copy(alpha = DISABLED)

        else -> when (key.role) {
            KeyRole.ANSWER -> if (key.chosen) onAccent else ink
            KeyRole.TAB, KeyRole.PART, KeyRole.PLACE -> if (key.chosen) ink else colors.onSurfaceVariant
            KeyRole.FILLED, KeyRole.FLOATING -> onAccent
            KeyRole.TONAL -> paper
            KeyRole.CHIP -> if (key.chosen) paper else ink
            KeyRole.PLAIN, KeyRole.JUMP, KeyRole.STEP, KeyRole.FOLD -> ink
        }
    }

    override fun keyWeight(key: KeyState): FontWeight = when {
        key.chosen -> FontWeight.ExtraBold
        key.role == KeyRole.ANSWER -> FontWeight.Bold
        else -> FontWeight.Medium
    }

    override fun key(key: KeyState, face: Color, down: Float): Modifier {
        val line = if (key.enabled) ink else ink.copy(alpha = DISABLED)
        return when (key.role) {
            KeyRole.TAB, KeyRole.PART -> Modifier.background(face).drawBehind {
                drawBottom(line, RULE)
                if (key.chosen) drawBottom(accent, TAB_BAR)
            }

            KeyRole.PLACE -> Modifier.background(face).drawBehind { if (key.chosen) drawTop(accent, BAR) }

            // Neighbours share the line between them.
            KeyRole.ANSWER -> Modifier.background(face).drawBehind { drawCell(line, LINE, open = key.index > 0) }

            KeyRole.FILLED, KeyRole.FLOATING, KeyRole.TONAL -> Modifier.background(face)

            else -> Modifier.background(face).border(LINE, line)
        }
    }

    override fun keyGap(gap: Dp) = 0.dp
    override val tabGap get() = 0.dp

    override fun bar() = Modifier.background(paper).drawBehind { drawTop(ink, RULE) }
    override val barKeyHeight get() = 80.dp
    override val barKeyGap get() = 0.dp

    override fun choiceTrack() = Modifier.border(LINE, ink)
    override fun choiceThumb() = Modifier.background(ink)
    override fun choiceInk(chosen: Boolean) = if (chosen) paper else ink

    override fun switchTrackColor(on: Boolean) = if (on) accent else Color.Transparent
    override fun switchKnobColor(on: Boolean) = if (on) onAccent else ink
    override fun switchTrack(color: Color, on: Boolean) = Modifier.background(color).then(if (on) Modifier else Modifier.border(LINE, ink))
    override fun switchKnob(color: Color, on: Boolean) = Modifier.background(color)

    // A slider is a scale: a thin rule, the chosen length in the accent and a marker across it.
    override fun sliderTrack() = Modifier.drawBehind { drawMiddle(ink, RULE) }
    override fun sliderFill(enabled: Boolean) = Modifier.drawBehind { drawMiddle(if (enabled) accent else colors.outline, SLIDER_BAR) }
    override fun sliderKnob(enabled: Boolean) = Modifier.drawBehind {
        val width = MARKER.toPx()
        drawRect(if (enabled) ink else colors.outline, Offset((size.width - width) / 2, 0f), Size(width, size.height))
    }

    override fun progressTrack() = Modifier.background(colors.surfaceVariant)
    override val roundBars get() = false
    override val meterHeight get() = 8.dp
    override fun meter(fraction: Float, color: Color) = Modifier.background(colors.surfaceVariant).filledTo(fraction, color)

    override fun field(shape: Shape, edge: Color?) = Modifier.background(paper).border(if (edge != null) FOCUS else LINE, edge ?: ink)

    override fun dialogEdge(shape: Shape) = Modifier.border(RULE, ink).drawBehind { drawTop(accent, BAR) }
    override fun menuEdge(shape: Shape) = Modifier.drawWithContent {
        drawContent()
        drawFrame(ink, RULE)
    }
    override fun sheetEdge(shape: Shape) = Modifier.drawBehind { drawTop(accent, BAR) }
    override fun sheetHandle() = Modifier.background(ink)

    override fun lifted(shape: Shape, height: Dp) = Modifier

    override val pillStart get() = 0.dp
    override val pillEnd get() = 0.dp
    override val mapShape: Shape get() = RectangleShape
    override fun badge(own: Shape): Shape = RectangleShape
    override fun chosenDay(shape: Shape) = Modifier.background(colors.surfaceVariant)

    /** Black is one of the colours, and lost on a black page without a line around it. */
    override fun swatch(color: Color, chosen: Boolean) =
        Modifier.background(color).then(if (dark) Modifier.border(1.dp, colors.outline) else Modifier)

    companion object {
        val Red = Dyes(Dye(Color(0xFFE2001A), Color.White), Dye(Color(0xFFFF3B3B), Color.Black))
        val Cobalt = Dyes(Dye(Color(0xFF0038C7), Color.White), Dye(Color(0xFF7BA0FF), Color.Black))
        val Munich = Dyes(Dye(Color(0xFF008FC4), Color.Black), Dye(Color(0xFF5CC8F0), Color.Black))
        val Ink = Dyes(Dye(Color.Black, Color.White), Dye(Color.White, Color.Black))

        private fun colors(dark: Boolean, dyes: Dyes) = lookColors(
            dark = dark,
            page = if (dark) Color.Black else Color.White,
            card = if (dark) Color.Black else Color.White,
            slab = if (dark) Color(0xFF0E0E0E) else Color.White,
            ink = if (dark) Color.White else Color.Black,
            muted = if (dark) Color(0xFFB4B4B4) else Color(0xFF4A4A4A),
            accentInk = if (dark) Color.White else Color.Black,
            onAccentInk = if (dark) Color.Black else Color.White,
            dye = dyes.of(dark),
            chosen = if (dark) Color.White else Color.Black,
            onChosen = if (dark) Color.Black else Color.White,
            track = if (dark) Color(0xFF333333) else Color(0xFFDEDEDE),
            line = if (dark) Color(0xFF4A4A4A) else Color(0xFFC4C4C4),
            inverseAccent = if (dark) Color.Black else Color.White,
        )

        private val Type = lookTypography(
            Faces.InterTight,
            heads = { it.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.03).em) },
            titles = { it.copy(fontWeight = FontWeight.Bold) },
        ).let {
            it.copy(
                displayMedium = it.displayMedium.copy(fontSize = 68.sp, lineHeight = 68.sp, letterSpacing = (-0.05).em),
                displaySmall = it.displaySmall.copy(fontSize = 46.sp, lineHeight = 48.sp, letterSpacing = (-0.04).em),
            )
        }
        private val Screen = Type.titleLarge.copy(
            fontSize = 30.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.03).em,
        )
        private val Page = Type.titleLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
        private val Group = Page.copy(lineHeight = 28.sp)
        private val CardTitle = Type.titleSmall.copy(fontSize = 15.sp)

        private val HAIR = 1.dp
        private val LINE = 1.5.dp
        private val RULE = 2.dp
        private val FOCUS = 3.dp
        private val BAR = 8.dp
        private val TAB_BAR = 6.dp
        private val SLIDER_BAR = 6.dp
        private val MARKER = 10.dp
        private const val PRESSED = 0.18f
        private const val DISABLED_FACE = 0.12f
    }
}

private fun DrawScope.drawTop(color: Color, height: Dp) = drawRect(color, size = size.copy(height = height.toPx()))

private fun DrawScope.drawBottom(color: Color, height: Dp) =
    drawRect(color, Offset(0f, size.height - height.toPx()), size.copy(height = height.toPx()))

private fun DrawScope.drawMiddle(color: Color, height: Dp) =
    drawRect(color, Offset(0f, (size.height - height.toPx()) / 2), size.copy(height = height.toPx()))

private fun DrawScope.drawFrame(color: Color, width: Dp) = drawCell(color, width, open = false)

/** A box of lines, without its left side when [open]. */
private fun DrawScope.drawCell(color: Color, width: Dp, open: Boolean) {
    val line = width.toPx()
    drawRect(color, size = size.copy(height = line))
    drawRect(color, Offset(0f, size.height - line), size.copy(height = line))
    drawRect(color, Offset(size.width - line, 0f), size.copy(width = line))
    if (!open) drawRect(color, size = size.copy(width = line))
}
