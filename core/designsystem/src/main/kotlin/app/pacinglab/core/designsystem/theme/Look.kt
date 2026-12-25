package app.pacinglab.core.designsystem.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** The design themes, each a complete look of its own with its own colours to choose from ([ThemePalette]). */
enum class DesignTheme {
    /** Keys, grooves and cards lit from the top left: the app's own look, and its default. */
    TACTILE,

    /** The Swiss poster: a grid of rules, very large figures, one strong colour. */
    SWISS,

    /** Neubrutalism: thick outlines, hard shadows, flat bright colour. */
    BRUTAL,

    /** Panes of frosted glass over a soft field of colour. */
    GLASS,

    /** A terminal: one typeface of equal widths, frames of single lines, inverse video. */
    CONSOLE,

    /** Frutiger Aero: sky, gloss and gel buttons. */
    AERO,

    /** Two inks printed on paper, a little out of register. */
    RISO,

    /** A measuring instrument: matt housing, keys with a lamp, charts on dark screens. */
    INSTRUMENT,

    /** Art Deco: stepped corners, fine double lines, metal on lacquer. */
    DECO,
}

/** What a key is for, which decides its shape and how strongly it speaks. */
enum class KeyRole {
    /** One answer in a row of them, such as a rating. */
    ANSWER,

    /** One of a screen's views under the app bar. */
    TAB,

    /** One part of a session, in tabs that scroll sideways. */
    PART,

    /** One of the app's tabs, in the bar at the bottom. */
    PLACE,

    /** The main action of a screen or card. */
    FILLED,

    /** A secondary action that should still be seen. */
    TONAL,

    /** A lesser action. */
    PLAIN,

    /** A chip that is on or off. */
    CHIP,

    /** A chip that scrolls to a part of the screen. */
    JUMP,

    /** Opens and closes a section under it. */
    FOLD,

    /** An arrow that steps to the next or previous period. */
    STEP,

    /** A page's main action, floating over it. */
    FLOATING,
}

/**
 * A key as it is now. [index] of [count] places it among its neighbours, for a look that joins them.
 *
 * @property chosen it is the answer, the tab or the open section.
 */
@Immutable
data class KeyState(
    val role: KeyRole,
    val chosen: Boolean = false,
    val pressed: Boolean = false,
    val enabled: Boolean = true,
    val index: Int = 0,
    val count: Int = 1,
) {
    /** Whether it is held down: chosen, under a finger, or not to be used. */
    val down: Boolean get() = chosen || pressed || !enabled
}

/** What a card is, which decides how much it stands out. */
enum class CardKind {
    PLAIN,

    /** The card that answers the screen's question. */
    HERO,

    /** One measure in a row of them. */
    TILE,

    /** Something that needs the athlete, such as missing access. */
    NOTICE,

    /** A card being dragged to another place. */
    LIFTED,
}

/**
 * A card to draw.
 *
 * @property nested it lies on another card, as the vitals' tiles do.
 * @property header where the card's title row lies in it, for looks that draw around the title; null without a title.
 */
@Immutable
class CardPlace(val kind: CardKind, val nested: Boolean, val header: () -> Rect?)

/**
 * How a design theme draws. The controls and the page frames of the design system keep their layout in every look and
 * ask the look for colours, shapes, type and how each surface is drawn, so that a theme lives in one file and no
 * screen knows which one is on.
 *
 * Three things stay the same in every look because they carry meaning: the colours of charts, zones, pace, sleep
 * stages and states ([chartColors], [zoneColors], [paceColors], [StatusColors]), the order and place of what is on a
 * screen, and that a chosen state shows in fill, weight or outline and never in depth alone.
 *
 * @property colors Material's colour roles in this look, for text, lines and the few Material parts used as they are.
 *   `primary` is the accent as a colour of text and lines, `surfaceContainerLow` the plain colour of a card (charts
 *   ring their dots in it), `secondaryContainer` the fill of small chosen things.
 */
