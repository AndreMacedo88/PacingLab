package app.pacinglab.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pacinglab.core.designsystem.R
import app.pacinglab.core.designsystem.icon.PacingLabIcons
import app.pacinglab.core.designsystem.math.MathEquation
import app.pacinglab.core.designsystem.math.inlineMath
import app.pacinglab.core.designsystem.theme.CardKind
import app.pacinglab.core.designsystem.theme.LocalLook

/**
 * The title row of a card, with an info button at the end when [info] is given. The row is always
 * 48 dp tall, the size of the button's touch target, so cards line up with and without one; cards
 * using it should leave only a small top padding.
 *
 * @param info the explanation shown in a dialog, in the light structure [InfoText] understands.
 * @param advanced the mathematics behind it, folded away under "Advanced info" at the end of the dialog.
 */
@Composable
fun CardHeader(title: String, modifier: Modifier = Modifier, info: String? = null, advanced: String? = null) {
    val look = LocalLook.current
    val frame = LocalCardFrame.current
    val kind = frame?.kind ?: CardKind.PLAIN
    val height = look.cardTitleHeight
    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = if (frame != null) look.cardTitleRoom(kind) else 0.dp)
            .heightIn(min = height)
            .cardTitleRow(frame),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            Text(text = title, style = look.cardTitle, color = look.cardTitleInk(kind), modifier = look.cardTitlePatch())
        }
        if (info != null) {
            // Shifted outwards so that the glyph, not its touch target, lines up with the card's padding. In a lower
            // title row the target keeps its size and reaches over the row's edges.
            Box(Modifier.offset(x = 12.dp).size(width = 48.dp, height = height), contentAlignment = Alignment.Center) {
                InfoButton(title, info, Modifier.wrapContentSize(unbounded = true), advanced, tint = look.cardIconInk(kind))
            }
        }
    }
}

/** A small "i" that opens a dialog with [text] under [title], and [advanced] folded away at its end. */
@Composable
fun InfoButton(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    advanced: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { open = true }, modifier = modifier) {
        Icon(
            painter = painterResource(PacingLabIcons.Info),
            contentDescription = stringResource(R.string.info_about, title),
            tint = tint,
            modifier = Modifier.size(20.dp).then(LocalLook.current.cardIconPatch()),
        )
    }
    if (open) InfoDialog(title = title, text = text, advanced = advanced, onDismiss = { open = false })
}

/**
 * The explanation of a card. With physical controls the dialog is a slab standing up from the page, its edge lit
 * from the top left, closed with a key; flat, it is Material's dialog with a text button.
 */
@Composable
fun InfoDialog(title: String, text: String, onDismiss: () -> Unit, modifier: Modifier = Modifier, advanced: String? = null) {
    if (LocalLook.current.controls) {
        PhysicalInfoDialog(title = title, text = text, onDismiss = onDismiss, modifier = modifier, advanced = advanced)
    } else {
        FlatInfoDialog(title = title, text = text, onDismiss = onDismiss, modifier = modifier, advanced = advanced)
    }
}

@Composable
private fun FlatInfoDialog(title: String, text: String, onDismiss: () -> Unit, modifier: Modifier = Modifier, advanced: String? = null) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.info_close)) } },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                InfoText(text)
                if (advanced != null) AdvancedInfo(advanced)
            }
        },
        modifier = modifier,
    )
}

/**
 * Material's dialog drawn as a slab ([DialogSlab]): the same size, colours and type. Title and text scroll together
 * under a key that floats at the bottom right to close it, so that the text runs on to the dialog's edge instead of
 * stopping at a line above the button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhysicalInfoDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    advanced: String? = null,
) {
    BasicAlertDialog(onDismissRequest = onDismiss, modifier = modifier) {
        DialogSlab(AlertDialogDefaults.shape, AlertDialogDefaults.containerColor) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = CLOSE_ROOM),
            ) {
                ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                    Text(title, color = AlertDialogDefaults.titleContentColor)
                }
                Spacer(Modifier.height(16.dp))
                CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.textContentColor) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                        InfoText(text)
                        if (advanced != null) AdvancedInfo(advanced)
                    }
                }
            }
            TonalKeyButton(onClick = onDismiss, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 16.dp)) {
                Text(stringResource(R.string.info_close))
            }
        }
    }
}

/**
 * The mathematics of a card, closed until asked for, so that the plain explanation stays short. With physical
 * controls the switch to open it is a key that stays pressed in while it is open.
 */
