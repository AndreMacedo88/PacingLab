package app.pacinglab.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.pacinglab.core.designsystem.icon.PacingLabIcons
import app.pacinglab.core.designsystem.theme.LocalDepth
import app.pacinglab.core.designsystem.theme.sunken
import app.pacinglab.core.designsystem.theme.well

// More physical controls, each falling back to the Material component it stands for when the look is flat: a chip
// that latches, the tabs of a session's parts, the floating action of a page and a text field pressed into the surface.

/**
 * A chip that is on or off, such as a filter or a free day: a small key that stays pressed in, coloured and heavier,
 * while [selected]. With a flat look, Material's filter chip.
 *
 * @param checkMark whether the chosen chip also shows a check mark, as a filter does.
 * @param role [Role.RadioButton] when only one of the chips can be chosen.
 */
@Composable
fun LatchChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkMark: Boolean = false,
    role: Role = Role.Checkbox,
) {
    if (LocalDepth.current.controls) {
        PhysicalLatchChip(selected, onClick, label, enabled, checkMark, role, modifier)
    } else {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(label) },
            modifier = modifier,
            enabled = enabled,
            leadingIcon = if (checkMark && selected) {
                { Icon(painterResource(PacingLabIcons.Check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
            } else {
                null
            },
        )
    }
}

@Composable
private fun PhysicalLatchChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    enabled: Boolean,
    checkMark: Boolean,
    role: Role,
    modifier: Modifier = Modifier,
) {
    val depth = LocalDepth.current
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val check = checkMark && selected
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .selectable(selected, interaction, indication = null, enabled = enabled, role = role) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Key(
            down = selected || pressed || !enabled,
            face = when {
                !enabled -> colors.onSurface.copy(alpha = DISABLED_FACE)
                selected -> colors.secondaryContainer
                else -> depth.key
            },
            shape = CHIP_SHAPE,
            travel = CHIP_TRAVEL,
            coloured = selected && enabled,
            modifier = Modifier.height(CHIP_HEIGHT),
        ) {
            val ink = when {
                !enabled -> colors.onSurface.copy(alpha = DISABLED_INK)
                selected -> colors.onSecondaryContainer
                else -> colors.onSurfaceVariant
            }
            Row(Modifier.padding(start = if (check) 8.dp else 16.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (check) {
                    Icon(painterResource(PacingLabIcons.Check), contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                    color = ink,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Tabs that scroll sideways when there are many, such as the parts of a session: keys like the screen tabs, the one
 * showing pressed in. [tab] draws a tab's words; it gets the palette's colour for the one showing. With a flat look,
 * Material's scrollable tab row.
 */
@Composable
fun ScrollableTabs(count: Int, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, tab: @Composable (Int) -> Unit) {
    if (LocalDepth.current.controls) {
        ScrollableKeyTabs(count, selected, onSelect, modifier, tab)
    } else {
        SecondaryScrollableTabRow(selectedTabIndex = selected, modifier = modifier, edgePadding = 8.dp) {
            for (i in 0 until count) {
                Tab(selected = i == selected, onClick = { onSelect(i) }, text = { tab(i) })
            }
        }
    }
}

@Composable
private fun ScrollableKeyTabs(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tab: @Composable (Int) -> Unit,
) {
    val depth = LocalDepth.current
    val haptics = LocalHapticFeedback.current
    Row(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .horizontalScroll(rememberScrollState())
            .height(SCROLL_TABS_HEIGHT)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (i in 0 until count) {
            val on = i == selected
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val showing = remember { BringIntoViewRequester() }
            var size by remember { mutableStateOf(IntSize.Zero) }
            val margin = with(LocalDensity.current) { 16.dp.toPx() }
            // The tab showing scrolls fully into view, with the row's margin beside it.
            LaunchedEffect(on, size) {
                if (on && size != IntSize.Zero) showing.bringIntoView(Rect(-margin, 0f, size.width + margin, size.height.toFloat()))
            }
            Key(
                down = on || pressed,
                face = if (on) latched(depth.bar) else depth.bar,
                shape = KEY_SHAPE,
                modifier = Modifier
                    .bringIntoViewRequester(showing)
                    .onSizeChanged { size = it }
                    .fillMaxHeight()
                    .widthIn(min = SCROLL_TAB_MIN_WIDTH)
                    .selectable(on, interaction, indication = null, role = Role.Tab) {
                        if (!on) haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        onSelect(i)
                    },
            ) {
                val ink = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                CompositionLocalProvider(LocalContentColor provides ink) {
                    ProvideTextStyle(
                        MaterialTheme.typography.titleSmall.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                    ) {
                        Box(Modifier.padding(horizontal = 12.dp)) { tab(i) }
                    }
                }
            }
        }
    }
}

/**
 * The main action of a page, floating over it at the bottom: a key standing higher than the others, in the colour of
 * Material's floating action button. With a flat look, Material's extended floating action button.
 */
@Composable
fun FloatingKeyButton(onClick: () -> Unit, icon: @Composable () -> Unit, text: @Composable () -> Unit, modifier: Modifier = Modifier) {
    if (LocalDepth.current.controls) {
        FloatingKey(onClick, icon, text, modifier)
    } else {
        ExtendedFloatingActionButton(onClick = onClick, icon = icon, text = text, modifier = modifier)
    }
}

@Composable
private fun FloatingKey(onClick: () -> Unit, icon: @Composable () -> Unit, text: @Composable () -> Unit, modifier: Modifier = Modifier) {
    val face = FloatingActionButtonDefaults.containerColor
    val ink = contentColorFor(face)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(modifier.clickable(interaction, indication = null, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Key(
            down = pressed,
            face = face,
            shape = FLOATING_SHAPE,
            travel = FLOATING_TRAVEL,
            faceBrush = Brush.verticalGradient(listOf(lerp(face, Color.White, CONVEX), face)),
            coloured = true,
            modifier = Modifier.height(FLOATING_HEIGHT).defaultMinSize(minWidth = FLOATING_MIN_WIDTH),
        ) {
            CompositionLocalProvider(LocalContentColor provides ink) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                    Row(Modifier.padding(start = 16.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        icon()
                        Spacer(Modifier.width(12.dp))
                        text()
                    }
                }
            }
        }
    }
}

/**
 * A text field: with physical controls a well pressed into the surface, its label inside it, and an outline in the
 * palette's colour while typing (in the error colour when the value is wrong), so that neither state is told by depth
 * alone. With a flat look, Material's outlined text field.
 */
@Composable
fun WellTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    singleLine: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    if (LocalDepth.current.controls) {
        Well(
            value,
            onValueChange,
            label,
            placeholder,
            suffix,
            supportingText,
            isError,
            singleLine,
            keyboardOptions,
            visualTransformation,
            modifier,
        )
    } else {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            label = label,
            placeholder = placeholder,
            suffix = suffix,
            supportingText = supportingText,
            isError = isError,
            singleLine = singleLine,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
        )
    }
}

@Composable
private fun Well(
    value: String,
    onValueChange: (String) -> Unit,
    label: @Composable (() -> Unit)?,
    placeholder: @Composable (() -> Unit)?,
    suffix: @Composable (() -> Unit)?,
    supportingText: @Composable (() -> Unit)?,
    isError: Boolean,
    singleLine: Boolean,
    keyboardOptions: KeyboardOptions,
    visualTransformation: VisualTransformation,
    modifier: Modifier = Modifier,
) {
    val depth = LocalDepth.current
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val textStyle: TextStyle = LocalTextStyle.current.merge(TextStyle(color = colors.onSurface))
    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        errorContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.defaultMinSize(minWidth = TextFieldDefaults.MinWidth, minHeight = TextFieldDefaults.MinHeight),
        textStyle = textStyle,
        cursorBrush = SolidColor(if (isError) colors.error else colors.primary),
        keyboardOptions = keyboardOptions,
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
        visualTransformation = visualTransformation,
        interactionSource = interaction,
        decorationBox = { field ->
            TextFieldDefaults.DecorationBox(
                value = value,
                innerTextField = field,
                enabled = true,
                singleLine = singleLine,
                visualTransformation = visualTransformation,
                interactionSource = interaction,
                isError = isError,
                label = label,
                placeholder = placeholder,
                suffix = suffix,
                supportingText = supportingText,
                shape = WELL_SHAPE,
                colors = fieldColors,
                container = {
                    val edge = when {
                        isError -> colors.error
                        focused -> colors.primary
                        else -> null
                    }
                    Box(Modifier.fillMaxSize().well(WELL_SHAPE, depth, edge))
                },
            )
        },
    )
}

/**
 * A round key holding an icon, such as the arrows that step through periods and nights: it goes down while held, and
 * stays down, greyed, while it cannot be used. With a flat look, Material's icon button.
 */
@Composable
fun IconKey(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    if (LocalDepth.current.controls) {
        RoundKey(onClick, enabled, modifier, content)
    } else {
        IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
    }
}

@Composable
private fun RoundKey(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val depth = LocalDepth.current
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Key(
            down = pressed || !enabled,
            face = if (enabled) depth.key else colors.onSurface.copy(alpha = DISABLED_FACE),
            shape = CircleShape,
            travel = ICON_KEY_TRAVEL,
            modifier = Modifier.size(ICON_KEY),
        ) {
            CompositionLocalProvider(
                LocalContentColor provides if (enabled) colors.onSurfaceVariant else colors.onSurface.copy(alpha = DISABLED_INK),
            ) {
                content()
            }
        }
    }
}

/**
 * How far something has got, such as an import or the nights still needed before a value is shown: with physical
 * controls a groove filling with the palette's colour, without the [progress] a stretch running along it while the
 * end is not known. With a flat look, Material's linear progress indicator, with its stop mark when [stopMark].
 */
@Composable
fun ProgressGroove(
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
    stopMark: Boolean = false,
    trackColor: Color = ProgressIndicatorDefaults.linearTrackColor,
) {
    if (LocalDepth.current.controls) {
        FillingGroove(progress, modifier)
    } else {
        when {
            progress == null -> LinearProgressIndicator(modifier = modifier, trackColor = trackColor)
            stopMark -> LinearProgressIndicator(progress = progress, modifier = modifier, trackColor = trackColor)
            else -> LinearProgressIndicator(progress = progress, modifier = modifier, trackColor = trackColor, drawStopIndicator = {})
        }
    }
}

@Composable
private fun FillingGroove(progress: (() -> Float)?, modifier: Modifier = Modifier) {
    val depth = LocalDepth.current
    val fill = MaterialTheme.colorScheme.primary
    Box(modifier.height(PROGRESS_GROOVE).clip(CircleShape).background(depth.trough)) {
        if (progress == null) {
            LinearProgressIndicator(Modifier.fillMaxSize(), color = fill, trackColor = Color.Transparent, gapSize = 0.dp)
        } else {
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxSize(),
                color = fill,
                trackColor = Color.Transparent,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
        // The shade of the groove's edge falls over the fill too, so that it lies in the groove.
        Box(Modifier.matchParentSize().sunken(CircleShape, depth, PROGRESS_DEPTH, coloured = true))
    }
}

private val CHIP_TRAVEL = 3.dp
private val ICON_KEY = 40.dp
private val ICON_KEY_TRAVEL = 2.5.dp
private val PROGRESS_GROOVE = 8.dp
private val PROGRESS_DEPTH = 2.dp
private val SCROLL_TABS_HEIGHT = 56.dp
private val SCROLL_TAB_MIN_WIDTH = 90.dp
private val FLOATING_SHAPE = RoundedCornerShape(16.dp)
private val FLOATING_HEIGHT = 56.dp
private val FLOATING_MIN_WIDTH = 80.dp
private val FLOATING_TRAVEL = 6.dp
private val WELL_SHAPE = RoundedCornerShape(12.dp)
private const val DISABLED_FACE = 0.12f
private const val DISABLED_INK = 0.38f
