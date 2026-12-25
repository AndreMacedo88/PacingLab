package app.pacinglab.feature.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pacinglab.core.analytics.weather.RunConcern
import app.pacinglab.core.analytics.weather.RunDay
import app.pacinglab.core.analytics.weather.RunLevel
import app.pacinglab.core.analytics.weather.RunMoment
import app.pacinglab.core.analytics.weather.RunSlot
import app.pacinglab.core.analytics.weather.RunTimes
import app.pacinglab.core.data.weather.RunTimeState
import app.pacinglab.core.designsystem.chart.DataScreen
import app.pacinglab.core.designsystem.chart.DataScreenScope
import app.pacinglab.core.designsystem.component.CardHeader
import app.pacinglab.core.designsystem.component.IconKey
import app.pacinglab.core.designsystem.component.StatusPill
import app.pacinglab.core.designsystem.component.ThemedCard
import app.pacinglab.core.designsystem.component.claimsPress
import app.pacinglab.core.designsystem.icon.PacingLabIcons
import app.pacinglab.core.designsystem.theme.CardKind
import app.pacinglab.core.designsystem.theme.StatusColors
import app.pacinglab.core.designsystem.theme.chartColors
import app.pacinglab.core.designsystem.theme.tabularNumbers
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/**
 * When to go for a run of the length between the arrows: the best time today, or tomorrow once today is over or has had
 * its run, what it is like then, and the whole day at a glance. A finger on the strip reads out any other time.
 */
@Composable
internal fun RunTimeCard(
    state: RunTimeState?,
    locale: Locale,
    zoneId: ZoneId,
    access: WeatherAccess,
    onLength: (Duration) -> Unit,
    modifier: Modifier = Modifier,
) {
    ThemedCard(modifier = modifier.fillMaxWidth(), kind = CardKind.TILE) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CardHeader(
                title = stringResource(R.string.run_times_title),
                info = stringResource(R.string.run_times_info),
                advanced = stringResource(R.string.run_times_advanced),
            )
            when (state) {
                null -> NoForecast(null, access)
                is RunTimeState.NoForecast -> NoForecast(state.weather, access)
                is RunTimeState.Ready -> BestTime(state, locale, zoneId, onLength)
            }
        }
    }
}

@Composable
private fun ColumnScope.BestTime(state: RunTimeState.Ready, locale: Locale, zoneId: ZoneId, onLength: (Duration) -> Unit) {
    val times = state.times
    val day = times.shown
    val clock = remember(locale, zoneId) { DateTimeFormatter.ofPattern("HH:mm", locale).withZone(zoneId) }
    var held by remember(day) { mutableStateOf<RunSlot?>(null) }
    val slot = held ?: day.best
    val span = held?.let { it.start to it.end } ?: day.best?.let { if (day.anyTime) day.window else it.start to it.end }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(
                    when {
                        held == null && day.anyTime -> if (day ===
                            times.today
                        ) {
                            R.string.run_times_today_any
                        } else {
                            R.string.run_times_tomorrow_any
                        }

                        else -> if (day === times.today) R.string.run_times_today else R.string.run_times_tomorrow
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                span?.let { (from, to) -> stringResource(R.string.run_times_span, clock.format(from), clock.format(to)) }
                    ?: stringResource(R.string.run_times_none),
                style = MaterialTheme.typography.titleLarge.tabularNumbers(),
            )
        }
        Length(times.length, onLength)
    }
    if (slot != null) {
        Facts(slot, locale, Modifier.keepingHeight(held != null))
    } else {
        Note(stringResource(R.string.run_times_none_detail))
    }
    if (day.moments.isNotEmpty()) {
        DataScreen {
            RunStrip(day, span, zoneId, clock, onHold = { held = it })
        }
    }
    times.betterTomorrow?.let { tomorrow ->
        val (from, to) = (if (tomorrow.anyTime) tomorrow.window else null) ?: tomorrow.best!!.let { it.start to it.end }
        Note(stringResource(R.string.run_times_better_tomorrow, clock.format(from), clock.format(to)))
    }
    if (state.outdated) Note(stringResource(R.string.weather_outdated, clock.format(state.fetched)))
}