@Composable
fun AdvancedInfo(text: String, modifier: Modifier = Modifier, initiallyOpen: Boolean = false) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    val clickLabel = stringResource(if (open) R.string.info_advanced_hide else R.string.info_advanced_show)
    Column(modifier.padding(top = 12.dp)) {
        if (LocalLook.current.controls) {
            FoldKey(open = open, onToggle = { open = !open }, clickLabel = clickLabel) { AdvancedLabel(open) }
            if (open) Spacer(Modifier.height(12.dp))
        } else {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClickLabel = clickLabel) { open = !open },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) { AdvancedLabel(open) }
            }
        }
        if (open) InfoText(text)
    }
}

@Composable
private fun RowScope.AdvancedLabel(open: Boolean) {
    Text(
        text = stringResource(R.string.info_advanced),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.weight(1f),
    )
    Icon(
        painter = painterResource(PacingLabIcons.ChevronRight),
        contentDescription = null,
        modifier = Modifier.size(20.dp).rotate(if (open) -90f else 90f),
    )
}

/**
 * An explanation laid out in blocks separated by blank lines. A block starting with "# " is a small
 * heading; lines starting with "- " are bullet points; a line between "$$" marks is a displayed formula;
 * anything else is a paragraph. Text between single dollar signs is set as inline mathematics. Formulas
 * are written in the TeX subset [MathParser] reads.
 */
@Composable
fun InfoText(text: String, modifier: Modifier = Modifier) {
    val blocks = remember(text) { InfoBlock.parse(text) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (block in blocks) {
            when (block) {
                is InfoBlock.Heading -> Text(
                    text = inlineMath(block.text),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 6.dp),
                )

                is InfoBlock.Paragraph -> Text(inlineMath(block.text), style = MaterialTheme.typography.bodyMedium)

                is InfoBlock.Equation -> MathEquation(block.source, fontSize = EQUATION_SIZE)

                is InfoBlock.Bullets -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (item in block.items) {
                        Row {
                            Text("\u2022", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(16.dp))
                            Text(inlineMath(item), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** The pieces of an [InfoText]. */
sealed interface InfoBlock {
    data class Heading(val text: String) : InfoBlock

    data class Paragraph(val text: String) : InfoBlock

    data class Bullets(val items: List<String>) : InfoBlock

    /** A displayed formula in TeX notation. */
    data class Equation(val source: String) : InfoBlock

    companion object {
        /** Blocks are separated by blank lines; within a block, a paragraph may lead into bullet points. */
        fun parse(text: String): List<InfoBlock> {
            val blocks = mutableListOf<InfoBlock>()
            val paragraph = mutableListOf<String>()
            val bullets = mutableListOf<String>()
            fun flush() {
                if (paragraph.isNotEmpty()) blocks += Paragraph(paragraph.joinToString(" "))
                if (bullets.isNotEmpty()) blocks += Bullets(bullets.toList())
                paragraph.clear()
                bullets.clear()
            }
            for (block in text.trim().split(Regex("\\n\\s*\\n"))) {
                for (line in block.lines().map { it.trim() }.filter { it.isNotEmpty() }) {
                    when {
                        line.startsWith("$$") && line.endsWith("$$") && line.length >= 4 -> {
                            flush()
                            blocks += Equation(line.removePrefix("$$").removeSuffix("$$").trim())
                        }

                        line.startsWith("# ") -> {
                            flush()
                            blocks += Heading(line.removePrefix("# "))
                        }

                        line.startsWith("- ") -> {
                            if (paragraph.isNotEmpty()) blocks += Paragraph(paragraph.joinToString(" ")).also { paragraph.clear() }
                            bullets += line.removePrefix("- ")
                        }

                        else -> {
                            if (bullets.isNotEmpty()) blocks += Bullets(bullets.toList()).also { bullets.clear() }
                            paragraph += line
                        }
                    }
                }
                flush()
            }
            return blocks
        }
    }
}

private val EQUATION_SIZE = 15.sp

/** Room under the text for the floating close key: 16 dp under it, 48 dp for the key and 16 dp above it. */
private val CLOSE_ROOM = 80.dp
