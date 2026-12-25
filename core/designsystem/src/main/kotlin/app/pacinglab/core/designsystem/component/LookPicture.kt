package app.pacinglab.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.pacinglab.core.designsystem.icon.PacingLabIcons
import app.pacinglab.core.designsystem.theme.CardKind
import app.pacinglab.core.designsystem.theme.KeyRole
import app.pacinglab.core.designsystem.theme.KeyState
import app.pacinglab.core.designsystem.theme.LocalLook
import app.pacinglab.core.designsystem.theme.PacingLabTheme
import app.pacinglab.core.designsystem.theme.Physicality
import app.pacinglab.core.designsystem.theme.StatusColors
import app.pacinglab.core.designsystem.theme.ThemePalette

/**
 * A screen of the app in small, in the look of [palette]: its page, title, a card with a score, two keys and the bar.
 * They are the real surfaces and keys at a smaller scale, so the picture shows what choosing it gives. Nothing in it
 * can be pressed.
 */
@Composable
fun LookPicture(palette: ThemePalette, dark: Boolean, physicality: Physicality, chosen: Boolean, modifier: Modifier = Modifier) {
    val around = LocalLook.current
    val shape = RoundedCornerShape(FRAME_CORNER)
    val frame = if (chosen) {
        Modifier.border(3.dp, around.colors.onSurface, shape)
    } else {
        Modifier.border(1.dp, around.colors.outlineVariant, shape)
    }
    val density = LocalDensity.current
    Box(modifier.then(frame).padding(5.dp).clip(RoundedCornerShape(FRAME_CORNER - 4.dp)).clearAndSetSemantics {}) {
        CompositionLocalProvider(
            LocalDensity provides Density(density.density * SCALE, fontScale = 1f),
            LocalCardFrame provides null,
        ) {
            PacingLabTheme(darkTheme = dark, palette = palette, physicality = physicality) { SmallScreen(Modifier.fillMaxSize()) }
        }
    }
}

@Composable
private fun SmallScreen(modifier: Modifier = Modifier) {
    val look = LocalLook.current
    Box(modifier.background(look.colors.background).then(look.page())) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Aa", style = look.screenTitle, color = look.titleInk, maxLines = 1)
            ThemedCard(Modifier.fillMaxWidth(), CardKind.HERO) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("83", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                    Meter(0.83f, StatusColors.Good)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(look.keyGap(8.dp))) {
                repeat(3) { Key(KeyState(KeyRole.ANSWER, chosen = it == 1, index = it, count = 3), Modifier.weight(1f).height(36.dp)) {} }
            }
        }
        SmallBar(Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun SmallBar(modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val margin = look.barMargin
    Row(
        modifier
            .fillMaxWidth()
            .then(if (margin != null) Modifier.padding(margin) else Modifier)
            .then(if (look.controls) look.bar() else Modifier.background(look.colors.surfaceContainer))
            .height(56.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icons = listOf(PacingLabIcons.TodaySelected, PacingLabIcons.Training, PacingLabIcons.Body)
        icons.forEachIndexed { i, icon ->
            Key(
                KeyState(KeyRole.PLACE, chosen = i == 0, index = i, count = icons.size),
                Modifier.weight(1f).padding(horizontal = look.barKeyGap / 2).height(44.dp),
            ) { Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp)) }
        }
    }
}

private const val SCALE = 0.42f
private val FRAME_CORNER = 14.dp
