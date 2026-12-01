package app.pacinglab.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.pacinglab.core.designsystem.theme.LocalDepth
import app.pacinglab.core.designsystem.theme.raised
import app.pacinglab.core.designsystem.theme.rim
import app.pacinglab.core.designsystem.theme.sunken
import kotlin.math.roundToInt

// The physical controls of the app. Each one takes exactly the room of the Material component it stands for, so
// that a screen keeps its layout in every look, and falls back to that component when the look is flat. Two
// kinds of choice, two mechanisms:
// - a choice of what to show (a view, a span, a zone model) is a thumb sliding in a groove ([ChoiceRow]);
// - an answer or a place (a rating, a tab of the app) is a row of keys, and the chosen key stays pressed in
//   ([KeyRow], [KeyBar]), like the station buttons of an old radio.
// Buttons stand up and go down while held; a toggle is a knob in a groove. Labels stay as readable as before:
// the chosen one is also coloured and heavier, never told by depth alone.

/**
 * One of [count] choices of what to show, [selected] marked: a thumb that slides along a groove. [label] draws the
 * words of a choice in the content colour it is given (the palette's primary for the chosen one).
 *
 * @param checkMark whether the flat look shows Material's check mark on the chosen segment.
 * @param description what a screen reader says for a choice, when the label alone does not say enough.
 * @param role [Role.Tab] when the choices are a screen's views, as under the app bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoiceRow(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    checkMark: Boolean = true,
    contentPadding: PaddingValues = SegmentedButtonDefaults.ContentPadding,
    description: ((Int) -> String)? = null,
    role: Role = Role.RadioButton,
    textStyle: TextStyle = MaterialTheme.typography.labelLarge,
    label: @Composable (Int) -> Unit,
) {
    if (LocalDepth.current.controls) {
        GrooveRow(count, selected, onSelect, contentPadding, description, role, textStyle, modifier, label)
    } else {
        FlatChoiceRow(count, selected, onSelect, checkMark, contentPadding, description, modifier, label)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlatChoiceRow(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    checkMark: Boolean,
    contentPadding: PaddingValues,
    description: ((Int) -> String)?,
    modifier: Modifier = Modifier,
    label: @Composable (Int) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        for (i in 0 until count) {
            SegmentedButton(
                selected = i == selected,
                onClick = { onSelect(i) },
                shape = SegmentedButtonDefaults.itemShape(i, count),
                icon = if (checkMark) {
                    { SegmentedButtonDefaults.Icon(i == selected) }
                } else {
                    {}
                },
                contentPadding = contentPadding,
                modifier = description?.let { say -> Modifier.semantics { contentDescription = say(i) } } ?: Modifier,
            ) { label(i) }
        }
    }
}

@Composable
private fun GrooveRow(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    contentPadding: PaddingValues,
    description: ((Int) -> String)?,
    role: Role,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    label: @Composable (Int) -> Unit,
) {
    val depth = LocalDepth.current
    val haptics = LocalHapticFeedback.current
    val position by animateFloatAsState(selected.toFloat(), THUMB_SPRING, label = "thumb")
    // 48 dp like Material's row (its 40 dp buttons are padded out to a finger's size); the groove is the 40 dp.
    Box(modifier.fillMaxWidth().height(TOUCH_HEIGHT).padding(vertical = 4.dp)) {
        Box(Modifier.matchParentSize().clip(CircleShape).background(depth.groove).sunken(CircleShape, depth, GROOVE_DEPTH))
        Box(Modifier.fillMaxSize().padding(GROOVE_INSET)) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(1f / count)
                    .layout { measurable, constraints ->
                        val thumb = measurable.measure(constraints)
                        layout(thumb.width, thumb.height) { thumb.place((position * thumb.width).roundToInt(), 0) }
                    }
                    .raised(CircleShape, depth, THUMB_HEIGHT)
                    .clip(CircleShape)
                    .background(depth.key)
                    .rim(CircleShape, depth),
            )
        }
        Row(Modifier.fillMaxSize().selectableGroup()) {
            for (i in 0 until count) {
                val on = i == selected
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(on, remember { MutableInteractionSource() }, indication = null, role = role) {
                            if (!on) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(i)
                        }
                        .then(description?.let { say -> Modifier.semantics { contentDescription = say(i) } } ?: Modifier)
                        .padding(contentPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    val ink = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    CompositionLocalProvider(LocalContentColor provides ink) {
                        val weight = if (on) FontWeight.SemiBold else FontWeight.Medium
                        ProvideTextStyle(textStyle.copy(fontWeight = weight)) { label(i) }
                    }
                }
            }
        }
    }
}

/**
 * A row of [count] keys, one per answer, for a rating: [selected] stays pressed in and filled, the others stand
 * up, and a key goes down while it is held. With a flat look, Material's connected segmented row.
 *
 * @param description what a screen reader says for each key ("3, Somewhat rested").
 * @param gap between two keys; narrow for a scale of ten.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeyRow(
    count: Int,
    selected: Int?,
    onSelect: (Int) -> Unit,
    description: (Int) -> String,
    modifier: Modifier = Modifier,
    gap: Dp = 8.dp,
    contentPadding: PaddingValues = SegmentedButtonDefaults.ContentPadding,
    label: @Composable (Int) -> Unit,
) {
    if (LocalDepth.current.controls) {
        PhysicalKeyRow(count, selected, onSelect, description, gap, modifier, label)
    } else {
        FlatKeyRow(count, selected, onSelect, description, contentPadding, modifier, label)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlatKeyRow(
    count: Int,
    selected: Int?,
    onSelect: (Int) -> Unit,
    description: (Int) -> String,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    label: @Composable (Int) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        for (i in 0 until count) {
            SegmentedButton(
                selected = selected == i,
                onClick = { onSelect(i) },
                shape = SegmentedButtonDefaults.itemShape(i, count),
                icon = {},
                contentPadding = contentPadding,
                modifier = Modifier.semantics { contentDescription = description(i) },
            ) { label(i) }
        }
    }
}

@Composable
private fun PhysicalKeyRow(
    count: Int,
    selected: Int?,
    onSelect: (Int) -> Unit,
    description: (Int) -> String,
    gap: Dp,
    modifier: Modifier = Modifier,
    label: @Composable (Int) -> Unit,
) {
    val depth = LocalDepth.current
    val haptics = LocalHapticFeedback.current
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(gap)) {
        for (i in 0 until count) {
            val on = selected == i
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            Key(
                down = on || pressed,
                face = if (on) MaterialTheme.colorScheme.secondaryContainer else depth.key,
                shape = KEY_SHAPE,
                coloured = on,
                modifier = Modifier
                    .weight(1f)
                    .height(TOUCH_HEIGHT)
                    .selectable(on, interaction, indication = null, role = Role.RadioButton) {
                        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        onSelect(i)
                    }
                    .semantics { contentDescription = description(i) }
                    .padding(vertical = 4.dp),
            ) {
                val ink = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                CompositionLocalProvider(LocalContentColor provides ink) {
                    val weight = if (on) FontWeight.Bold else FontWeight.Medium
                    ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontWeight = weight)) { label(i) }
                }
            }
        }
    }
}

/**
 * The tabs at the bottom of the app as a row of keys, each tab (icon and name) one key: the one showing stays
 * pressed in, the others stand up, and a key goes down while it is held, with a tick like a keyboard's. As tall as
 * Material's navigation bar, so the screens above keep their room.
 */
