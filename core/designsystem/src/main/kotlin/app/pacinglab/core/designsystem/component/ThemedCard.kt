package app.pacinglab.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import app.pacinglab.core.designsystem.theme.CardKind
import app.pacinglab.core.designsystem.theme.CardPlace
import app.pacinglab.core.designsystem.theme.LocalLook
import app.pacinglab.core.designsystem.theme.Look

/**
 * A card of the app, drawn by the design theme in use: Material's card in Tactile, a drawing of the theme's own in the
 * others. With [onClick] the whole card opens something.
 *
 * @param sidePadding the padding [content] keeps from the card's sides. A look whose cards have no sides lets the
 *   content take that room back, so that words, charts and the card's rule share one edge.
 */
@Composable
fun ThemedCard(
    modifier: Modifier = Modifier,
    kind: CardKind = CardKind.PLAIN,
    onClick: (() -> Unit)? = null,
    sidePadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val look = LocalLook.current
    val fill = look.cardFill(kind)
    if (fill != null) {
        MaterialCard(fill, kind, look, onClick, modifier, content)
    } else {
        DrawnCard(look, kind, onClick, sidePadding, modifier, content)
    }
}

@Composable
private fun MaterialCard(
    fill: Color,
    kind: CardKind,
    look: Look,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = fill)
    if (onClick == null) {
        Card(modifier = modifier, colors = colors, border = look.cardBorder(kind), content = content)
    } else {
        Card(onClick = onClick, modifier = modifier, colors = colors, border = look.cardBorder(kind), content = content)
    }
}

@Composable
private fun DrawnCard(
    look: Look,
    kind: CardKind,
    onClick: (() -> Unit)?,
    sidePadding: Dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val nested = LocalCardFrame.current != null
    val frame = remember(kind) { CardFrame(kind) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .onPlaced { frame.card = it }
            .then(look.card(CardPlace(kind, nested) { frame.header }))
            .then(if (onClick != null) Modifier.clickable(interaction, indication = null, onClick = onClick) else Modifier),
        propagateMinConstraints = true,
    ) {
        // The ripple keeps to the card's shape without cutting off what a look draws past it.
        if (onClick != null) {
            Box(Modifier.matchParentSize().clip(RoundedCornerShape(look.cardCorner)).indication(interaction, ripple()))
        }
        CompositionLocalProvider(LocalCardFrame provides frame, LocalContentColor provides look.colors.onSurface) {
            Column(if (look.hasSides(kind)) Modifier else Modifier.bleed(sidePadding), content = content)
        }
    }
}

/** What a card drawn by the look knows of itself, for its title: its kind, and where the title's row lies in it. */
internal class CardFrame(val kind: CardKind) {
    var card: LayoutCoordinates? = null
    var header by mutableStateOf<Rect?>(null)
}

/** The card around this one, when the look draws its cards itself. */
internal val LocalCardFrame = staticCompositionLocalOf<CardFrame?> { null }

/** Tells the card around it where this title row lies, so that the look can draw around the title. */
internal fun Modifier.cardTitleRow(frame: CardFrame?): Modifier = if (frame == null) {
    this
} else {
    onPlaced { row -> frame.header = frame.card?.takeIf { it.isAttached }?.localBoundingBoxOf(row, clipBounds = false) }
}

/** Lays the content out [by] wider on both sides than the room it is given. */
private fun Modifier.bleed(by: Dp): Modifier = layout { measurable, constraints ->
    val side = by.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = side * 2))
    layout(placeable.width - side * 2, placeable.height) { placeable.place(-side, 0) }
}
