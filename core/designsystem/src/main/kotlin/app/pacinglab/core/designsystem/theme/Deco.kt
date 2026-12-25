package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Art Deco, after the cinemas, liners and lift doors of the 1920s and 1930s: lacquer or ivory, lines of metal, corners
 * that go down in steps, a fan of rays behind the place that is open. The ornament keeps to edges and to the page
 * between the cards; words and charts stand on plain surfaces. Gold comes close to the colour of zone 3 and to that of
 * values out of range, so no chart is ever drawn in it or touched by it.
 */
internal class Deco(dark: Boolean, dyes: Dyes) : Look(dark, colors(dark, dyes), Type, Corners) {
    private val dye = dyes.of(dark)
    private val metal = dye.tones[METAL]
    private val ink = colors.onSurface
    private val card = colors.surface
    private val tint = dye.accent.copy(alpha = if (dark) 0.30f else 0.16f).compositeOver(card)

    override val accent get() = dye.accent
    override val onAccent get() = dye.onAccent

    /** Rows of fans, one line thin and hardly there. */
    override fun page() = Modifier.background(colors.background).drawWithCache {
        val radius = FAN.toPx()
        val color = metal.copy(alpha = if (dark) 0.13f else 0.20f)
        val line = Stroke(0.75.dp.toPx())
        val arcs = Path()
        var row = 0
        var y = 0f
        while (y - radius < size.height) {
            var x = if (row % 2 == 0) 0f else radius
            while (x - radius < size.width) {
                for (ring in 1..RINGS) {
                    val r = radius * ring / RINGS
                    arcs.addArc(Rect(Offset(x, y), r), 180f, 180f)
                }
                x += radius * 2
            }
            y += radius
            row++
        }
        onDrawBehind { drawPath(arcs, color, style = line) }
    }

    // The fans stay between the cards, never behind rows of text and charts.
    override fun sheet() = Modifier.background(colors.background)

    override val screenTitle get() = Screen
    override val pageTitle get() = Page
    override val groupTitle get() = Group
    override val titleInk get() = if (dark) metal else ink

    /** Stepped corners in one line; the main card has a second line inside the first. */
    override fun card(place: CardPlace): Modifier {
        val face = when (place.kind) {
            CardKind.NOTICE -> colors.secondaryContainer
            CardKind.LIFTED -> colors.surfaceContainerHigh
            else -> card
        }
        val line = if (place.nested) metal.copy(alpha = 0.5f) else metal
        return if (place.kind == CardKind.HERO) {
            Modifier.background(face, CARD).frame(CARD, metal, 1.5.dp).frame(CARD, metal, 0.75.dp, inset = 4.dp).titleRule(place)
        } else {
            Modifier.background(face, CARD).frame(CARD, line, 1.dp).titleRule(place)
        }
    }

    /** The [shape]'s outline as a line of [color], [inset] from its edge. */
    private fun Modifier.frame(shape: Shape, color: Color, width: Dp, inset: Dp = 0.dp) = drawWithCache {
        val stroke = Stroke(width.toPx())
        val from = inset.toPx() + stroke.width / 2
        val outline = shape.createOutline(Size(size.width - from * 2, size.height - from * 2), layoutDirection, this)
        onDrawBehind { translate(from, from) { drawOutline(outline, color, style = stroke) } }
    }

    /** Under a card's title: a line with a lozenge in its middle. */
    private fun Modifier.titleRule(place: CardPlace) = drawBehind {
        val title = place.header() ?: return@drawBehind
        val y = title.bottom
        val gap = 7.dp.toPx()
        val line = 0.75.dp.toPx()
        val color = metal.copy(alpha = 0.7f)
        val middle = title.center.x
        drawLine(color, Offset(title.left, y), Offset(middle - gap, y), line)
        drawLine(color, Offset(middle + gap, y), Offset(title.right, y), line)
        lozenge(Offset(middle, y), 3.dp.toPx(), metal)
    }

    private fun DrawScope.lozenge(center: Offset, reach: Float, color: Color) {
        val path = Path().apply {
            moveTo(center.x, center.y - reach)
            lineTo(center.x + reach, center.y)
            lineTo(center.x, center.y + reach)
            lineTo(center.x - reach, center.y)
            close()
        }
        drawPath(path, color)
    }

    override val cardCorner get() = 8.dp
    override fun cardTitleRoom(kind: CardKind) = 6.dp
    override val cardTitle get() = CardTitle
    override val cardTitleHeight get() = 40.dp
    override fun cardTitleInk(kind: CardKind) = colors.primary
    override fun cardIconInk(kind: CardKind) = colors.primary