/** The length of the run between two arrows, in steps of a quarter of an hour. */
@Composable
private fun Length(length: Duration, onChange: (Duration) -> Unit) {
    val shorter = length.minus(RunTimes.STEP)
    val longer = length.plus(RunTimes.STEP)
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconKey(onClick = { onChange(shorter) }, enabled = shorter in RunTimes.LENGTHS) {
            Icon(painterResource(PacingLabIcons.ChevronLeft), contentDescription = stringResource(R.string.run_times_shorter))
        }
        Text(
            lengthText(length),
            style = MaterialTheme.typography.titleSmall.tabularNumbers(),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 52.dp),
        )
        IconKey(onClick = { onChange(longer) }, enabled = longer in RunTimes.LENGTHS) {
            Icon(painterResource(PacingLabIcons.ChevronRight), contentDescription = stringResource(R.string.run_times_longer))
        }
    }
}

@Composable
private fun lengthText(length: Duration): String {
    val hours = length.toHours().toInt()
    val minutes = length.toMinutesPart()
    return when {
        hours == 0 -> stringResource(R.string.run_times_minutes, minutes)
        minutes == 0 -> stringResource(R.string.run_times_hours, hours)
        else -> stringResource(R.string.run_times_hours_minutes, hours, minutes)
    }
}

/**
 * Keeps the height from before while [on] and cuts what does not fit, so that the strip below stays under the finger that
 * moves along it.
 */
@Composable
private fun Modifier.keepingHeight(on: Boolean): Modifier {
    val before = remember { IntArray(1) }
    return clipToBounds().layout { measurable, constraints ->
        val content = measurable.measure(constraints)
        if (!on) before[0] = content.height
        layout(content.width, if (on) before[0] else content.height) { content.place(0, 0) }
    }
}

/** How good the time is, what speaks against it as pills, the worst first, and the rest of the weather in words. */
@Composable
private fun Facts(slot: RunSlot, locale: Locale, modifier: Modifier = Modifier) {
    val concerns = slot.concerns
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        when (slot.level) {
            RunLevel.GOOD -> StatusPill(stringResource(R.string.run_times_good), StatusColors.Good, PacingLabIcons.CheckCircle)
            RunLevel.FAIR -> StatusPill(stringResource(R.string.run_times_fair), StatusColors.Warning, PacingLabIcons.Info)
            RunLevel.POOR -> StatusPill(stringResource(R.string.run_times_poor), StatusColors.Serious, PacingLabIcons.Warning)
        }
        for ((concern, level) in concerns.entries.sortedByDescending { it.value }) {
            StatusPill(concern.text(slot, level, locale), level.color(), concern.icon(slot))
        }
        if (RunConcern.RAIN !in concerns) Fact(stringResource(if (slot.rain < TRACE) R.string.run_times_dry else R.string.run_times_trace))
        Fact(degrees(slot.temperature))
        if (RunConcern.WIND !in concerns) Fact(stringResource(R.string.run_times_wind, slot.windSpeed.roundToInt()))
        if (RunConcern.DARK !in concerns) Fact(stringResource(if (slot.dark) R.string.run_times_dark else R.string.run_times_daylight))
    }
}

