package app.pacinglab.feature.performance

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pacinglab.core.analytics.load.TrainingStatus
import app.pacinglab.core.analytics.performance.DanielsGilbert
import app.pacinglab.core.analytics.performance.FitnessAge
import app.pacinglab.core.analytics.performance.Vo2MaxSource
import app.pacinglab.core.analytics.performance.Vo2MaxTrend
import app.pacinglab.core.data.repository.Vo2MaxHistory
import app.pacinglab.core.data.repository.Vo2MaxMethod
import app.pacinglab.core.data.repository.Vo2MaxOverview
import app.pacinglab.core.designsystem.chart.DataScreen
import app.pacinglab.core.designsystem.chart.DataScreenScope
import app.pacinglab.core.designsystem.component.ChoiceRow
import app.pacinglab.core.designsystem.component.DialogButton
import app.pacinglab.core.designsystem.component.SlabDatePickerDialog
import app.pacinglab.core.designsystem.component.SlabDialog
import app.pacinglab.core.designsystem.component.Span
import app.pacinglab.core.designsystem.component.SpanButtons
import app.pacinglab.core.designsystem.component.WellTextField
import app.pacinglab.core.designsystem.format.Formats
import app.pacinglab.core.designsystem.icon.PacingLabIcons
import app.pacinglab.core.designsystem.theme.chartColors
import app.pacinglab.core.designsystem.theme.tabularNumbers
import app.pacinglab.core.model.RaceResult
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** The spans the VO2max chart offers: its trend moves slowly, so the shortest is three months. */
private val VO2MAX_SPANS = listOf(Span.THREE_MONTHS, Span.YEAR, Span.ALL)

/** What the athlete can do on the VO2max card. */
@Immutable
class Vo2MaxActions(
    val onSelectMethod: (Vo2MaxMethod) -> Unit = {},
    val onSaveTest: (LocalDate, Double) -> Unit = { _, _ -> },
    val onDeleteTest: (LocalDate) -> Unit = {},
    val onSaveRace: (RaceResult) -> Unit = {},
    val onDeleteRace: (RaceResult) -> Unit = {},
)

/**
 * VO2max by the method the athlete chose (PacingLab, Google or Daniels): today's value with its uncertainty, and a
 * chart of the line with a band of one standard deviation and the values behind it. The choice also sets what Today,
 * the widget and Home Assistant show. Lab tests and races can be added and removed here.
 */