    /** Keeps a title of two lines off the rule under it. */
    override fun cardTitlePatch() = Modifier.padding(vertical = 5.dp)
    override val mapShape: Shape get() = Stepped(6.dp)

    override fun keyFace(key: KeyState): Color = when {
        !key.enabled -> Color.Transparent
        key.role == KeyRole.PLACE -> if (key.pressed && !key.chosen) tint else Color.Transparent
        key.role in SOLID || (key.chosen && key.role != KeyRole.FOLD) -> if (key.pressed) dye.accent.pressed(dye.onAccent) else dye.accent
        key.pressed || key.chosen || key.role == KeyRole.TONAL -> tint
        else -> card
    }

    override fun keyInk(key: KeyState): Color = when {
        !key.enabled -> ink.copy(alpha = DISABLED)
        key.role == KeyRole.PLACE -> if (key.chosen) colors.primary else colors.onSurfaceVariant
        key.role in SOLID || (key.chosen && key.role != KeyRole.FOLD) -> dye.onAccent
        key.role == KeyRole.TAB || key.role == KeyRole.PART -> if (key.pressed) ink else colors.onSurfaceVariant
        key.role == KeyRole.PLAIN || key.role == KeyRole.FOLD -> if (key.pressed) ink else colors.primary
        else -> ink
    }

    override fun keyWeight(key: KeyState) = if (key.chosen) FontWeight.SemiBold else FontWeight.Medium

    override fun key(key: KeyState, face: Color, down: Float): Modifier {
        if (key.role == KeyRole.PLACE) {
            val base = Modifier.background(face, KEY)
            return if (key.chosen) base.rays() else base
        }
        val shape = if (key.role == KeyRole.FLOATING || key.role == KeyRole.STEP) LARGE_KEY else KEY
        val solid = key.enabled && (key.role in SOLID || (key.chosen && key.role != KeyRole.FOLD))
        val line = if (key.enabled) metal else metal.copy(alpha = DISABLED)
        val framed = Modifier.background(face, shape).frame(shape, line, 1.dp)
        return if (solid) framed.frame(shape, dye.onAccent.copy(alpha = 0.55f), 0.75.dp, inset = 2.5.dp) else framed
    }

    /** The place that is open: a fan of rays rising behind it, and a lozenge at its foot. */
    private fun Modifier.rays() = drawWithCache {
        val center = Offset(size.width / 2, size.height)
        val reach = size.height * 0.98f
        val fan = Path()
        for (i in 0 until RAYS) {
            val from = PI + PI * (i + 0.25) / RAYS
            val to = PI + PI * (i + 0.75) / RAYS
            fan.moveTo(center.x, center.y)
            fan.lineTo(center.x + (cos(from) * reach).toFloat(), center.y + (sin(from) * reach).toFloat())
            fan.lineTo(center.x + (cos(to) * reach).toFloat(), center.y + (sin(to) * reach).toFloat())
            fan.close()
        }
        val color = metal.copy(alpha = if (dark) 0.20f else 0.26f)
        onDrawBehind {
            clipRect { drawPath(fan, color) }
            lozenge(center, 4.dp.toPx(), metal)
        }
    }

    override fun bar() = Modifier.background(card).drawBehind {
        drawRect(metal, size = size.copy(height = 1.5.dp.toPx()))
        drawRect(metal, Offset(0f, 4.dp.toPx()), size.copy(height = 0.75.dp.toPx()))
    }
    override val barKeyGap get() = 2.dp

    override fun choiceTrack() = Modifier.background(card, KEY).frame(KEY, metal, 1.dp)
    override fun choiceThumb() = Modifier.background(dye.accent, THUMB)
    override val choiceInset get() = 3.dp
    override fun choiceInk(chosen: Boolean) = if (chosen) dye.onAccent else ink
    override fun choiceWeight(chosen: Boolean) = if (chosen) FontWeight.SemiBold else FontWeight.Medium

    override fun switchTrackColor(on: Boolean) = if (on) dye.accent else card
    override fun switchKnobColor(on: Boolean) = if (on) dye.onAccent else colors.onSurfaceVariant
    override fun switchTrack(color: Color, on: Boolean) =
        Modifier.background(color, POINTED).frame(POINTED, if (on) metal else colors.onSurfaceVariant, 1.dp)

    /** Full when on, an outline when off. */
    override fun switchKnob(color: Color, on: Boolean) =
        if (on) Modifier.background(color, POINTED) else Modifier.frame(POINTED, color, 2.dp)

