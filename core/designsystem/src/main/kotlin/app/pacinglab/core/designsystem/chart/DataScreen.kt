package app.pacinglab.core.designsystem.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import app.pacinglab.core.designsystem.theme.LocalLook
import app.pacinglab.core.designsystem.theme.Look

/**
 * What stands on a [DataScreen]. Every chart, map and legend is an extension of it, so that one drawn anywhere else does
 * not compile: in a theme that shows its charts on dark screens it would stand beside them on the bare card.
 */
@Immutable
sealed interface DataScreenScope

private data object Screen : DataScreenScope

/**
 * The place of a chart and its legend. Most themes draw them on the card itself, and this adds nothing. A theme can set
 * them into a dark screen instead ([Look.screen]); then the content gets that screen's look, so it takes the colours
 * for a dark background whether the app is light or dark. Read those colours inside [content], not before it.
 *
 * The screen reaches into the card's padding on both sides, so a chart is as wide as without it. Content that comes out
 * empty, such as a trend with a single value, leaves no screen behind.
 *
 * Bars within a line of text (a score, a share of a week) are no charts of their own and stay on the card.
 *
 * @param spacing between the parts on the screen; without one the parent's spacing holds.
 */
@Composable
fun DataScreen(spacing: Dp = 8.dp, content: @Composable DataScreenScope.() -> Unit) {
    val look = LocalLook.current
    val screen = look.screen
    if (screen == null) Bare(content) else Framed(look, screen, spacing, content)
}

/** A [DataScreen] without a frame that fills [modifier], for a map as large as the phone. */
@Composable
fun DataPage(modifier: Modifier = Modifier, content: @Composable DataScreenScope.() -> Unit) {
    val screen = LocalLook.current.screen
    if (screen == null) {
        Column(modifier) { Bare(content) }
    } else {
        Column(modifier.background(screen.colors.surface)) { InLook(screen, content) }
    }
}

@Composable
private fun Bare(content: @Composable DataScreenScope.() -> Unit) = Screen.content()

@Composable
private fun Framed(look: Look, screen: Look, spacing: Dp, content: @Composable DataScreenScope.() -> Unit) {
    Column(
        Modifier.reachingOut().then(look.screenFace()).padding(horizontal = SIDE, vertical = TOP),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) { InLook(screen, content) }
}

@Composable
private fun InLook(screen: Look, content: @Composable DataScreenScope.() -> Unit) {
    MaterialTheme(colorScheme = screen.colors, typography = screen.typography, shapes = screen.shapes) {
        CompositionLocalProvider(LocalLook provides screen, LocalContentColor provides screen.colors.onSurface) { Screen.content() }
    }
}

/** Lays the screen out wider than its room by its own padding, and not at all when nothing stands on it. */
private fun Modifier.reachingOut(): Modifier = layout { measurable, constraints ->
    val side = SIDE.roundToPx()
    val screen = measurable.measure(constraints.offset(horizontal = side * 2))
    if (screen.height <= 2 * TOP.roundToPx()) {
        layout(0, 0) {}
    } else {
        layout(screen.width - side * 2, screen.height) { screen.place(-side, 0) }
    }
}

private val SIDE = 8.dp
private val TOP = 8.dp
