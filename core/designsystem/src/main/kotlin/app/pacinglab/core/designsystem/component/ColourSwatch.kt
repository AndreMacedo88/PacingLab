package app.pacinglab.core.designsystem.component

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.pacinglab.core.designsystem.theme.LocalLook

/**
 * A colour to choose, as the design theme draws its small keys; ringed when [chosen]. A [second] colour takes the half
 * below the diagonal.
 */
@Composable
fun ColourSwatch(color: Color, chosen: Boolean, modifier: Modifier = Modifier, second: Color? = null) {
    val look = LocalLook.current
    val shape = look.badge(CircleShape)
    val ring = when {
        chosen -> Modifier.border(3.dp, look.colors.onSurface, shape)
        look.controls -> Modifier
        else -> Modifier.border(1.dp, look.colors.outlineVariant, shape)
    }
    Box(modifier.size(48.dp).then(ring).padding(5.dp)) {
        Box(Modifier.matchParentSize().then(look.swatch(color, chosen)))
        if (second != null) {
            Box(Modifier.matchParentSize().clip(shape).clip(LOWER_HALF)) {
                Box(Modifier.matchParentSize().then(look.swatch(second, chosen)))
            }
        }
    }
}

/** Below the diagonal from the top right to the bottom left. */
private val LOWER_HALF = GenericShape { size, _ ->
    moveTo(size.width, 0f)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}