    override fun sliderTrack() = Modifier.background(colors.surfaceVariant, POINTED)
    override fun sliderFill(enabled: Boolean) = Modifier.background(if (enabled) dye.accent else colors.outline, POINTED)
    override fun sliderKnob(enabled: Boolean) = Modifier
        .background(card, POINTED)
        .frame(POINTED, if (enabled) dye.accent else colors.outline, 2.dp)
        .drawBehind { lozenge(center, 5.dp.toPx(), if (enabled) dye.accent else colors.outline) }

    override fun progressTrack() = Modifier.background(colors.surfaceVariant)
    override val roundBars get() = false

    /** The bar between two fine lines. */
    override val meterHeight get() = 11.dp
    override fun meter(fraction: Float, color: Color) = Modifier.drawBehind {
        val line = 0.75.dp.toPx()
        val room = 2.5.dp.toPx()
        drawRect(metal, size = size.copy(height = line))
        drawRect(metal, Offset(0f, size.height - line), size.copy(height = line))
        val bar = Size(size.width, size.height - room * 2)
        drawRect(colors.surfaceVariant, Offset(0f, room), bar)
        drawRect(color, Offset(0f, room), bar.copy(width = size.width * fraction.coerceIn(0f, 1f)))
    }

    override fun field(shape: Shape, edge: Color?) = Modifier
        .background(if (dark) colors.background else Color.White, KEY)
        .frame(KEY, edge ?: metal, if (edge != null) 2.dp else 1.dp)

    override fun dialogEdge(shape: Shape) = Modifier.frame(shape, metal, 1.5.dp).frame(shape, metal, 0.75.dp, inset = 4.dp)
    override fun menuEdge(shape: Shape) = Modifier.drawWithContent {
        drawContent()
        drawOutline(shape.createOutline(size, layoutDirection, this), metal, style = Stroke(1.5.dp.toPx()))
    }
    override fun sheetEdge(shape: Shape) = Modifier.drawBehind {
        drawOutline(shape.createOutline(size, layoutDirection, this), metal, style = Stroke(1.5.dp.toPx()))
    }
    override fun sheetHandle() = Modifier.drawBehind { lozenge(center, 4.dp.toPx(), metal) }

    override fun pill(color: Color) =
        Modifier.background(color.copy(alpha = if (dark) 0.20f else 0.14f), POINTED).frame(POINTED, color.copy(alpha = 0.6f), 0.75.dp)
    override val pillStart get() = 9.dp
    override val pillEnd get() = 11.dp
    override fun badge(own: Shape): Shape = LARGE_KEY
    override fun chosenDay(shape: Shape) = Modifier.background(tint, KEY)
    override fun swatch(color: Color, chosen: Boolean) = Modifier.background(color, POINTED).frame(POINTED, metal, 1.dp)

