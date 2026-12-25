package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

/**
 * A risograph print: two inks on rough paper, the second a little out of register. Large type and what is chosen are
 * printed twice; the second ink also lies behind the titles as a halftone screen. Small text and charts are printed
 * once, clean.
 */
internal class Riso(dark: Boolean, dyes: Dyes, density: Density) : Look(dark, colors(dark, dyes), type(dark, dyes, density), CUT) {
    private val first = dyes.of(dark).accent
    private val onFirst = dyes.of(dark).onAccent
    private val second = dyes.of(dark).tones.first()
    private val paper = colors.background
    private val card = colors.surface

    /** Paper with its grain: two fine screens of dots over each other. */
    override fun page() = Modifier.background(paper).drawWithCache {
        val grain = grain(if (dark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f))
        onDrawBehind { drawRect(grain) }
    }

    private fun CacheDrawScope.grain(color: Color): ShaderBrush {
        val side = 35.dp.toPx().toInt().coerceAtLeast(1)
        val tile = ImageBitmap(side, side)
        val paint = Paint().apply { this.color = color }
        val canvas = Canvas(tile)
        for ((pitch, shift) in listOf(side / 7f to 0f, side / 5f to side / 17f)) {
            for (x in 0 until (side / pitch).toInt()) {
                for (y in 0 until (side / pitch).toInt()) {
                    canvas.drawCircle(Offset((x + 0.5f) * pitch + shift, (y + 0.5f) * pitch + shift), 1.dp.toPx(), paint)
                }
            }
        }
        return ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    }

    /** Between the paper and the cards, which still have to stand out on it. */
    override fun sheet() = Modifier.background(lerp(colors.background, card, 0.5f)).halftone({ SHEET_SCREEN.toPx() }) { x -> x }

    override val screenTitle: TextStyle = typography.headlineMedium.copy(fontSize = 28.sp, lineHeight = 30.sp)
    override val pageTitle: TextStyle = typography.titleLarge
    override val groupTitle: TextStyle = typography.titleLarge.copy(fontSize = 20.sp)
    override val titleInk get() = first

    override fun card(place: CardPlace): Modifier = when {
        place.nested -> Modifier.background(colors.surfaceContainerHighest, CARD)

        place.kind == CardKind.NOTICE -> Modifier.background(colors.secondaryContainer, CARD)

        place.kind == CardKind.LIFTED -> Modifier.shifted(
            CARD,
            second,
            DpOffset(5.dp, 4.dp),
        ).background(card, CARD).border(LINE, first, CARD)

        // The screen's dots grow towards the end of the title, so that its words stand on plain paper.
        else -> Modifier.background(card, CARD).clip(CARD).halftone({ place.header()?.bottom ?: TILE_SCREEN.toPx() }) { x ->
            if (place.kind == CardKind.HERO) 0.25f + 0.75f * x else (x - 0.4f) / 0.6f
        }
    }

    /**
     * A strip of the second ink along the top, [height] pixels high, as dots whose size follows [strength] (0 to 1)
     * along the width (0 to 1).
     */
    private fun Modifier.halftone(height: Density.() -> Float, strength: (Float) -> Float) = drawWithCache {
        val screen = screen(Size(size.width, minOf(height(), size.height)), strength)
        val ink = ColorFilter.tint(second)
        onDrawBehind { if (screen != null) drawImage(screen, colorFilter = ink) }
    }

    /** The dots stand on a grid turned by 45 degrees, as printers turn it to hide its rows. */
    private fun CacheDrawScope.screen(area: Size, strength: (Float) -> Float): ImageBitmap? {
        val width = ceil(area.width).toInt()
        val height = ceil(area.height).toInt()
        if (width <= 0 || height <= 0) return null
        val image = ImageBitmap(width, height, ImageBitmapConfig.Alpha8)
        val canvas = Canvas(image)
        val paint = Paint()
        val pitch = PITCH.toPx()
        var row = 0
        while (row * pitch / 2 < height + pitch) {
            var x = if (row % 2 == 0) 0f else pitch / 2
            while (x < width + pitch) {
                val radius = pitch * DOT * strength(x / width).coerceIn(0f, 1f)
                if (radius > 0.5f) canvas.drawCircle(Offset(x, row * pitch / 2), radius, paint)
                x += pitch
            }
            row++
        }
        return image
    }

