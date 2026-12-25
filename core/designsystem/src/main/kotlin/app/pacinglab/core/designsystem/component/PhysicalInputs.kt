package app.pacinglab.core.designsystem.component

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.pacinglab.core.designsystem.icon.PacingLabIcons
import app.pacinglab.core.designsystem.theme.KeyRole
import app.pacinglab.core.designsystem.theme.KeyState
import app.pacinglab.core.designsystem.theme.LocalLook

// More of the app's own controls, each falling back to the Material component it stands for in Tactile's flat look: a
// chip that latches, the tabs of a session's parts, the floating action of a page, a text field and a progress bar.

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
    if (LocalLook.current.controls) {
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
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val check = checkMark && selected
    val state = KeyState(KeyRole.CHIP, chosen = selected, pressed = pressed, enabled = enabled)
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .selectable(selected, interaction, indication = null, enabled = enabled, role = role) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Key(state, modifier = Modifier.height(CHIP_HEIGHT)) {
            Row(Modifier.padding(start = if (check) 8.dp else 16.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (check) {
                    Icon(painterResource(PacingLabIcons.Check), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = LocalLook.current.keyWeight(state)),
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
    if (LocalLook.current.controls) {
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
    val look = LocalLook.current
    val haptics = LocalHapticFeedback.current
    Row(
        modifier
            .fillMaxWidth()
            .then(look.tabStrip())
            .horizontalScroll(rememberScrollState())
            .height(SCROLL_TABS_HEIGHT)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(look.keyGap(8.dp)),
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
            val state = KeyState(KeyRole.PART, chosen = on, pressed = pressed, index = i, count = count)
            Key(
                state,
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
                ProvideTextStyle(MaterialTheme.typography.titleSmall.copy(fontWeight = look.keyWeight(state))) {
                    Box(Modifier.padding(horizontal = 12.dp)) { tab(i) }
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
    if (LocalLook.current.controls) {
        FloatingKey(onClick, icon, text, modifier)
    } else {
        ExtendedFloatingActionButton(onClick = onClick, icon = icon, text = text, modifier = modifier)
    }
}

@Composable
private fun FloatingKey(onClick: () -> Unit, icon: @Composable () -> Unit, text: @Composable () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(modifier.clickable(interaction, indication = null, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Key(
            KeyState(KeyRole.FLOATING, pressed = pressed),
            modifier = Modifier.height(FLOATING_HEIGHT).defaultMinSize(minWidth = FLOATING_MIN_WIDTH),
        ) {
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
    if (LocalLook.current.controls) {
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
    val look = LocalLook.current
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
                    Box(Modifier.fillMaxSize().then(look.field(WELL_SHAPE, edge)))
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
    if (LocalLook.current.controls) {
        RoundKey(onClick, enabled, modifier, content)
    } else {
        IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
    }
}

@Composable
private fun RoundKey(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Key(KeyState(KeyRole.STEP, pressed = pressed, enabled = enabled), modifier = Modifier.size(ICON_KEY)) { content() }
    }
}

/**
 * How far something has got, such as an import or the nights still needed before a value is shown: a track filling
 * with the palette's colour, without the [progress] a stretch running along it while the end is not known. With a
 * flat look, Material's linear progress indicator, with its stop mark when [stopMark].
 */
@Composable
fun ProgressGroove(
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
    stopMark: Boolean = false,
    trackColor: Color = ProgressIndicatorDefaults.linearTrackColor,
) {
    if (LocalLook.current.controls) {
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
    val look = LocalLook.current
    val fill = look.accent
    val cap = if (look.roundBars) ProgressIndicatorDefaults.LinearStrokeCap else StrokeCap.Butt
    Box(modifier.height(PROGRESS_GROOVE).then(look.progressTrack())) {
        if (progress == null) {
            LinearProgressIndicator(Modifier.fillMaxSize(), color = fill, trackColor = Color.Transparent, strokeCap = cap, gapSize = 0.dp)
        } else {
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxSize(),
                color = fill,
                trackColor = Color.Transparent,
                strokeCap = cap,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
        Box(Modifier.matchParentSize().then(look.progressOver()))
    }
}

private val ICON_KEY = 40.dp
private val PROGRESS_GROOVE = 8.dp
private val SCROLL_TABS_HEIGHT = 56.dp
private val SCROLL_TAB_MIN_WIDTH = 90.dp
private val FLOATING_HEIGHT = 56.dp
private val FLOATING_MIN_WIDTH = 80.dp
private val WELL_SHAPE = RoundedCornerShape(12.dp)