    companion object {
        private const val METAL = 0
        private const val WORDS = 1
        private const val PAGE = 2
        private const val CARD_FACE = 3

        private val Night = Color(0xFF12110E)
        private val Ivory = Color(0xFFFDFAF2)

        /** Gold on black lacquer, or bronze on ivory. */
        val Gold = Dyes(
            light = Dye(Color(0xFFD2A646), Color(0xFF17130A), tones(0xFFAE842B, 0xFF735212, 0xFFF1E9D5, 0xFFFDFAF2)),
            dark = Dye(Color(0xFFD9B45B), Color(0xFF17130A), tones(0xFFC9A24C, 0xFFE2C378, 0xFF090806, 0xFF13110D)),
            second = Night,
        )

        /** Green lacquer with gold lines. */
        val Emerald = Dyes(
            light = Dye(Color(0xFF0B6B4F), Color(0xFFFFF8E3), tones(0xFFAE842B, 0xFF0A5A43, 0xFFE9EFE2, 0xFFFBFCF5)),
            dark = Dye(Color(0xFF17795A), Color(0xFFFFF8E3), tones(0xFFC9A24C, 0xFFE2C378, 0xFF030C08, 0xFF08170F)),
            second = Color(0xFFC9A24C),
        )

        /** Blue lacquer with silver lines. */
        val Sapphire = Dyes(
            light = Dye(Color(0xFF274690), Color.White, tones(0xFF7C88A3, 0xFF213C7D, 0xFFE6EAF2, 0xFFFAFBFE)),
            dark = Dye(Color(0xFF3558AC), Color.White, tones(0xFFA3AEC6, 0xFFCCD6EA, 0xFF04070F, 0xFF0A1020)),
            second = Color(0xFFB9C2D4),
        )

        /** The metal of the lines, the colour of titles, the page and the cards. */
        private fun tones(metal: Long, words: Long, page: Long, card: Long) = listOf(Color(metal), Color(words), Color(page), Color(card))

        private fun colors(dark: Boolean, dyes: Dyes): ColorScheme {
            val dye = dyes.of(dark)
            val card = dye.tones[CARD_FACE]
            val metal = dye.tones[METAL]
            val ink = if (dark) Color(0xFFF6EFDD) else Color(0xFF1C1913)
            return lookColors(
                dark = dark,
                page = dye.tones[PAGE],
                card = card,
                slab = if (dark) Color.White.copy(alpha = 0.04f).compositeOver(card) else card,
                ink = ink,
                muted = if (dark) Color(0xFFC6BDA7) else Color(0xFF5A5344),
                accentInk = dye.tones[WORDS],
                onAccentInk = if (dark) Night else Ivory,
                dye = dye,
                chosen = dye.accent.copy(alpha = if (dark) 0.30f else 0.20f).compositeOver(card),
                onChosen = ink,
                track = ink.copy(alpha = if (dark) 0.16f else 0.12f).compositeOver(card),
                line = metal.copy(alpha = 0.45f).compositeOver(card),
                inverseAccent = dyes.of(!dark).tones[WORDS],
            )
        }

        /** Large figures are thin, as on the clocks of the time; the display face is for the titles of screens only. */
        private val Type = lookTypography(
            Faces.Jost,
            scale = 1.03f,
            heads = { it.copy(fontWeight = FontWeight.Light, letterSpacing = 0.em) },
            titles = { it.copy(fontWeight = FontWeight.Medium) },
            // Jost with tabular figures runs wider than Roboto; without Material's spacing the narrow tiles hold it.
            bodies = { it.copy(letterSpacing = 0.em) },
            labels = { it.copy(letterSpacing = 0.01.em) },
        ).let { it.copy(headlineSmall = it.headlineSmall.copy(fontWeight = FontWeight.Normal)) }
        private val Screen = Type.titleLarge.copy(fontFamily = Faces.Limelight, fontWeight = FontWeight.Normal, fontSize = 25.sp)
        private val Page = Screen.copy(fontSize = 19.sp)
        private val Group = Screen.copy(fontSize = 17.sp)
        private val CardTitle = Type.titleSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.03.em)

        private val CARD = Stepped(8.dp)
        private val KEY = CutCornerShape(6.dp)
        private val LARGE_KEY = CutCornerShape(10.dp)
        private val THUMB = CutCornerShape(4.dp)

        /** Corners cut to a point: a lozenge when square, a long hexagon when wide. */
        private val POINTED = CutCornerShape(percent = 50)
        private val Corners = Shapes(
            extraSmall = Stepped(4.dp),
            small = Stepped(6.dp),
            medium = CARD,
            large = Stepped(12.dp),
            extraLarge = Stepped(16.dp),
        )
        private val FAN = 32.dp
        private const val RINGS = 4
        private const val RAYS = 9
        private val SOLID = setOf(KeyRole.FILLED, KeyRole.FLOATING)
    }
}

/** Corners that go down in two equal steps, each corner taking its size's square. */
internal class Stepped(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) :
    CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {
    constructor(corner: Dp) : this(CornerSize(corner), CornerSize(corner), CornerSize(corner), CornerSize(corner))

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) =
        Stepped(topStart, topEnd, bottomEnd, bottomStart)

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline = Outline.Generic(
        Path().apply {
            val (w, h) = size
            moveTo(0f, topStart)
            lineTo(topStart / 2, topStart)
            lineTo(topStart / 2, topStart / 2)
            lineTo(topStart, topStart / 2)
            lineTo(topStart, 0f)
            lineTo(w - topEnd, 0f)
            lineTo(w - topEnd, topEnd / 2)
            lineTo(w - topEnd / 2, topEnd / 2)
            lineTo(w - topEnd / 2, topEnd)
            lineTo(w, topEnd)
            lineTo(w, h - bottomEnd)
            lineTo(w - bottomEnd / 2, h - bottomEnd)
            lineTo(w - bottomEnd / 2, h - bottomEnd / 2)
            lineTo(w - bottomEnd, h - bottomEnd / 2)
            lineTo(w - bottomEnd, h)
            lineTo(bottomStart, h)
            lineTo(bottomStart, h - bottomStart / 2)
            lineTo(bottomStart / 2, h - bottomStart / 2)
            lineTo(bottomStart / 2, h - bottomStart)
            lineTo(0f, h - bottomStart)
            close()
        },
    )
}
