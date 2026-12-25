package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Frutiger Aero, the look of the years around 2005: a bright sky over green hills, glossy white panels and gel buttons
 * that catch the light on their upper half. Dark, the same land at night.
 */
internal class Aero(dark: Boolean, private val dyes: Dyes) : Look(dark, colors(dark, dyes), Type) {
    private val dye = dyes.of(dark)
    private val ink = colors.onSurface

    /** The blue-grey of edges and soft shadows. */
    private val shade = if (dark) Color.Black else Color(0xFF4B8FB5)
    private val hair = if (dark) Color(0x2EFFFFFF) else Color(0x99FFFFFF)
    private val groove = if (dark) Color(0xFF04101B) else Color(0xFFBCD9E8)

    override val accent get() = dye.accent
    override val onAccent get() = dye.onAccent

    override fun page(): Modifier {
        val (sky, hill) = dye.tones
        val top = if (dark) lerp(Color(0xFF000011), sky, 0.38f) else sky
        val horizon = colors.background
        val far = if (dark) lerp(Color.Black, hill, 0.30f) else lerp(Color.White, hill, 0.70f)
        val near = if (dark) lerp(Color.Black, hill, 0.45f) else hill
        return Modifier.drawBehind {
            drawRect(Brush.verticalGradient(0f to top, 0.6f to horizon))
            drawBubble(Offset(size.width * 0.88f, size.height * 0.05f), 27.dp)
            drawBubble(Offset(size.width * 0.70f, size.height * 0.024f), 11.dp)
            drawHill(far, Offset(size.width * 1.0f, size.height * 1.02f), Size(size.width * 2.4f, 270.dp.toPx()))
            drawHill(near, Offset(size.width * 0.2f, size.height * 1.01f), Size(size.width * 2.0f, 190.dp.toPx()))
        }
    }

