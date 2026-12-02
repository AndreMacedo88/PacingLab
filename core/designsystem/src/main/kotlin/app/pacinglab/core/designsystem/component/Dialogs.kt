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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetState
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.pacinglab.core.designsystem.R
import app.pacinglab.core.designsystem.icon.PacingLabIcons
import app.pacinglab.core.designsystem.theme.LocalDepth
import app.pacinglab.core.designsystem.theme.bevel
import app.pacinglab.core.designsystem.theme.bevelOver
import app.pacinglab.core.designsystem.theme.raised
import app.pacinglab.core.designsystem.theme.rim
import app.pacinglab.core.designsystem.theme.sunken
import kotlinx.coroutines.launch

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

/**
 * A menu, such as a card's long-press actions: with physical controls a small slab lit along its edge like a dialog,
 * Material's menu otherwise.
 */
@Composable
fun SlabMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val depth = LocalDepth.current
    // Material paints the menu's background inside the modifier it is given, so the light goes over its content.
    val edge = if (depth.controls) Modifier.bevelOver(MenuDefaults.shape, depth, MENU_HEIGHT).rim(MenuDefaults.shape, depth) else Modifier
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.then(edge),
        offset = offset,
        content = content,
    )
}

/**
 * A sheet from the bottom of the screen: with physical controls its top edge catches the light like a dialog's and its
 * handle is a groove; Material's sheet otherwise.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlabBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalDepth.current.controls) {
        PhysicalSheet(onDismissRequest, sheetState, modifier, content)
    } else {
        ModalBottomSheet(onDismissRequest = onDismissRequest, modifier = modifier, sheetState = sheetState, content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhysicalSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val depth = LocalDepth.current
    val shape = BottomSheetDefaults.ExpandedShape
    val scope = rememberCoroutineScope()
    val insets = BottomSheetDefaults.windowInsets
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        // Material moves the sheet into place inside the modifier it is given, so light given there stays where the
        // sheet lies before it moves, across the screen's top. It goes on a column that fills the sheet instead, with
        // the window insets inside it.
        Column(Modifier.fillMaxWidth().bevelOver(shape, depth, DIALOG_HEIGHT).rim(shape, depth).windowInsetsPadding(insets)) {
            SheetGroove(
                onDismiss = {
                    scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismissRequest() }
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            content()
        }
    }
}

/**
 * The handle of a physical sheet: a short groove to take hold of, as tall as Material's handle with its margins. Screen
 * readers can close the sheet from it, as from Material's.
 */
@Composable
private fun SheetGroove(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val depth = LocalDepth.current
    val description = stringResource(R.string.sheet_handle)
    val dismissLabel = stringResource(R.string.sheet_dismiss)
    Box(
        modifier
            .padding(vertical = 21.dp)
            .semantics {
                contentDescription = description
                dismiss(dismissLabel) {
                    onDismiss()
                    true
                }
            }
            .size(width = 36.dp, height = 6.dp)
            .clip(CircleShape)
            .background(depth.trough)
            .sunken(CircleShape, depth, 1.5.dp),
    )
}

/** The app's snackbars: with physical controls each is a slab standing up from the screen, lit along its edge. */
@Composable
fun SlabSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState, modifier) { data -> SlabSnackbar(data) }
}

/** A snackbar: Material's, standing up as a slab when controls are physical. */
@Composable
fun SlabSnackbar(data: SnackbarData, modifier: Modifier = Modifier) {
    if (LocalDepth.current.controls) {
        SnackbarSlab(data, modifier)
    } else {
        Snackbar(snackbarData = data, modifier = modifier)
    }
}

/** Material's snackbar for [data], laid out as Material lays it out, its slab lit along the edge and standing up. */
@Composable
private fun SnackbarSlab(data: SnackbarData, modifier: Modifier = Modifier) {
    val depth = LocalDepth.current
    val shape = SnackbarDefaults.shape
    val action = data.visuals.actionLabel
    Snackbar(
        // Material keeps 12 dp around a snackbar; the light belongs on the slab inside them.
        modifier = modifier
            .padding(12.dp)
            .raised(shape, depth, SNACKBAR_HEIGHT)
            // Its colours are the inverse of the page's, so its edge takes a light and a shade of its own.
            .bevelOver(shape, SNACKBAR_LIGHT, SNACKBAR_SHADE, SNACKBAR_BEVEL),
        action = action?.let {
            {
                TextButton(
                    onClick = { data.performAction() },
                    colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor),
                ) { Text(it) }
            }
        },
        dismissAction = if (data.visuals.withDismissAction) {
            {
                IconButton(onClick = { data.dismiss() }) {
                    Icon(painterResource(PacingLabIcons.Close), contentDescription = stringResource(R.string.snackbar_dismiss))
                }
            }
        } else {
            null
        },
        shape = shape,
    ) { Text(data.visuals.message) }
}

/** How high a dialog stands from the page, in the light along its edge. */
private val DIALOG_HEIGHT = 6.dp
private val MENU_HEIGHT = 4.dp
private val SNACKBAR_HEIGHT = 6.dp
private val SNACKBAR_BEVEL = 3.dp
private val SNACKBAR_LIGHT = Color.White.copy(alpha = 0.28f)
private val SNACKBAR_SHADE = Color.Black.copy(alpha = 0.35f)
private val DATE_PICKER_WIDTH = 360.dp
private val DATE_PICKER_HEIGHT = 568.dp