    override val cardCorner get() = CORNER
    override val cardTitle: TextStyle = typography.titleSmall.copy(
        fontFamily = Faces.Bitter,
        fontSize = 16.sp,
        fontWeight = FontWeight.ExtraBold,
    )
    override fun cardTitleInk(kind: CardKind) = first
    override fun cardIconPatch() = Modifier.drawBehind { drawCircle(card, size.minDimension / 2 + 2.dp.toPx()) }

    override fun keyFace(key: KeyState): Color = when {
        !key.enabled -> Color.Transparent
        key.role == KeyRole.PLACE -> if (key.pressed && !key.chosen) first.copy(alpha = 0.12f) else Color.Transparent
        key.role == KeyRole.FILLED || key.role == KeyRole.FLOATING || key.chosen -> first
        key.pressed -> first.copy(alpha = 0.16f).compositeOver(card)
        key.role == KeyRole.TONAL -> colors.secondaryContainer
        else -> card
    }

    override fun keyInk(key: KeyState): Color = when {
        !key.enabled -> colors.onSurface.copy(alpha = DISABLED)
        key.role == KeyRole.PLACE -> if (key.chosen) first else colors.onSurfaceVariant
        key.role == KeyRole.FILLED || key.role == KeyRole.FLOATING || key.chosen -> onFirst
        key.role == KeyRole.TONAL -> colors.onSecondaryContainer
        else -> first
    }

    override fun key(key: KeyState, face: Color, down: Float): Modifier = when {
        !key.enabled -> Modifier.border(LINE, first.copy(alpha = DISABLED), CARD)

        // The place shown stands in a frame of the second ink's dots.
        key.role == KeyRole.PLACE -> if (key.chosen) {
            Modifier.clip(CARD).halftone({ Float.MAX_VALUE }) { 1f }.drawBehind {
                val inset = Offset(6.dp.toPx(), 5.dp.toPx())
                drawRect(card, inset, Size(size.width - inset.x * 2, size.height - inset.y * 2))
            }
        } else {
            Modifier.background(face, CARD)
        }

        key.role == KeyRole.FILLED || key.role == KeyRole.FLOATING ->
            Modifier.shifted(CARD, second, OFFSET * (1f - down)).background(face, CARD)

        key.chosen -> Modifier.shifted(CARD, second, OFFSET * down).background(face, CARD)

        else -> Modifier.background(face, CARD).border(LINE, first, CARD)
    }

    override fun bar() = Modifier.background(card).drawBehind { drawRect(first, size = size.copy(height = LINE.toPx())) }

    override fun choiceTrack() = Modifier.background(colors.surfaceVariant, CARD)
    override fun choiceThumb() = Modifier.shifted(CARD, second, OFFSET).background(first, CARD)
    override fun choiceInk(chosen: Boolean) = if (chosen) onFirst else colors.onSurface

    override fun switchTrackColor(on: Boolean) = if (on) first else colors.outline
    override fun switchKnobColor(on: Boolean) = card
    override fun switchTrack(color: Color, on: Boolean) =
        (if (on) Modifier.shifted(CircleShape, second, OFFSET) else Modifier).background(color, CircleShape)
    override fun switchKnob(color: Color, on: Boolean) = Modifier.background(color, CircleShape)

    override fun sliderTrack() = Modifier.background(colors.surfaceVariant, CircleShape)
    override fun sliderFill(enabled: Boolean) = Modifier.background(if (enabled) first else colors.outline, CircleShape)
    override fun sliderKnob(enabled: Boolean) = if (enabled) {
        Modifier.shifted(CircleShape, second, OFFSET).background(first, CircleShape)
    } else {
        Modifier.background(colors.outline, CircleShape)
    }

    override fun progressTrack() = Modifier.background(colors.surfaceVariant)
    override val roundBars get() = false
    override val meterHeight get() = 8.dp
    override fun meter(fraction: Float, color: Color) = Modifier.background(colors.surfaceVariant).filledTo(fraction, color)

    override fun field(shape: Shape, edge: Color?) = Modifier.background(card, CARD).border(
        if (edge !=
            null
        ) {
            2.5.dp
        } else {
            LINE
        },
        edge ?: colors.outline,
        CARD,
    )