    private fun DrawScope.drawBubble(center: Offset, radius: Dp) {
        val r = radius.toPx()
        val strong = if (dark) 0.20f else 0.65f
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = strong), Color.White.copy(alpha = strong / 3)),
                center - Offset(r / 3, r / 3),
                r * 1.2f,
            ),
            r,
            center,
        )
    }

    /** A hill as the upper half of a wide ellipse around [center], lighter along its crest. */
    private fun DrawScope.drawHill(color: Color, center: Offset, extent: Size) {
        val top = center.y - extent.height / 2
        drawOval(
            Brush.verticalGradient(
                listOf(lerp(color, Color.White, if (dark) 0.10f else 0.35f), color),
                startY = top,
                endY =
                top + extent.height / 3,
            ),
            Offset(center.x - extent.width / 2, top),
            extent,
        )
    }

    override fun sheet() = Modifier.background(gloss(null, edge = 0.2f, sharp = false)).drawBehind {
        drawRect(hair, size = size.copy(height = 1.dp.toPx()))
    }

    override val screenTitle get() = Screen
    override val pageTitle get() = Type.titleLarge
    override val groupTitle get() = Group

    /**
     * White panels with a sheen over the title, which ends in a sharp edge as on a glass button; without a title to end
     * under, it fades out, so that its edge never cuts through words.
     */
    override fun card(place: CardPlace): Modifier = if (place.nested) {
        Modifier
            .background(if (dark) Color(0x14FFFFFF) else Color(0x80E3F3FC), INNER)
            .border(1.dp, shade.copy(alpha = if (dark) 0.6f else 0.30f), INNER)
    } else {
        Modifier
            .dropShadow(CARD, Shadow(radius = 9.dp, color = shade.copy(alpha = 0.55f), offset = DpOffset(0.dp, 2.dp)))
            .drawWithCache {
                val outline = CARD.createOutline(size, layoutDirection, this)
                val title = place.header()?.bottom
                val sharp = title != null || place.kind == CardKind.TILE
                val edge = title ?: minOf((if (sharp) TILE_SHEEN else SOFT_SHEEN).toPx(), size.height)
                val face = when (place.kind) {
                    CardKind.NOTICE -> Brush.verticalGradient(
                        listOf(lerp(colors.secondaryContainer, Color.White, 0.15f), colors.secondaryContainer),
                    )

                    else -> gloss(if (place.kind == CardKind.HERO) dye.accent else null, edge / size.height, sharp)
                }
                onDrawBehind { drawOutline(outline, face) }
            }
            .border(1.dp, hair, CARD)
    }

    /** The panel's face: glossy at the top down to [edge] (a share of the height), where it ends in a step or fades out. */
    private fun gloss(tint: Color?, edge: Float, sharp: Boolean): Brush {
        fun Color.tinted(by: Float) = if (tint == null) this else tint.copy(alpha = by).compositeOver(this)
        val at = edge.coerceIn(0.01f, 0.99f)
        val low = if (dark) Color(0xFF0E2235) else Color(0xFFFAFDFF)
        if (!sharp) return Brush.verticalGradient(0f to if (dark) Color(0xFF22405E) else Color(0xFFDDF0FC), at to low, 1f to low)
        return if (dark) {
            Brush.verticalGradient(
                0f to Color(0xFF29496A).tinted(0.25f),
                at to Color(0xFF162B40).tinted(0.18f),
                at + 0.001f to low,
                1f to low,
            )
        } else {
            Brush.verticalGradient(0f to Color.White.tinted(0.04f), at to Color(0xFFE6F4FD).tinted(0.14f), at + 0.001f to low, 1f to low)
        }
    }

    override val cardCorner get() = 12.dp
    override fun cardTitleRoom(kind: CardKind) = 6.dp

    override fun keyFace(key: KeyState): Color {
        val coloured = key.role == KeyRole.FILLED || key.role == KeyRole.FLOATING || (key.chosen && key.role != KeyRole.PLACE)
        val face = when {
            key.role == KeyRole.PLACE -> Color.Transparent
            coloured -> dye.accent
            key.role == KeyRole.TONAL -> lerp(gel, dye.accent, 0.22f)
            else -> gel
        }
        return when {
            !key.enabled -> lerp(gel, colors.surface, 0.6f)
            key.pressed && !key.chosen && key.role != KeyRole.PLACE -> lerp(face, shade, 0.30f)
            else -> face
        }
    }

    private val gel = if (dark) Color(0xFF26465F) else Color(0xFFE3F1FA)

    override fun keyInk(key: KeyState): Color = when {
        !key.enabled -> ink.copy(alpha = DISABLED)
        key.role == KeyRole.PLACE -> ink
        key.chosen || key.role == KeyRole.FILLED || key.role == KeyRole.FLOATING -> dye.onAccent
        key.role == KeyRole.PLAIN || key.role == KeyRole.FOLD -> colors.primary
        else -> ink
    }

    override fun keyWeight(key: KeyState) = if (key.chosen) FontWeight.Bold else FontWeight.Normal

    override fun key(key: KeyState, face: Color, down: Float): Modifier {
        if (key.role ==
            KeyRole.PLACE
        ) {
            return if (key.chosen) lamp() else Modifier.background(ink.copy(alpha = if (key.pressed) 0.10f else 0f), PLACE)
        }
        return Modifier.gel(shape(key.role), face, height = if (key.enabled) 1f - 0.7f * down else 0f)
    }

    private fun shape(role: KeyRole): Shape = when (role) {
        KeyRole.FOLD -> RoundedCornerShape(10.dp)
        KeyRole.FLOATING -> RoundedCornerShape(28.dp)
        else -> CircleShape
    }

    /** A gel button: a light upper half, a darker lower one with light coming up through it, and a bright upper lip. */
    private fun Modifier.gel(shape: Shape, color: Color, height: Float = 1f) =
        dropShadow(shape, Shadow(radius = 3.dp, color = Color.Black.copy(alpha = 0.28f * height), offset = DpOffset(0.dp, 1.5.dp)))
            .background(gelBrush(color), shape)
            .innerShadow(
                shape,
                Shadow(radius = 1.dp, color = Color.White.copy(alpha = if (dark) 0.35f else 0.8f), offset = DpOffset(0.dp, 1.dp)),
            )
            .border(1.dp, lerp(color, if (dark) Color.Black else shade, 0.55f).copy(alpha = 0.7f), shape)

    private fun gelBrush(color: Color): Brush {
        val glow = if (dark) 0.22f else 0.38f
        return Brush.verticalGradient(
            0f to lerp(color, Color.White, glow),
            0.49f to color,
            0.5f to lerp(color, Color.Black, 0.12f),
            1f to lerp(color, Color.White, glow / 3),
        )
    }

    /** The place shown in the bar: lit from below. */
    private fun lamp() = Modifier
        .drawWithCache {
            val outline = PLACE.createOutline(size, layoutDirection, this)
            val glow = Brush.radialGradient(
                listOf(if (dark) dye.accent else lerp(dye.accent, Color.White, 0.45f), Color.Transparent),
                Offset(size.width / 2, size.height),
                size.width * 0.75f,
            )
            onDrawBehind {
                drawOutline(outline, Color.White.copy(alpha = if (dark) 0.08f else 0.35f))
                drawOutline(outline, glow)
            }
        }
        .border(1.dp, Color.White.copy(alpha = if (dark) 0.28f else 0.7f), PLACE)

    override fun bar(): Modifier {
        val face = if (dark) {
            Brush.verticalGradient(0f to Color(0xFF35546D), 0.49f to Color(0xFF142C40), 0.5f to Color(0xFF071827), 1f to Color(0xFF123047))
        } else {
            Brush.verticalGradient(0f to Color(0xFFF5FCFF), 0.49f to Color(0xFFD9EFFA), 0.5f to Color(0xFFC2E3F3), 1f to Color(0xFFDDF2FD))
        }
        return Modifier.background(face).drawBehind {
            drawRect(shade.copy(alpha = 0.6f), size = size.copy(height = 1.dp.toPx()))
            drawRect(Color.White.copy(alpha = if (dark) 0.3f else 0.9f), Offset(0f, 1.dp.toPx()), size.copy(height = 1.dp.toPx()))
        }
    }
    override val barKeyGap get() = 4.dp

    override fun choiceTrack() = Modifier.trough(groove)
    override fun choiceThumb() = Modifier.gel(CircleShape, dye.accent)
    override val choiceInset get() = 2.dp
    override fun choiceInk(chosen: Boolean) = if (chosen) dye.onAccent else ink
    override fun choiceWeight(chosen: Boolean) = if (chosen) FontWeight.Bold else FontWeight.Normal

    private fun Modifier.trough(color: Color) = background(color, CircleShape)
        .innerShadow(CircleShape, Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.32f), offset = DpOffset(0.dp, 2.dp)))

    override fun switchTrackColor(on: Boolean) = if (on) dye.accent else lerp(groove, ink, 0.18f)
    override fun switchKnobColor(on: Boolean) = Color.White
    override fun switchTrack(color: Color, on: Boolean) = Modifier.trough(color)
    override fun switchKnob(color: Color, on: Boolean) = Modifier.ball()

    override fun sliderTrack() = Modifier.trough(lerp(groove, ink, 0.10f))
    override fun sliderFill(enabled: Boolean) = Modifier.background(gelBrush(if (enabled) dye.accent else colors.outline), CircleShape)
    override fun sliderKnob(enabled: Boolean) = Modifier.ball()

    private fun Modifier.ball() =
        dropShadow(CircleShape, Shadow(radius = 3.dp, color = Color.Black.copy(alpha = 0.4f), offset = DpOffset(0.dp, 1.5.dp)))
            .drawWithCache {
                val light = Brush.radialGradient(
                    0f to Color.White,
                    0.6f to Color(0xFFD5E6F0),
                    1f to Color(0xFF9FBCCC),
                    center = Offset(size.width * 0.4f, size.height * 0.25f),
                    radius = size.width * 0.85f,
                )
                onDrawBehind { drawCircle(light) }
            }

    override fun progressTrack() = Modifier.trough(lerp(groove, ink, 0.10f))
    override fun progressOver() = Modifier.drawBehind {
        drawRoundRect(
            Color.White.copy(alpha = 0.28f),
            size = size.copy(height = size.height / 2),
            cornerRadius = CornerRadius(size.height / 2),
        )
    }
    override val meterHeight get() = 10.dp
    override fun meter(fraction: Float, color: Color) = Modifier.trough(lerp(groove, ink, 0.10f)).drawWithCache {
        val outline = CircleShape.createOutline(
            size.copy(width = (size.width * fraction.coerceIn(0f, 1f)).coerceAtLeast(size.height)),
            layoutDirection,
            this,
        )
        val brush = gelBrush(color)
        onDrawBehind { drawOutline(outline, brush) }
    }

    override fun field(shape: Shape, edge: Color?) = Modifier
        .background(if (dark) Color(0xFF081826) else Color.White, FIELD)
        .innerShadow(FIELD, Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.22f), offset = DpOffset(0.dp, 1.5.dp)))
        .border(if (edge != null) 2.dp else 1.dp, edge ?: if (dark) Color(0x4DFFFFFF) else shade.copy(alpha = 0.8f), FIELD)

    override fun dialogEdge(shape: Shape) = rim(shape)
    override fun menuEdge(shape: Shape) = rim(shape)
    override fun sheetEdge(shape: Shape) = rim(shape)
    private fun rim(shape: Shape) = Modifier
        .border(1.dp, if (dark) Color(0x66FFFFFF) else shade, shape)
    override fun sheetHandle() = Modifier.trough(groove)
    override fun snackbar(shape: Shape) =
        Modifier.dropShadow(shape, Shadow(radius = 9.dp, color = Color.Black.copy(alpha = 0.35f), offset = DpOffset(0.dp, 3.dp)))

    override fun lifted(shape: Shape, height: Dp) = Modifier.dropShadow(
        CARD,
        Shadow(
            radius = height * 2,
            color = shade.copy(
                alpha = if (height >
                    0.dp
                ) {
                    0.6f
                } else {
                    0f
                },
            ),
            offset = DpOffset(0.dp, height / 2),
        ),
    )

    override fun pill(color: Color) = Modifier
        .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.14f), color.copy(alpha = 0.30f))), CircleShape)
        .border(1.dp, color.copy(alpha = 0.35f), CircleShape)
    override fun chosenDay(shape: Shape) = Modifier.background(dye.accent.copy(alpha = 0.18f), shape)
    override fun swatch(color: Color, chosen: Boolean) = Modifier.gel(CircleShape, color)

    companion object {
        val Sky = dyes(0xFF0A72B8, 0xFF1A6FAE, titles = 0xFF0A5A8F to 0xFF8FD4FF, 0xFF7CC9F5, 0xFF7CC242, 0xFF0F5F96, 0xFF3F8A2A)
        val Lagoon = dyes(0xFF00796F, 0xFF0F7A6E, titles = 0xFF005F57 to 0xFF86E0D4, 0xFF7FE0D8, 0xFF3FB6A0, 0xFF0B6660, 0xFF1D7A68)
        val Sunrise = dyes(0xFFB8440A, 0xFFB8470F, titles = 0xFF8F3406 to 0xFFFFBF94, 0xFFFFD08A, 0xFFE79A4A, 0xFF8A4A14, 0xFF96561C)

        /** The accent for light and dark, the colour of titles for each, then sky and hill for each. */
        private fun dyes(light: Long, dark: Long, titles: Pair<Long, Long>, sky: Long, hill: Long, night: Long, dusk: Long) = Dyes(
            light = Dye(Color(light), Color.White, listOf(Color(sky), Color(hill), Color(titles.first))),
            dark = Dye(Color(dark), Color.White, listOf(Color(night), Color(dusk), Color(titles.second))),
            second = Color(hill),
        )

        private fun colors(dark: Boolean, dyes: Dyes): ColorScheme {
            val dye = dyes.of(dark)
            val card = if (dark) Color(0xFF0E2235) else Color(0xFFFAFDFF)
            val ink = if (dark) Color(0xFFE8F6FF) else Color(0xFF0C2434)
            return lookColors(
                dark = dark,
                page = if (dark) Color(0xFF02101C) else lerp(Color.White, dye.tones[0], 0.28f),
                card = card,
                slab = if (dark) Color(0xFF16304A) else Color(0xFFF1F9FE),
                ink = ink,
                muted = if (dark) Color(0xFFABC6D6) else Color(0xFF35505F),
                accentInk = dye.tones[2],
                onAccentInk = if (dark) Color(0xFF02101C) else Color.White,
                dye = dye,
                chosen = dye.accent.copy(alpha = if (dark) 0.45f else 0.20f).compositeOver(card),
                onChosen = ink,
                track = if (dark) Color(0xFF2B4358) else Color(0xFFD3E4ED),
                line = if (dark) Color(0xFF3C566B) else Color(0xFFB5CEDB),
                inverseAccent = dyes.of(!dark).tones[2],
            )
        }

        /** The typeface has two weights: what is half bold elsewhere is bold here. */
        private val Type = lookTypography(Faces.IstokWeb, titles = { it.copy(fontWeight = FontWeight.Bold) }).let {
            it.copy(
                titleLarge = it.titleLarge.copy(fontWeight = FontWeight.Normal),
                displayMedium = it.displayMedium.copy(fontSize = 50.sp, lineHeight = 54.sp, letterSpacing = (-0.02).em),
            )
        }
        private val Screen = Type.titleLarge.copy(fontSize = 24.sp)
        private val Group = Type.titleMedium.copy(fontSize = 18.sp)

        private val CARD = RoundedCornerShape(12.dp)
        private val INNER = RoundedCornerShape(8.dp)
        private val FIELD = RoundedCornerShape(8.dp)
        private val PLACE = RoundedCornerShape(12.dp)

        /** Where the sheen of a tile ends, under its title, and that of a card without one. */
        private val TILE_SHEEN = 32.dp
        private val SOFT_SHEEN = 48.dp
    }
}