@Composable
fun KeyBar(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    item: @Composable ColumnScope.(Int, Boolean) -> Unit,
) {
    val depth = LocalDepth.current
    val haptics = LocalHapticFeedback.current
    Row(
        modifier
            .fillMaxWidth()
            // The bar stands up from the page: its shadow falls up onto the content above it.
            .dropShadow(RectangleShape, Shadow(radius = 14.dp, color = depth.shadowDark.copy(alpha = 0.3f), offset = DpOffset(0.dp, -3.dp)))
            .background(depth.bar)
            .windowInsetsPadding(NavigationBarDefaults.windowInsets)
            .height(BAR_HEIGHT)
            .padding(horizontal = 6.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until count) {
            val on = i == selected
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            Key(
                down = on || pressed,
                face = if (on) latched(depth.bar) else depth.bar,
                shape = BAR_KEY_SHAPE,
                travel = 4.dp,
                modifier = Modifier
                    .weight(1f)
                    .selectable(on, interaction, indication = null, role = Role.Tab) {
                        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        onSelect(i)
                    }
                    .padding(horizontal = 4.dp)
                    .height(BAR_KEY_HEIGHT),
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { item(i, on) }
                }
            }
        }
    }
}

/**
 * The tabs of a screen with two or more views (Sessions and Load, Night and Patterns) as keys under the app bar,
 * the same keys as the app's tabs at the bottom: the view showing stays pressed in. 48 dp tall, like the tab row
 * they replace.
 */