    override fun dialogEdge(shape: Shape) = Modifier.border(LINE, first, shape)
    override fun menuEdge(shape: Shape) = Modifier.border(LINE, first, shape)
    override fun sheetEdge(shape: Shape) = Modifier.border(LINE, first, shape)
    override fun sheetHandle() = Modifier.background(first, CARD)
    override fun snackbar(shape: Shape) = Modifier.shifted(shape, second, OFFSET)

    override fun pill(color: Color) = Modifier.background(color.copy(alpha = 0.20f), CARD)
    override fun badge(own: Shape): Shape = CARD
    override val mapShape: Shape get() = CARD
    override fun cardTitleRoom(kind: CardKind) = 6.dp
    override fun chosenDay(shape: Shape) = Modifier.background(second.copy(alpha = 0.35f), CARD)
    override fun swatch(color: Color, chosen: Boolean) = Modifier.background(color, CARD)

    companion object {
        val BluePink = dyes(0xFF2438A8, 0xFFFF7FA6, 0xFFA9B6FF, 0xFF15162A, 0xFFD6426F)
        val GreenOrange = dyes(0xFF00594A, 0xFFFFA05C, 0xFF7FD8C0, 0xFF0C211C, 0xFFC9622A)
        val PrussianVermilion = dyes(0xFF0D3B66, 0xFFF58A72, 0xFF9CC7EE, 0xFF0B1E30, 0xFFBF4A34)

        /** First and second ink on light paper, then first ink, what is written on it and second ink on dark paper. */
        private fun dyes(first: Long, second: Long, darkFirst: Long, onDarkFirst: Long, darkSecond: Long) = Dyes(
            light = Dye(Color(first), Color.White, listOf(Color(second))),
            dark = Dye(Color(darkFirst), Color(onDarkFirst), listOf(Color(darkSecond))),
            second = Color(second),
        )

        private fun colors(dark: Boolean, dyes: Dyes): ColorScheme {
            val dye = dyes.of(dark)
            val card = if (dark) Color(0xFF242327) else Color(0xFFFBF8EF)
            val ink = if (dark) Color(0xFFF1EBDB) else Color(0xFF23243A)
            return lookColors(
                dark = dark,
                page = if (dark) Color(0xFF1A191C) else Color(0xFFF1EBDB),
                card = card,
                slab = card,
                ink = ink,
                muted = if (dark) Color(0xFFBDB7A8) else Color(0xFF4D4D5E),
                accentInk = dye.accent,
                onAccentInk = dye.onAccent,
                dye = dye,
                chosen = lerp(card, dye.tones.first(), if (dark) 0.40f else 0.45f),
                onChosen = ink,
                track = if (dark) Color(0xFF3C3A3F) else Color(0xFFE1DAC7),
                line = if (dark) Color(0xFF55525A) else Color(0xFFC9C1AD),
                inverseAccent = dyes.of(!dark).accent,
            )
        }

        private fun type(dark: Boolean, dyes: Dyes, density: Density): Typography {
            val dye = dyes.of(dark)
            val twice = Shadow(dye.tones.first().copy(alpha = 0.75f), with(density) { Offset(2.dp.toPx(), 1.5.dp.toPx()) }, blurRadius = 0f)
            fun TextStyle.printed() =
                copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.01).em, color = dye.accent, shadow = twice)
            val base = lookTypography(Faces.Archivo, head = Faces.Bitter, heads = { it.printed() })
            return base.copy(
                displayMedium = base.displayMedium.copy(fontSize = 56.sp, lineHeight = 58.sp),
                titleLarge = base.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
        }

        private val CORNER = 3.dp
        private val CARD = RoundedCornerShape(CORNER)
        private val CUT = Shapes(extraSmall = CARD, small = CARD, medium = CARD, large = CARD, extraLarge = CARD)
        private val LINE = 1.5.dp
        private val OFFSET = DpOffset(3.dp, 2.5.dp)
        private val PITCH = 7.dp
        private const val DOT = 0.30f
        private val TILE_SCREEN = 12.dp
        private val SHEET_SCREEN = 10.dp
    }
}

private operator fun DpOffset.times(factor: Float) = DpOffset(x * factor, y * factor)