@Composable
internal fun Vo2MaxCard(
    overview: Vo2MaxOverview,
    today: LocalDate,
    locale: Locale,
    modifier: Modifier = Modifier,
    actions: Vo2MaxActions = Vo2MaxActions(),
    fitness: FitnessComparison? = null,
    hero: Boolean = false,
) {
    var range by rememberSaveable { mutableStateOf(Span.THREE_MONTHS) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val method = overview.method
    val history = overview.shown
    val trend = history.trend
    PerformanceCard(
        title = stringResource(R.string.vo2_title),
        info = stringResource(R.string.vo2_info),
        modifier = modifier,
        advanced = stringResource(R.string.vo2_advanced),
        hero = hero,
    ) {
        ChoiceRow(
            count = Vo2MaxMethod.entries.size,
            selected = method.ordinal,
            onSelect = { actions.onSelectMethod(Vo2MaxMethod.entries[it]) },
        ) { Text(stringResource(Vo2MaxMethod.entries[it].label())) }
        Text(
            stringResource(method.note()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (trend == null) {
            Text(stringResource(method.empty()), style = MaterialTheme.typography.bodyMedium)
        } else {
            Headline(trend, hero, locale)
        }
        // Fitness age compares with treadmill tests, so it always takes PacingLab's value, on their scale.
        fitness?.let {
            val pacingLab = overview.of(Vo2MaxMethod.PACINGLAB).trend?.current?.value
            FitnessAgeLine(it, locale, from = pacingLab?.takeIf { method != Vo2MaxMethod.PACINGLAB })
        }
        if (trend != null) {
            SpanButtons(VO2MAX_SPANS, range, onSelect = { range = it })
            DataScreen {
                Legend(method, history.points.map { it.source }.toSet())
                Vo2MaxChart(
                    history,
                    today,
                    range,
                    locale,
                    stringResource(
                        R.string.vo2_chart_description,
                        stringResource(method.label()),
                        "%.1f".format(locale, trend.current.value),
                    ),
                )
            }
        }
        Entries(overview, locale, actions)
        TextButton(onClick = { adding = true }) { Text(stringResource(R.string.vo2_add_test)) }
    }
    if (adding) {
        TestDialog(
            today = today,
            onDismiss = { adding = false },
            onSaveTest = { date, value ->
                actions.onSaveTest(date, value)
                adding = false
            },
            onSaveRace = { race ->
                actions.onSaveRace(race)
                adding = false
            },
        )
    }
}

/** Today's value, its uncertainty and its change over four weeks. */
@Composable
private fun Headline(trend: Vo2MaxTrend, hero: Boolean, locale: Locale, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val size = if (hero) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displaySmall
        Text("%.1f".format(locale, trend.current.value), style = size.tabularNumbers())
        Column {
            Text(
                stringResource(R.string.vo2_unit),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = listOfNotNull(
                    // Health Connect's values carry no uncertainty.
                    trend.current.sd.takeIf { it > 0 }?.let { stringResource(R.string.vo2_uncertainty, "%.1f".format(locale, it)) },
                    trend.change(TrainingStatus.VO2MAX_DAYS)?.let { stringResource(R.string.vo2_change, signedOneDecimal(it, locale)) },
                ).joinToString("  ·  "),
                style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun Vo2MaxMethod.label(): Int = when (this) {
    Vo2MaxMethod.PACINGLAB -> R.string.vo2_method_pacinglab
    Vo2MaxMethod.GOOGLE -> R.string.vo2_method_google
    Vo2MaxMethod.DANIELS -> R.string.vo2_method_daniels
}

private fun Vo2MaxMethod.note(): Int = when (this) {
    Vo2MaxMethod.PACINGLAB -> R.string.vo2_method_pacinglab_note
    Vo2MaxMethod.GOOGLE -> R.string.vo2_method_google_note
    Vo2MaxMethod.DANIELS -> R.string.vo2_method_daniels_note
}

private fun Vo2MaxMethod.empty(): Int = when (this) {
    Vo2MaxMethod.PACINGLAB -> R.string.vo2_empty
    Vo2MaxMethod.GOOGLE -> R.string.vo2_empty_google
    Vo2MaxMethod.DANIELS -> R.string.vo2_empty_daniels
}

/** A lab test or race in the list, with what deleting it does. */
private class EntryRow(val date: LocalDate, val text: String, val deleteLabel: String, val onDelete: () -> Unit)

/** The lab tests and races entered, newest first, each with a delete button. */
@Composable
private fun Entries(overview: Vo2MaxOverview, locale: Locale, actions: Vo2MaxActions, modifier: Modifier = Modifier) {
    if (overview.labTests.isEmpty() && overview.races.isEmpty()) return
    val date = remember(locale) { DateTimeFormatter.ofPattern("d MMM yyyy", locale) }
    val deleteTest = stringResource(R.string.vo2_delete_test)
    val deleteRace = stringResource(R.string.vo2_delete_race)
    val tests = overview.labTests.map { test ->
        EntryRow(
            test.date,
            stringResource(R.string.vo2_test_row, date.format(test.date), "%.1f".format(locale, test.value)),
            deleteTest,
        ) { actions.onDeleteTest(test.date) }
    }
    val races = overview.races.map { race ->
        EntryRow(
            race.date,
            stringResource(
                R.string.vo2_race_row,
                date.format(race.date),
                kilometres(race.meters, locale),
                Formats.duration((race.seconds * 1000).roundToLong()),
                DanielsGilbert.vdot(race.meters, race.seconds)?.let { "%.1f".format(locale, it) } ?: "–",
            ),
            deleteRace,
        ) { actions.onDeleteRace(race) }
    }
    Column(modifier) {
        Text(stringResource(R.string.vo2_tests), style = MaterialTheme.typography.labelLarge)
        for (row in (tests + races).sortedByDescending { it.date }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = row.text, style = MaterialTheme.typography.bodyMedium.tabularNumbers(), modifier = Modifier.weight(1f))
                IconButton(onClick = row.onDelete) { Icon(painterResource(PacingLabIcons.Delete), row.deleteLabel) }
            }
        }
    }
}

/** A distance in km as a runner writes it: 5, 21.1, 42.195. */
private fun kilometres(meters: Double, locale: Locale): String =
    DecimalFormat("0.###", DecimalFormatSymbols.getInstance(locale)).format(meters / 1000)

@Composable
private fun DataScreenScope.Legend(method: Vo2MaxMethod, sources: Set<Vo2MaxSource>, modifier: Modifier = Modifier) {
    val colors = chartColors()
    val ink = MaterialTheme.colorScheme.onSurface
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LegendItem(stringResource(if (method == Vo2MaxMethod.GOOGLE) R.string.vo2_legend_score else R.string.vo2_legend_trend)) {
            drawLine(colors.series[0], Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 3.dp.toPx(), cap = StrokeCap.Round)
        }
        if (Vo2MaxSource.FITBIT in sources) {
            LegendItem(stringResource(R.string.vo2_legend_run)) { drawCircle(colors.series[1], 4.dp.toPx()) }
        }
        if (Vo2MaxSource.PACINGLAB in sources || Vo2MaxSource.DANIELS in sources) {
            LegendItem(stringResource(R.string.vo2_legend_run)) {
                drawCircle(colors.series[2], 3.5.dp.toPx(), style = Stroke(1.5.dp.toPx()))
            }
        }
        if (Vo2MaxSource.TEST in sources) {
            LegendItem(stringResource(R.string.vo2_legend_test)) { diamond(Offset(size.width / 2, size.height / 2), 5.dp.toPx(), ink) }
        }
        if (Vo2MaxSource.RACE in sources) {
            LegendItem(stringResource(R.string.vo2_legend_race)) { diamond(Offset(size.width / 2, size.height / 2), 5.dp.toPx(), ink) }
        }
    }
}

@Composable
private fun DataScreenScope.LegendItem(label: String, modifier: Modifier = Modifier, width: Dp = 16.dp, mark: DrawScope.() -> Unit) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(width = width, height = 12.dp), onDraw = mark)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DataScreenScope.Vo2MaxChart(
    history: Vo2MaxHistory,
    today: LocalDate,
    range: Span,
    locale: Locale,
    description: String,
    modifier: Modifier = Modifier,
) {
    val trend = history.trend ?: return
    val colors = chartColors()
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val ring = MaterialTheme.colorScheme.surfaceContainerLow
    val style = MaterialTheme.typography.labelSmall.copy(color = muted)
    val measurer = rememberTextMeasurer()
    val month = remember(locale) { DateTimeFormatter.ofPattern("MMM", locale) }
    val first = range.days?.let { today.minusDays(it - 1) } ?: trend.days.first().date
    val days = trend.days.filter { it.date >= first }
    val points = history.points.filter { it.date >= first }
    if (days.isEmpty()) return
    Canvas(modifier.fillMaxWidth().height(200.dp).semantics { contentDescription = description }) {
        val axis = 18.dp.toPx()
        val labelWidth = 32.dp.toPx()
        val plotWidth = size.width - labelWidth
        val plotHeight = size.height - axis
        val values = days.flatMap { listOf(it.value - it.sd, it.value + it.sd) } + points.map { it.value }
        val low = floor(values.min() - 0.5)
        val high = ceil(values.max() + 0.5)
        val span = (today.toEpochDay() - first.toEpochDay()).coerceAtLeast(1).toFloat()
        fun x(date: LocalDate) = (date.toEpochDay() - first.toEpochDay()) / span * plotWidth
        fun y(v: Double) = ((high - v) / (high - low) * plotHeight).toFloat()

        // Gridlines at whole numbers, about four of them.
        val step = maxOf(1.0, ceil((high - low) / 4))
        var tick = ceil(low / step) * step
        while (tick <= high) {
            drawLine(colors.grid, Offset(0f, y(tick)), Offset(plotWidth, y(tick)), 1.dp.toPx())
            val layout = measurer.measure("%.0f".format(Locale.ROOT, tick), style)
            drawText(
                layout,
                topLeft = Offset(
                    plotWidth + 6.dp.toPx(),
                    (y(tick) - layout.size.height / 2).coerceIn(
                        0f,
                        plotHeight - layout.size.height,
                    ),
                ),
            )
            tick += step
        }
        val band = Path().apply {
            days.forEachIndexed { i, d -> if (i == 0) moveTo(x(d.date), y(d.value + d.sd)) else lineTo(x(d.date), y(d.value + d.sd)) }
            days.asReversed().forEach { d -> lineTo(x(d.date), y(d.value - d.sd)) }
            close()
        }
        drawPath(band, colors.series[0].copy(alpha = BAND_ALPHA))
        // Estimates under the trend, so that the line stays on top.
        for (point in points) {
            val center = Offset(x(point.date), y(point.value))
            when (point.source) {
                Vo2MaxSource.PACINGLAB, Vo2MaxSource.DANIELS -> drawCircle(
                    colors.series[2].copy(alpha = POINT_ALPHA),
                    3.5.dp.toPx(),
                    center,
                    style = Stroke(1.5.dp.toPx()),
                )

                Vo2MaxSource.FITBIT -> {
                    drawCircle(ring, 5.dp.toPx(), center)
                    drawCircle(colors.series[1].copy(alpha = POINT_ALPHA), 4.dp.toPx(), center)
                }

                Vo2MaxSource.TEST, Vo2MaxSource.RACE -> Unit
            }
        }
        val line = Path().apply {
            moveTo(x(days[0].date), y(days[0].value))
            for (d in days.drop(1)) lineTo(x(d.date), y(d.value))
        }
        drawPath(line, colors.series[0], style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        for (point in points.filter { it.source == Vo2MaxSource.TEST || it.source == Vo2MaxSource.RACE }) {
            diamond(Offset(x(point.date), y(point.value)), 6.dp.toPx(), ink, ring)
        }

        // Over long ranges every other month, always including January, which shows the year instead.
        val months = if (span > 400) 2L else 1L
        var free = 0f
        var date = first.withDayOfMonth(1).plusMonths(1)
        while ((date.monthValue - 1) % months != 0L) date = date.plusMonths(1)
        while (!date.isAfter(today)) {
            val label = if (span > 300 && date.monthValue == 1) date.year.toString() else month.format(date)
            val layout = measurer.measure(label, style)
            if (x(date) >= free && x(date) + layout.size.width <= plotWidth) {
                drawLine(colors.baseline, Offset(x(date), plotHeight), Offset(x(date), plotHeight + 4.dp.toPx()), 1.dp.toPx())
                drawText(layout, topLeft = Offset(x(date) + 2.dp.toPx(), size.height - layout.size.height))
                free = x(date) + layout.size.width + 8.dp.toPx()
            }
            date = date.plusMonths(months)
        }
    }
}

private fun DrawScope.diamond(center: Offset, radius: Float, color: Color, ring: Color? = null) {
    fun shape(r: Float) = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x + r, center.y)
        lineTo(center.x, center.y + r)
        lineTo(center.x - r, center.y)
        close()
    }
    ring?.let { drawPath(shape(radius + 2.dp.toPx()), it) }
    drawPath(shape(radius), color)
}

/** What the add dialog records. */
private enum class EntryKind { LAB, RACE }

/**
 * Entering a lab test (the measured value) or a race or all-out time trial (distance and time, shown as its VDOT as
 * it is typed), with the date it was done.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TestDialog(
    today: LocalDate,
    onDismiss: () -> Unit,
    onSaveTest: (LocalDate, Double) -> Unit,
    onSaveRace: (RaceResult) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    var kind by rememberSaveable { mutableStateOf(EntryKind.LAB) }
    var epochDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var text by rememberSaveable { mutableStateOf("") }
    var distance by rememberSaveable { mutableStateOf("") }
    var time by rememberSaveable { mutableStateOf("") }
    var picking by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(epochDay)
    val value = text.replace(',', '.').toDoubleOrNull()?.takeIf { it in 20.0..95.0 }
    val race = raceOf(date, distance, time)
    val vdot = race?.let { DanielsGilbert.vdot(it.meters, it.seconds) }
    val valid = if (kind == EntryKind.LAB) value != null else vdot != null
    SlabDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vo2_add_test)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ChoiceRow(count = EntryKind.entries.size, selected = kind.ordinal, onSelect = { kind = EntryKind.entries[it] }) {
                    Text(
                        stringResource(
                            if (EntryKind.entries[it] ==
                                EntryKind.LAB
                            ) {
                                R.string.vo2_test_kind_lab
                            } else {
                                R.string.vo2_test_kind_race
                            },
                        ),
                    )
                }
                Text(
                    stringResource(if (kind == EntryKind.LAB) R.string.vo2_test_explained else R.string.vo2_race_explained),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(date.toString(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { picking = true }) { Text(stringResource(R.string.vo2_change_date)) }
                }
                if (kind == EntryKind.LAB) {
                    WellTextField(
                        value = text,
                        onValueChange = { text = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) },
                        label = { Text(stringResource(R.string.vo2_title)) },
                        suffix = { Text(stringResource(R.string.vo2_unit)) },
                        isError = text.isNotEmpty() && value == null,
                        supportingText = if (text.isNotEmpty() &&
                            value == null
                        ) {
                            ({ Text(stringResource(R.string.vo2_test_invalid)) })
                        } else {
                            null
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    val typed = distance.isNotEmpty() && time.isNotEmpty()
                    WellTextField(
                        value = distance,
                        onValueChange = { distance = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(6) },
                        label = { Text(stringResource(R.string.vo2_race_distance)) },
                        suffix = { Text(stringResource(R.string.vo2_race_km)) },
                        isError = typed && vdot == null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    WellTextField(
                        value = time,
                        onValueChange = { time = it.filter { c -> c.isDigit() || c == ':' || c == '.' }.take(8) },
                        label = { Text(stringResource(R.string.vo2_race_time)) },
                        placeholder = { Text(stringResource(R.string.vo2_race_time_hint)) },
                        isError = typed && vdot == null,
                        supportingText = when {
                            vdot != null -> ({ Text(stringResource(R.string.vo2_race_vdot, "%.1f".format(locale, vdot))) })
                            typed -> ({ Text(stringResource(R.string.vo2_race_invalid)) })
                            else -> null
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            DialogButton(onClick = {
                when (kind) {
                    EntryKind.LAB -> value?.let { onSaveTest(date, it) }
                    EntryKind.RACE -> race?.takeIf { vdot != null }?.let(onSaveRace)
                }
            }, enabled = valid, main = true) { Text(stringResource(R.string.vo2_save)) }
        },
        dismissButton = { DialogButton(onClick = onDismiss) { Text(stringResource(R.string.vo2_cancel)) } },
    )
    if (picking) {
        val todayMillis = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayMillis
            },
        )
        SlabDatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                DialogButton(onClick = {
                    state.selectedDateMillis?.let { epochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                    picking = false
                }, main = true) { Text(stringResource(R.string.vo2_ok)) }
            },
            dismissButton = { DialogButton(onClick = { picking = false }) { Text(stringResource(R.string.vo2_cancel)) } },
        ) { DatePicker(state = state) }
    }
}

/** A race from typed text: a distance in km and a time as h:mm:ss, mm:ss or m:ss; null when either cannot be read. */
internal fun raceOf(date: LocalDate, kilometres: String, time: String): RaceResult? {
    val meters = kilometres.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { it * 1000 } ?: return null
    val parts = time.split(':')
    if (parts.size !in 2..3) return null
    val numbers = parts.dropLast(1).map { it.toIntOrNull()?.toDouble() ?: return null } + (parts.last().toDoubleOrNull() ?: return null)
    // Minutes and seconds after the first part stay under 60.
    if (numbers.drop(1).any { it >= 60 }) return null
    val seconds = numbers.fold(0.0) { total, part -> total * 60 + part }
    return RaceResult(date, meters, seconds).takeIf { seconds > 0 }
}

private fun signedOneDecimal(value: Double, locale: Locale): String {
    val text = "%.1f".format(locale, kotlin.math.abs(value))
    return when {
        value >= 0.05 -> "+$text"
        value <= -0.05 -> "−$text"
        else -> text
    }
}

private const val BAND_ALPHA = 0.18f
private const val POINT_ALPHA = 0.85f

/**
 * Today's VO2max against healthy people of the same sex (HUNT3): the fitness age, and with a birth date
 * the athlete's age and the average at that age. Always from PacingLab's estimate; [FitnessAgeLine] says so when the
 * card shows another method.
 */
data class FitnessComparison(val fitnessAge: Double, val age: Int?, val averageAtAge: Double?)

@Composable
private fun FitnessAgeLine(comparison: FitnessComparison, locale: Locale, modifier: Modifier = Modifier, from: Double? = null) {
    val fitnessAge = comparison.fitnessAge.roundToInt()
    val atLimit = comparison.fitnessAge <= FitnessAge.RANGE.start
    Column(modifier) {
        Text(
            text = stringResource(if (atLimit) R.string.vo2_fitness_age_youngest else R.string.vo2_fitness_age, fitnessAge),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = if (comparison.age != null && comparison.averageAtAge != null) {
                stringResource(R.string.vo2_fitness_age_compared, comparison.age, "%.0f".format(locale, comparison.averageAtAge))
            } else {
                stringResource(R.string.vo2_fitness_age_no_birth_date)
            },
            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        from?.let {
            Text(
                text = stringResource(R.string.vo2_fitness_age_from_pacinglab, "%.1f".format(locale, it)),
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