@Composable
private fun Fact(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium.tabularNumbers(), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun RunConcern.text(slot: RunSlot, level: RunLevel, locale: Locale): String = when (this) {
    RunConcern.ICE -> stringResource(R.string.run_times_ice)

    RunConcern.SNOW -> stringResource(R.string.run_times_snow_ground)

    RunConcern.RAIN -> when {
        slot.heaviestRain < RunTimes.LIGHT_RAIN -> stringResource(R.string.run_times_rain_chance, slot.rainChance)
        slot.snowing -> stringResource(if (level == RunLevel.POOR) R.string.weather_snow else R.string.run_times_light_snow)
        level == RunLevel.POOR -> stringResource(R.string.run_times_rain, String.format(locale, "%.1f", slot.rain))
        else -> stringResource(R.string.run_times_light_rain)
    }

    RunConcern.WIND -> {
        val gusts = slot.windGusts?.roundToInt() ?: 0
        if (gusts >= RunTimes.GUSTS_POOR) {
            stringResource(R.string.run_times_gusts, gusts)
        } else {
            stringResource(R.string.run_times_wind, slot.windSpeed.roundToInt())
        }
    }

    RunConcern.HEAT -> stringResource(if (level == RunLevel.POOR) R.string.run_times_hot else R.string.run_times_warm)

    RunConcern.COLD -> stringResource(R.string.run_times_cold)

    RunConcern.DARK -> stringResource(if (slot.moments.all { it.dark }) R.string.run_times_dark else R.string.run_times_partly_dark)

    RunConcern.BEDTIME -> stringResource(R.string.run_times_bedtime)
}

private fun RunConcern.icon(slot: RunSlot): Int = when (this) {
    RunConcern.ICE -> PacingLabIcons.Warning
    RunConcern.SNOW -> PacingLabIcons.WeatherSnow
    RunConcern.RAIN -> if (slot.snowing) PacingLabIcons.WeatherSnow else PacingLabIcons.WeatherRain
    RunConcern.WIND -> PacingLabIcons.Wind
    RunConcern.HEAT -> PacingLabIcons.WeatherSun
    RunConcern.COLD -> PacingLabIcons.WeatherSnow
    RunConcern.DARK -> PacingLabIcons.WeatherClearNight
    RunConcern.BEDTIME -> PacingLabIcons.Bedtime
}

/** The colours readiness and alertness give their levels. */
private fun RunLevel.color(): Color = when (this) {
    RunLevel.GOOD -> StatusColors.Good
    RunLevel.FAIR -> StatusColors.Warning
    RunLevel.POOR -> StatusColors.Serious
}

/**
 * The day in quarters of an hour: tall for good times, lower for fair and low for poor ones, a line where no run is
 * offered (over, at work, thunder), rain as bars above when there is any, darkness as shade, and [span] framed. While a finger is on it,
 * [onHold] gets the run around that time.
 */
@Composable
private fun DataScreenScope.RunStrip(
    day: RunDay,
    span: Pair<Instant, Instant>?,
    zone: ZoneId,
    clock: DateTimeFormatter,
    onHold: (RunSlot?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = chartColors()
    val ink = MaterialTheme.colorScheme.onSurface
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val hours = remember(zone) { DateTimeFormatter.ofPattern("HH").withZone(zone) }
    val start = day.moments.first().start
    val end = day.moments.last().end
    val description = span?.let { (from, to) ->
        stringResource(R.string.run_times_strip, clock.format(start), clock.format(end), clock.format(from), clock.format(to))
    } ?: stringResource(R.string.run_times_strip_plain, clock.format(start), clock.format(end))
    val length = Duration.between(start, end).toMillis()
    val rainLane = if (day.moments.any { it.rain >= TRACE }) RAIN_LANE else FRAME_ROOM
    fun slotAt(x: Float, width: Int) = day.slotAround(start.plusMillis((length * (x / width).coerceIn(0f, 1f)).toLong()))
    Canvas(
        modifier
            .fillMaxWidth()
            .height(rainLane + LEVEL_LANE + LABELS)
            .semantics { contentDescription = description }
            .claimsPress()
            .pointerInput(day) {
                detectTapGestures(onPress = { offset ->
                    onHold(slotAt(offset.x, size.width))
                    tryAwaitRelease()
                    onHold(null)
                })
            }
            .pointerInput(day) {
                detectHorizontalDragGestures(
                    onDragStart = { onHold(slotAt(it.x, size.width)) },
                    onDragEnd = { onHold(null) },
                    onDragCancel = { onHold(null) },
                ) { change, _ ->
                    change.consume()
                    onHold(slotAt(change.position.x, size.width))
                }
            },
    ) {
        val plot = size.height - LABELS.toPx()
        val lane = LEVEL_LANE.toPx() - FRAME_ROOM.toPx()
        val floor = plot - FRAME_ROOM.toPx()
        fun x(time: Instant) = Duration.between(start, time).toMillis().toFloat() / length * size.width
        fun stretches(kind: (RunMoment) -> Any?) = day.moments.fold(mutableListOf<MutableList<RunMoment>>()) { runs, moment ->
            val last = runs.lastOrNull()?.last()
            if (last != null && last.end == moment.start &&
                kind(last) == kind(moment)
            ) {
                runs.last() += moment
            } else {
                runs += mutableListOf(moment)
            }
            runs
        }

        for (stretch in stretches { it.dark }.filter { it.first().dark }) {
            val left = x(stretch.first().start)
            drawRect(ink.copy(alpha = NIGHT_ALPHA), Offset(left, 0f), Size(x(stretch.last().end) - left, plot))
        }
        for (stretch in stretches { if (it.closed == null) it.level else null }) {
            val left = x(stretch.first().start)
            val width = x(stretch.last().end) - left
            if (stretch.first().closed != null) {
                drawRect(ink.copy(alpha = CLOSED_ALPHA), Offset(left, floor - 2.dp.toPx()), Size(width, 2.dp.toPx()))
            } else {
                val level = stretch.first().level
                val height = lane * level.height()
                drawRect(level.color(), Offset(left, floor - height), Size(width, height))
            }
        }
        for (stretch in stretches { it.rain }.filter { it.first().rain >= TRACE }) {
            val left = x(stretch.first().start)
            val room = rainLane.toPx() - FRAME_ROOM.toPx()
            val height = (room * (stretch.first().rain / HEAVY_RAIN).coerceAtMost(1.0)).toFloat().coerceAtLeast(2.dp.toPx())
            drawRect(
                colors.series[0],
                Offset(left + 0.5.dp.toPx(), rainLane.toPx() - height),
                Size(x(stretch.last().end) - left - 1.dp.toPx(), height),
            )
        }
        span?.let { (from, to) ->
            val stroke = 2.dp.toPx()
            val left = x(from).coerceAtLeast(stroke / 2)
            val right = x(to).coerceAtMost(size.width - stroke / 2)
            drawRoundRect(
                ink,
                Offset(left, stroke / 2),
                Size(right - left, plot - stroke),
                CornerRadius(4.dp.toPx()),
                style = Stroke(stroke),
            )
        }

        var tick = start.atZone(zone).truncatedTo(ChronoUnit.HOURS)
        while (tick.toInstant() < start || tick.hour % TICK_HOURS != 0) tick = tick.plusHours(1)
        while (!tick.toInstant().isAfter(end)) {
            val label = measurer.measure(hours.format(tick), labelStyle)
            val left = (x(tick.toInstant()) - label.size.width / 2f).coerceIn(0f, size.width - label.size.width)
            drawText(label, topLeft = Offset(left, plot + (LABELS.toPx() - label.size.height) / 2f))
            tick = tick.plusHours(TICK_HOURS.toLong())
        }
    }
}

private fun RunLevel.height(): Float = when (this) {
    RunLevel.GOOD -> 1f
    RunLevel.FAIR -> 0.6f
    RunLevel.POOR -> 0.25f
}

private val RAIN_LANE = 20.dp
private val LEVEL_LANE = 30.dp
private val LABELS = 18.dp

/** Between the levels and the frame around the chosen time. */
private val FRAME_ROOM = 4.dp
private const val NIGHT_ALPHA = 0.08f
private const val CLOSED_ALPHA = 0.3f
private const val TICK_HOURS = 3

/** Millimetres below which it counts as dry, and the rate in mm an hour that fills the rain's lane. */
private const val TRACE = 0.05
private const val HEAVY_RAIN = 4.0