@Composable
internal fun KeyTabs(titles: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val depth = LocalDepth.current
    val haptics = LocalHapticFeedback.current
    Row(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .height(TOUCH_HEIGHT)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        titles.forEachIndexed { i, title ->
            val on = i == selected
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            Key(
                down = on || pressed,
                face = if (on) latched(depth.bar) else depth.bar,
                shape = KEY_SHAPE,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .selectable(on, interaction, indication = null, role = Role.Tab) {
                        if (!on) haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        onSelect(i)
                    },
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * The face of a key held down: lower, so in the shade, and lit faintly in the palette's colour like a key with a
 * lamp behind it. In the dark theme the shade is what tells it from the keys standing up, which catch the light.
 */
@Composable
internal fun latched(face: Color): Color = LocalDepth.current.let { depth ->
    lerp(lerp(face, depth.groove, SHADE), MaterialTheme.colorScheme.primary, depth.lit)
}

/**
 * A key: up, it casts the two shadows and catches the light on its edge; down, the shadows fall inside it. [content]
 * is centred on its face.
 */
@Composable
internal fun Key(
    down: Boolean,
    face: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
    travel: Dp = KEY_TRAVEL,
    faceBrush: Brush? = null,
    coloured: Boolean = false,
    content: @Composable () -> Unit,
) {
    val depth = LocalDepth.current
    val up by animateDpAsState(if (down) 0.dp else travel, tween(KEY_MILLIS), label = "up")
    val inside by animateDpAsState(if (down) travel * 0.85f else 0.dp, tween(KEY_MILLIS), label = "in")
    val color by animateColorAsState(face, tween(KEY_MILLIS), label = "face")
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .matchParentSize()
                .raised(shape, depth, up)
                .clip(shape)
                .then(if (faceBrush != null && !down) Modifier.background(faceBrush) else Modifier.background(color))
                .sunken(shape, depth, inside, coloured)
                .then(if (down) Modifier else Modifier.rim(shape, depth)),
        )
        content()
    }
}

/**
 * The switch at the end of a setting's row: a knob in a groove, on the right and over the palette's colour when
 * on. Shown only; the row it sits in takes the tap, as with Material's switch given no callback.
 */
@Composable
fun ToggleSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    if (LocalDepth.current.controls) {
        KnobSwitch(checked, modifier)
    } else {
        Switch(checked = checked, onCheckedChange = null, modifier = modifier)
    }
}

@Composable
private fun KnobSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val depth = LocalDepth.current
    val position by animateFloatAsState(if (checked) 1f else 0f, KNOB_SPRING, label = "knob")
    val track by animateColorAsState(if (checked) MaterialTheme.colorScheme.primary else depth.trough, label = "track")
    val knob by animateColorAsState(if (checked) depth.key else depth.knobOff, label = "knob face")
    Box(modifier.size(SWITCH_WIDTH, SWITCH_HEIGHT)) {
        Box(Modifier.matchParentSize().clip(CircleShape).background(track).sunken(CircleShape, depth, 2.5.dp, coloured = checked))
        Box(
            Modifier
                .padding(SWITCH_INSET)
                .size(KNOB)
                .layout { measurable, constraints ->
                    val knob = measurable.measure(constraints)
                    val travel = (SWITCH_WIDTH - KNOB - SWITCH_INSET * 2).roundToPx()
                    layout(knob.width, knob.height) { knob.place((position * travel).roundToInt(), 0) }
                }
                .raised(CircleShape, depth, 2.5.dp)
                .clip(CircleShape)
                .background(knob)
                .rim(CircleShape, depth),
        )
    }
}

/**
 * A slider's track when controls are physical: a groove pressed into the surface, filled in the palette's colour up
 * to [fraction] (0 to 1) of its length, where the knob stands.
 */
@Composable
fun SliderGroove(fraction: Float, enabled: Boolean, modifier: Modifier = Modifier) {
    val depth = LocalDepth.current
    val fill = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Box(modifier.fillMaxWidth().height(SLIDER_GROOVE).clip(CircleShape).background(depth.trough).sunken(CircleShape, depth, 2.dp)) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .clip(CircleShape)
                .background(fill)
                .sunken(CircleShape, depth, 2.dp, coloured = true),
        )
    }
}

/** A slider's thumb when controls are physical: a knob standing up from the groove, like the toggle's. */
@Composable
fun SliderKnob(enabled: Boolean, modifier: Modifier = Modifier) {
    val depth = LocalDepth.current
    Box(
        modifier
            .size(SLIDER_KNOB)
            .raised(CircleShape, depth, if (enabled) 3.dp else 0.dp)
            .clip(CircleShape)
            .background(if (enabled) depth.key else depth.groove)
            .rim(CircleShape, depth),
    )
}

/** How much a button says "press me": the main action of a screen is filled, a lesser one tonal or plain. */
enum class KeyEmphasis { FILLED, TONAL, OUTLINED }

/** The main action of a screen or card: Material's filled button, or a key in the palette's colour. */
@Composable
fun KeyButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    PhysicalButton(KeyEmphasis.FILLED, onClick, enabled, modifier, content)

