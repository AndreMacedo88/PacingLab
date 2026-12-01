package app.pacinglab.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.pacinglab.core.designsystem.theme.LocalDepth
import app.pacinglab.core.designsystem.theme.bevel
import app.pacinglab.core.designsystem.theme.rim

/**
 * A dialog with the slots of Material's AlertDialog, and its size. With physical controls it is a slab: its edge lit
 * from the top left (a dialog's window ends at its edge, so a shadow under it would be cut off) and its actions keys
 * ([DialogButton]); flat, it is Material's dialog.
 */
@Composable
fun SlabDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    if (LocalDepth.current.controls) {
        PhysicalDialog(onDismissRequest, confirmButton, modifier, dismissButton, title, text)
    } else {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            modifier = modifier,
            dismissButton = dismissButton,
            title = title,
            text = text,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhysicalDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    BasicAlertDialog(onDismissRequest = onDismissRequest, modifier = modifier) {
        DialogSlab(AlertDialogDefaults.shape, AlertDialogDefaults.containerColor) {
            // Laid out as Material's AlertDialog lays out its slots.
            Column(Modifier.padding(24.dp)) {
                if (title != null) {
                    CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.titleContentColor) {
                        ProvideTextStyle(MaterialTheme.typography.headlineSmall) { title() }
                    }
                    Spacer(Modifier.height(16.dp))
                }
                if (text != null) {
                    CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.textContentColor) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                            Box(Modifier.weight(1f, fill = false)) { text() }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
                DialogButtons(confirmButton, dismissButton, Modifier.align(Alignment.End))
            }
        }
    }
}

/**
 * Material's date picker in a dialog, its slots and size; with physical controls the dialog is a slab like
 * [SlabDialog], with keys for its actions. The calendar itself stays Material's.
 */
@Composable
fun SlabDatePickerDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalDepth.current.controls) {
        PhysicalDatePickerDialog(onDismissRequest, confirmButton, modifier, dismissButton, content)
    } else {
        DatePickerDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            modifier = modifier,
            dismissButton = dismissButton,
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhysicalDatePickerDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier.wrapContentHeight(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        // Material's date picker dialog is 360 dp wide and at most 568 dp tall.
        DialogSlab(
            DatePickerDefaults.shape,
            DatePickerDefaults.colors().containerColor,
            Modifier.requiredWidth(DATE_PICKER_WIDTH).heightIn(max = DATE_PICKER_HEIGHT),
        ) {
            Column(verticalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.weight(1f, fill = false)) { this@Column.content() }
                DialogButtons(confirmButton, dismissButton, Modifier.align(Alignment.End).padding(end = 16.dp, bottom = 12.dp))
            }
        }
    }
}

/**
 * An action of a dialog: Material's text button when flat; with physical controls a key, in the secondary colour for
 * the [main] action and plain for the others.
 */
@Composable
fun DialogButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    main: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    when {
        !LocalDepth.current.controls -> TextButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
        main -> TonalKeyButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
        else -> OutlinedKeyButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
    }
}

/** The actions at the end of a dialog, the dismissing one first, wrapping onto a second line when they do not fit. */
@Composable
private fun DialogButtons(confirmButton: @Composable () -> Unit, dismissButton: @Composable (() -> Unit)?, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        dismissButton?.invoke()
        confirmButton()
    }
}

/**
 * The panel of a physical dialog: [color] cut to [shape], and over what it holds the light along its edge, so that
 * nothing drawn inside covers it. Keys on it take the dialog's key colour ([app.pacinglab.core.designsystem.theme.Depth.onDialog]).
 */
@Composable
internal fun DialogSlab(shape: Shape, color: Color, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val depth = LocalDepth.current
    Box(modifier.clip(shape).background(color)) {
        CompositionLocalProvider(LocalDepth provides depth.onDialog()) { content() }
        Box(Modifier.matchParentSize().bevel(shape, depth, DIALOG_HEIGHT).rim(shape, depth))
    }
}

/** How high a dialog stands from the page, in the light along its edge. */
private val DIALOG_HEIGHT = 6.dp
private val DATE_PICKER_WIDTH = 360.dp
private val DATE_PICKER_HEIGHT = 568.dp
