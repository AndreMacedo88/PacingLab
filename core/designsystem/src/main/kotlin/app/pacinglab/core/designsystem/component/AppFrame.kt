package app.pacinglab.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import app.pacinglab.core.designsystem.theme.LocalLook

/**
 * The frame around every screen of the app: the bar with its tabs at the bottom and short messages above it. Screens
 * end above the bar, or run on under it where the design theme floats it over them; they then keep [barRoom] free at
 * their end. Each screen draws its own app bar and handles the status bar itself.
 *
 * @param showBar whether the bar is there; a few screens need the whole height.
 */
@Composable
fun AppFrame(
    showBar: Boolean,
    bar: @Composable () -> Unit,
    snackbarHost: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    val margin = LocalLook.current.barMargin
    if (margin == null) {
        DockedFrame(showBar, bar, snackbarHost, modifier, content)
    } else {
        FloatingFrame(showBar, margin, bar, snackbarHost, modifier, content)
    }
}

@Composable
private fun DockedFrame(
    showBar: Boolean,
    bar: @Composable () -> Unit,
    snackbarHost: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = snackbarHost,
        // The frame only reserves space for the bar.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = { if (showBar) bar() },
        content = content,
    )
}

@Composable
private fun FloatingFrame(
    showBar: Boolean,
    margin: Dp,
    bar: @Composable () -> Unit,
    snackbarHost: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    val look = LocalLook.current
    val screens = rememberGraphicsLayer()
    val system = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val room = if (showBar) look.barHeight + margin * 2 + system else 0.dp
    CompositionLocalProvider(LocalContentColor provides look.colors.onBackground) {
        Box(modifier.fillMaxSize().background(look.colors.background)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        screens.record { this@drawWithContent.drawContent() }
                        drawLayer(screens)
                    }
                    // The room for the bar covers the system's bar too, so the screens add nothing for it.
                    .consumeWindowInsets(PaddingValues(bottom = if (showBar) system else 0.dp)),
            ) {
                CompositionLocalProvider(LocalBarRoom provides room) { content(PaddingValues(0.dp)) }
            }
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = if (showBar) room else system)) { snackbarHost() }
            if (showBar) {
                Box(Modifier.align(Alignment.BottomCenter)) {
                    CompositionLocalProvider(LocalBackdrop provides screens) { bar() }
                }
            }
        }
    }
}

/** What lies behind the floating bar, for the bar to blur. */
internal val LocalBackdrop = staticCompositionLocalOf<GraphicsLayer?> { null }

/** Draws the part of [backdrop] that lies behind this element, blurred. The backdrop fills the window from its corner. */
internal fun Modifier.blurred(backdrop: GraphicsLayer): Modifier = this then BlurredElement(backdrop)

private data class BlurredElement(private val backdrop: GraphicsLayer) : ModifierNodeElement<BlurredNode>() {
    override fun create() = BlurredNode(backdrop)

    override fun update(node: BlurredNode) {
        node.backdrop = backdrop
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "blurred"
    }
}

private class BlurredNode(var backdrop: GraphicsLayer) :
    Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode {
    private var glass: GraphicsLayer? = null
    private var place = Offset.Zero

    override fun onAttach() {
        glass = requireGraphicsContext().createGraphicsLayer()
    }

    override fun onDetach() {
        glass?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        glass = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val now = coordinates.positionInRoot()
        if (now != place) {
            place = now
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        glass?.let { glass ->
            val radius = BLUR.toPx()
            glass.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            glass.record(size = size.toIntSize()) { translate(-place.x, -place.y) { drawLayer(backdrop) } }
            drawLayer(glass)
        }
        drawContent()
    }
}

private val BLUR = 18.dp
