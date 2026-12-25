package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * A terminal: one typeface of equal widths, frames of single lines with the title set into them, inverse video for what
 * is chosen, bars of blocks. Dark it is one colour glowing on black; light it is the striped paper of an old printer.
 */
internal class Console(dark: Boolean, dyes: Dyes, density: Density) :
    Look(dark, colors(dark, dyes), type(dark, dyes, density), SquareShapes) {
    private val dye = dyes.of(dark)
    private val ink = colors.onSurface
    private val card = colors.surface
    private val line = colors.outlineVariant

    override fun page() = if (dark) {
        Modifier.background(card)
    } else {
        Modifier.background(card).drawBehind {
            val stripe = STRIPE.toPx()
            var y = stripe
            while (y < size.height) {
                drawRect(colors.background, Offset(0f, y), Size(size.width, stripe))
                y += stripe * 2
            }
        }
    }

    // Charts and rows of text stand on plain paper: stripes behind them would read as bands.
    override fun sheet() = Modifier.background(card)

    override val screenTitle get() = typography.titleLarge.copy(fontWeight = FontWeight.Bold)
    override val pageTitle get() = screenTitle
    override val groupTitle get() = typography.titleMedium.copy(fontWeight = FontWeight.Bold)

    /** The frame runs through the middle of the card's title; the main card's is a double line. */
    override fun card(place: CardPlace) = Modifier.drawBehind {
        val top = place.header()?.center?.y ?: 0f
        val frame = Size(size.width, size.height - top)
        val fill = when (place.kind) {
            CardKind.NOTICE -> colors.secondaryContainer
            CardKind.LIFTED -> colors.surfaceContainerHigh
            else -> card
        }
        drawRect(fill, Offset(0f, top), frame)
        val color = if (place.kind == CardKind.HERO) lerp(line, dye.accent, 0.6f) else line
        drawBox(color, Offset(0f, top), frame)
        if (place.kind == CardKind.HERO) {
            val gap = DOUBLE.toPx()
            drawBox(color, Offset(gap, top + gap), Size(frame.width - gap * 2, frame.height - gap * 2))
        }
    }

    override val cardCorner get() = 0.dp
    override val cardTitle get() = typography.titleSmall
    override fun cardTitleInk(kind: CardKind) = if (dark) dye.accent else ink
    override fun cardIconInk(kind: CardKind) = if (dark) dye.accent else ink
    override val cardTitleHeight get() = 28.dp
    override val mapShape: Shape get() = RectangleShape
    override fun cardTitlePatch() = patch(6.dp)
    override fun cardIconPatch() = patch(4.dp)

    /** Interrupts the frame [around] what is set into it. */
    private fun patch(around: Dp) = Modifier.drawBehind {
        val out = around.toPx()
        drawRect(card, Offset(-out, 0f), Size(size.width + out * 2, size.height))
    }

    override fun keyFace(key: KeyState): Color = when {
        !key.enabled -> Color.Transparent
        key.role == KeyRole.FILLED || key.role == KeyRole.FLOATING -> if (key.pressed) dye.accent.pressed(dye.onAccent) else dye.accent
        key.role == KeyRole.FOLD && key.chosen -> tint
        key.chosen -> dye.accent
        key.pressed -> dye.accent.copy(alpha = 0.30f)
        key.role == KeyRole.TONAL -> tint
        key.role == KeyRole.FOLD || key.role == KeyRole.PLACE -> Color.Transparent
        else -> card
    }

    private val tint = dye.accent.copy(alpha = TINT).compositeOver(card)

    override fun keyInk(key: KeyState): Color = when {
        !key.enabled -> ink.copy(alpha = DISABLED)
        key.role == KeyRole.FILLED || key.role == KeyRole.FLOATING -> dye.onAccent
        key.pressed && !key.chosen -> ink
        key.role == KeyRole.FOLD -> dye.accent
        key.chosen -> dye.onAccent
        key.role == KeyRole.PLACE || key.role == KeyRole.TAB || key.role == KeyRole.PART -> colors.onSurfaceVariant
        else -> ink
    }

    override fun key(key: KeyState, face: Color, down: Float): Modifier {
        val filled = key.role == KeyRole.FILLED || key.role == KeyRole.FLOATING
        return when {
            key.role == KeyRole.PLACE || (filled && key.enabled) -> Modifier.background(face)
            else -> Modifier.background(face).border(1.dp, if (key.enabled) line else line.copy(alpha = DISABLED))
        }
    }

    override fun bar() = Modifier.background(card).drawBehind { drawRect(line, size = size.copy(height = 1.dp.toPx())) }
    override val barKeyGap get() = 4.dp

    override fun choiceTrack() = Modifier.background(card).border(1.dp, line)
    override fun choiceThumb() = Modifier.background(dye.accent)
    override fun choiceInk(chosen: Boolean) = if (chosen) dye.onAccent else ink

    override fun switchTrackColor(on: Boolean) = if (on) tint else Color.Transparent
    override fun switchKnobColor(on: Boolean) = if (on) dye.accent else colors.onSurfaceVariant
    override fun switchTrack(color: Color, on: Boolean) =
        Modifier.background(color).border(1.dp, if (on) dye.accent else colors.onSurfaceVariant)
    override fun switchKnob(color: Color, on: Boolean) = if (on) Modifier.background(color) else Modifier.border(2.dp, color)

    override fun sliderTrack() = Modifier.blocks(1f, line, BLOCK, GAP)
    override fun sliderFill(enabled: Boolean) =
        Modifier.background(card).blocks(1f, if (enabled) dye.accent else colors.outline, BLOCK, GAP)
    override fun sliderKnob(enabled: Boolean) = Modifier.drawBehind {
        val width = 12.dp.toPx()
        drawRect(if (enabled) ink else colors.outline, Offset((size.width - width) / 2, 0f), Size(width, size.height))
    }

    override fun progressTrack() = Modifier.background(line)

    /** Cuts the bar into blocks. */
    override fun progressOver() = Modifier.drawBehind {
        val gap = GAP.toPx()
        val block = BLOCK.toPx()
        var x = block
        while (x < size.width) {
            drawRect(card, Offset(x, 0f), Size(gap, size.height))
            x += block + gap
        }
    }
    override val roundBars get() = false
    override val meterHeight get() = 10.dp
    override fun meter(fraction: Float, color: Color) =
        Modifier.blocks(1f, colors.surfaceVariant, BLOCK, GAP).blocks(fraction, color, BLOCK, GAP)

    override fun field(shape: Shape, edge: Color?) = Modifier.background(card).border(
        if (edge !=
            null
        ) {
            2.dp
        } else {
            1.dp
        },
        edge ?: colors.onSurfaceVariant,
    )

    override fun dialogEdge(shape: Shape) = Modifier.drawBehind {
        drawBox(dye.accent, Offset.Zero, size)
        val gap = DOUBLE.toPx()
        drawBox(dye.accent, Offset(gap, gap), Size(size.width - gap * 2, size.height - gap * 2))
    }
    override fun menuEdge(shape: Shape) = Modifier.drawWithContent {
        drawContent()
        drawBox(dye.accent, Offset.Zero, size)
    }
    override fun sheetEdge(shape: Shape) = Modifier.drawBehind { drawRect(dye.accent, size = size.copy(height = 1.dp.toPx())) }
    override fun sheetHandle() = Modifier.blocks(1f, dye.accent, BLOCK, GAP)

    override fun pill(color: Color) = Modifier.background(color.copy(alpha = 0.18f))
    override fun badge(own: Shape): Shape = RectangleShape
    override fun chosenDay(shape: Shape) = Modifier.background(tint)

    /** Black is one of the colours, and lost on a black page without a line around it. */
    override fun swatch(color: Color, chosen: Boolean) =
        Modifier.background(color).then(if (dark) Modifier.border(1.dp, colors.outline) else Modifier)

    companion object {
        val Amber = Dyes(Dye(Color(0xFF8A5200), Color.White), Dye(Color(0xFFFFB43D), BLACK), second = BLACK)
        val Phosphor = Dyes(Dye(Color(0xFF0F6B3A), Color.White), Dye(Color(0xFF6DF09A), BLACK), second = BLACK)
        val Ice = Dyes(Dye(Color(0xFF0B5F86), Color.White), Dye(Color(0xFF8FDCFF), BLACK), second = BLACK)

        private fun colors(dark: Boolean, dyes: Dyes): ColorScheme {
            val dye = dyes.of(dark)
            val card = if (dark) BLACK else Color(0xFFF6F5EC)
            val ink = if (dark) dye.accent else Color(0xFF1C2320)
            return lookColors(
                dark = dark,
                // Light, the colour of the stripes.
                page = if (dark) card else dye.accent.copy(alpha = 0.07f).compositeOver(card),
                card = card,
                slab = if (dark) Color(0xFF101512) else card,
                ink = ink,
                muted = if (dark) dye.accent.copy(alpha = 0.72f).compositeOver(card) else Color(0xFF4B544F),
                accentInk = dye.accent,
                onAccentInk = dye.onAccent,
                dye = dye,
                chosen = dye.accent.copy(alpha = TINT).compositeOver(card),
                onChosen = ink,
                track = if (dark) dye.accent.copy(alpha = 0.22f).compositeOver(card) else Color(0xFFD8D8CC),
                line = if (dark) dye.accent.copy(alpha = 0.45f).compositeOver(card) else Color(0xFF8A938E),
                inverseAccent = dyes.of(!dark).accent,
            )
        }

        /** The typeface runs wide, so it is set a little smaller. Dark, the large figures glow faintly. */
        private fun type(dark: Boolean, dyes: Dyes, density: Density) = lookTypography(
            Faces.MPlusCode,
            scale = 0.93f,
            heads = { it.copy(letterSpacing = (-0.04).em, fontWeight = FontWeight.Medium).glow(dark, dyes, density) },
            titles = { it.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.01).em) },
        ).let { it.copy(displayMedium = it.displayMedium.copy(fontSize = 48.sp)) }

        private fun TextStyle.glow(dark: Boolean, dyes: Dyes, density: Density) = if (dark) {
            copy(shadow = Shadow(dyes.dark.accent.copy(alpha = 0.55f), blurRadius = with(density) { 14.dp.toPx() }))
        } else {
            this
        }

        private val STRIPE = 40.dp
        private val DOUBLE = 3.dp
        private val BLOCK = 6.dp
        private val GAP = 2.dp
        private const val TINT = 0.18f
    }
}

private val BLACK = Color(0xFF0A0D0B)

/** A box of single lines, inside its edges. */
private fun DrawScope.drawBox(color: Color, topLeft: Offset, size: Size) {
    val line = 1.dp.toPx()
    drawRect(color, topLeft + Offset(line / 2, line / 2), Size(size.width - line, size.height - line), style = Stroke(line))
}