/** A secondary action that should still be seen: Material's tonal button, or a key in the secondary container colour. */
@Composable
fun TonalKeyButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    PhysicalButton(KeyEmphasis.TONAL, onClick, enabled, modifier, content)

/** A lesser action: Material's outlined button, or a plain key with words in the palette's colour. */
@Composable
fun OutlinedKeyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = PhysicalButton(KeyEmphasis.OUTLINED, onClick, enabled, modifier, content)

@Composable
private fun PhysicalButton(
    emphasis: KeyEmphasis,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    when {
        LocalDepth.current.controls -> RaisedButton(emphasis, onClick, enabled, modifier, content)
        emphasis == KeyEmphasis.FILLED -> Button(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
        emphasis == KeyEmphasis.TONAL -> FilledTonalButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
        else -> OutlinedButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
    }
}

@Composable
private fun RaisedButton(
    emphasis: KeyEmphasis,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val depth = LocalDepth.current
    val colors = MaterialTheme.colorScheme
    val (face, ink) = when (emphasis) {
        KeyEmphasis.FILLED -> colors.primary to colors.onPrimary
        KeyEmphasis.TONAL -> colors.secondaryContainer to colors.onSecondaryContainer
        KeyEmphasis.OUTLINED -> depth.key to colors.primary
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // A filled key is slightly convex: a touch lighter at the top, as if the light caught its curve.
    val convex = if (emphasis == KeyEmphasis.OUTLINED) null else Brush.verticalGradient(listOf(lerp(face, Color.White, CONVEX), face))
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Key(
            down = pressed || !enabled,
            face = if (enabled) face else colors.onSurface.copy(alpha = 0.12f),
            shape = CircleShape,
            faceBrush = convex.takeIf { enabled },
            coloured = emphasis != KeyEmphasis.OUTLINED,
            modifier = Modifier.defaultMinSize(ButtonDefaults.MinWidth, ButtonDefaults.MinHeight),
        ) {
            CompositionLocalProvider(LocalContentColor provides if (enabled) ink else colors.onSurface.copy(alpha = 0.38f)) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                    Row(
                        Modifier.padding(ButtonDefaults.ContentPadding),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        content = content,
                    )
                }
            }
        }
    }
}

/** A chip that does something, such as scrolling to a part of the screen: a small key that goes down while held. */
@Composable
internal fun KeyChip(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val depth = LocalDepth.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier.minimumInteractiveComponentSize().clickable(interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Key(down = pressed, face = depth.key, shape = CHIP_SHAPE, travel = 3.dp, modifier = Modifier.height(CHIP_HEIGHT)) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

/**
 * A key that opens a section under it and closes it again, such as "Advanced info": it stands up while the section is
 * closed and stays pressed in while it is open, like a latching switch. As tall as the row it replaces.
 */
@Composable
internal fun FoldKey(
    open: Boolean,
    onToggle: () -> Unit,
    clickLabel: String,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val depth = LocalDepth.current
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Key(
        down = open || pressed,
        face = if (open) latched(depth.key) else depth.key,
        shape = KEY_SHAPE,
        modifier = modifier
            .fillMaxWidth()
            .height(TOUCH_HEIGHT)
            .clickable(interaction, indication = null, role = Role.Button, onClickLabel = clickLabel) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onToggle()
            }
            .padding(vertical = 4.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

/** Whether controls are physical here: for screens that place a physical control differently from a flat one. */
@Composable
fun physicalControls(): Boolean = LocalDepth.current.controls

internal val TOUCH_HEIGHT = 48.dp
private val GROOVE_INSET = 4.dp
private val GROOVE_DEPTH = 3.dp
private val THUMB_HEIGHT = 2.5.dp
private val KEY_TRAVEL = 3.dp
internal val KEY_SHAPE = RoundedCornerShape(12.dp)
private val BAR_KEY_SHAPE = RoundedCornerShape(16.dp)
internal val CHIP_SHAPE = RoundedCornerShape(8.dp)
internal val CHIP_HEIGHT = 32.dp
private val BAR_HEIGHT = 80.dp
private val BAR_KEY_HEIGHT = 62.dp
private val SWITCH_WIDTH = 52.dp
private val SWITCH_HEIGHT = 32.dp
private val SWITCH_INSET = 4.dp
private val KNOB = 24.dp
private val SLIDER_GROOVE = 12.dp
private val SLIDER_KNOB = 26.dp
private const val KEY_MILLIS = 90
private val THUMB_SPRING = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
private val KNOB_SPRING = spring<Float>(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
private const val SHADE = 0.55f
internal const val CONVEX = 0.14f