@Immutable
abstract class Look internal constructor(
    val dark: Boolean,
    val colors: ColorScheme,
    val typography: Typography,
    val shapes: Shapes = Shapes(),
) {
    /** Whether controls are the app's own; false for the one look that uses Material's components as they are. */
    open val controls: Boolean get() = true

    /** The accent as a fill, and what is written on it. */
    open val accent: Color get() = colors.primary
    open val onAccent: Color get() = colors.onPrimary

    // The page and its frame.

    /** Whether the look draws the page itself, in [page], rather than leaving it to Material's plain colour. */
    open val drawsPage: Boolean get() = true

    /** What lies behind a whole screen. */
    open fun page(): Modifier = Modifier

    /** A quiet surface for text and charts that stand on the page without a card; nothing where the page is quiet. */
    open fun sheet(): Modifier = Modifier

    /** Behind the tabs under an app bar. */
    internal open fun tabStrip(): Modifier = Modifier

    /** The title of a tab of the app, of a page opened on top, and of a group of cards. */
    open val screenTitle: TextStyle get() = typography.titleLarge
    open val pageTitle: TextStyle get() = typography.titleLarge
    open val groupTitle: TextStyle get() = typography.titleMedium
    open val titleInk: Color get() = colors.onSurface

    // Cards.

    /** The fill of a card that Material draws; null when the look draws its cards itself in [card]. */
    internal open fun cardFill(kind: CardKind): Color? = null
    internal open fun cardBorder(kind: CardKind): BorderStroke? = null

    /** Draws a card: its shadow, face and edge. */
    internal open fun card(place: CardPlace): Modifier = Modifier

    /** The card of a dashboard standing up, and the light on its edge, where these belong to its wrapper. */
    internal open val standingCards: Boolean get() = false
    internal open fun standing(): Modifier = Modifier

    /** The rounding of cards, also of the outline that flashes around one. */
    internal open val cardCorner: Dp get() = 12.dp

    /** Whether a card has sides; without them its content runs out to its edges. */
    open fun hasSides(kind: CardKind): Boolean = true

    /** The title row of a card. */
    internal open val cardTitle: TextStyle get() = typography.titleSmall
    internal open fun cardTitleInk(kind: CardKind): Color = colors.primary
    internal open fun cardIconInk(kind: CardKind): Color = colors.onSurfaceVariant
    internal open val cardTitleHeight: Dp get() = 48.dp

    /** The room under a title that the look sets on a band of its own. */
    internal open fun cardTitleRoom(kind: CardKind): Dp = 0.dp

    /** Behind the words of a card's title, where they interrupt the card's edge. */
    internal open fun cardTitlePatch(): Modifier = Modifier
    internal open fun cardIconPatch(): Modifier = Modifier

    // Charts.

    /** What a chart sees around it where the look sets its charts into dark screens; null where they stand on the card. */
    internal open val screen: Look? get() = null

    /** Draws such a screen. */
    internal open fun screenFace(): Modifier = Modifier

    // Keys.

    internal abstract fun keyFace(key: KeyState): Color
    internal abstract fun keyInk(key: KeyState): Color
    internal open fun keyWeight(key: KeyState): FontWeight = if (key.chosen) FontWeight.Bold else FontWeight.Medium

    /** Draws a key in [face], [down] from 0 (standing up) to 1 (held down). */
    internal abstract fun key(key: KeyState, face: Color, down: Float): Modifier

    /** How far a key's words move with it when it is held down. */
    internal open fun keyShift(key: KeyState): DpOffset = DpOffset.Zero

    /** The gap between the keys of a row that asks for [gap]. */
    internal open fun keyGap(gap: Dp): Dp = gap
    internal open val tabGap: Dp get() = 10.dp

    /** The quiet second line in the tab of a session's part. */
    open fun partDetailInk(chosen: Boolean): Color = if (chosen) keyInk(KeyState(KeyRole.PART, chosen = true)) else colors.onSurfaceVariant

    // The bar at the bottom of the app.

    internal open fun bar(): Modifier = Modifier
    internal open val barHeight: Dp get() = 80.dp
    internal open val barKeyHeight: Dp get() = 62.dp
    internal open val barKeyGap: Dp get() = 8.dp

    /** The room around a bar that floats over the screens; null for one they end above. */
    open val barMargin: Dp? get() = null
    internal open val barShape: Shape get() = RectangleShape

    // A choice of what to show: a thumb in a track.

    internal abstract fun choiceTrack(): Modifier
    internal abstract fun choiceThumb(): Modifier
    internal open val choiceInset: Dp get() = 0.dp
    internal abstract fun choiceInk(chosen: Boolean): Color
    internal open fun choiceWeight(chosen: Boolean): FontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium

    // Switches, sliders, progress and fields.

    internal abstract fun switchTrackColor(on: Boolean): Color
    internal abstract fun switchKnobColor(on: Boolean): Color
    internal abstract fun switchTrack(color: Color, on: Boolean): Modifier
    internal abstract fun switchKnob(color: Color, on: Boolean): Modifier
    internal abstract fun sliderTrack(): Modifier
    internal abstract fun sliderFill(enabled: Boolean): Modifier
    internal abstract fun sliderKnob(enabled: Boolean): Modifier

    /** The track of a progress bar, and what is drawn over the bar once it is filled. */
    internal abstract fun progressTrack(): Modifier
    internal open fun progressOver(): Modifier = Modifier
    internal open val roundBars: Boolean get() = true

    /** A score as a bar: its height, and how it is drawn; null for Material's thin line. */
    internal open val meterHeight: Dp? get() = null
    internal open fun meter(fraction: Float, color: Color): Modifier = Modifier

    /** The floor of a text field, with an [edge] while typing or when the value is wrong. */
    abstract fun field(shape: Shape, edge: Color?): Modifier

    // Dialogs, menus, sheets and messages.

    /** The look on a dialog, whose surface can differ from a card's. */
    internal open fun onDialog(): Look = this

    /** Drawn over a dialog, a menu and a sheet, along their edge. */
    internal open fun dialogEdge(shape: Shape): Modifier = Modifier
    internal open fun menuEdge(shape: Shape): Modifier = Modifier
    internal open fun sheetEdge(shape: Shape): Modifier = Modifier
    internal open fun sheetHandle(): Modifier = Modifier
    internal open fun snackbar(shape: Shape): Modifier = Modifier

    // Small things on the screens.

    /** A card lifted [height] off its list while it is dragged. */
    internal open fun lifted(shape: Shape, height: Dp): Modifier = Modifier

    /** A label for a state, tinted in the state's [color]. */
    internal open fun pill(color: Color): Modifier = Modifier
    internal open val pillStart: Dp get() = 6.dp
    internal open val pillEnd: Dp get() = 10.dp

    /** The shape of a badge that holds an icon, which is [own] where the look has no opinion. */
    open fun badge(own: Shape): Shape = own

    /** The shape of a map among a card's charts. */
    open val mapShape: Shape get() = RoundedCornerShape(12.dp)

    /** The day picked in a calendar. */
    open fun chosenDay(shape: Shape): Modifier = Modifier

    /** A colour to choose, [chosen] or not. */
    abstract fun swatch(color: Color, chosen: Boolean): Modifier
}

/** The look in use; Tactile's flat one outside [PacingLabTheme]. */
val LocalLook = staticCompositionLocalOf<Look> { Tactile.of(IndigoLight, dark = false, Physicality.FLAT) }

/** Whether the app is dark now, for colours that carry meaning and have a set for each. */
@Composable
@ReadOnlyComposable
fun isDark(): Boolean = LocalLook.current.dark
