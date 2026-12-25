package app.pacinglab.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.pacinglab.core.designsystem.theme.LocalLook

/** A score as a bar in the [color] of its level, filled up to [fraction] (0 to 1), as the design theme draws it. */
@Composable
fun Meter(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val height = look.meterHeight
    if (height == null) {
        LinearProgressIndicator(
            progress = { fraction },
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            drawStopIndicator = {},
            modifier = modifier.fillMaxWidth(),
        )
    } else {
        Box(modifier.fillMaxWidth().height(height).progressSemantics(fraction).then(look.meter(fraction, color)))
    }
}
