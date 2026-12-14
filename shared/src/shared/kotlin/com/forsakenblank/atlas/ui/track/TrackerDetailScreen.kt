package com.forsakenblank.atlas.ui.track

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import com.forsakenblank.atlas.util.ChartGroup
import com.forsakenblank.atlas.util.StatRange
import com.forsakenblank.atlas.util.chartBuckets
import com.forsakenblank.atlas.util.chartGroups
import com.forsakenblank.atlas.util.defaultChartGroup
import com.forsakenblank.atlas.util.periodAverages
import com.forsakenblank.atlas.util.rollingAverage
import androidx.compose.runtime.LaunchedEffect
import com.forsakenblank.atlas.data.Tracker
import androidx.compose.material3.InputChip
import com.forsakenblank.atlas.util.formatMinuteOfDay
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.StackedLineChart
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import com.forsakenblank.atlas.util.statPeriod
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import com.forsakenblank.atlas.ui.common.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import com.forsakenblank.atlas.ui.common.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import com.forsakenblank.atlas.ui.common.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.forsakenblank.atlas.data.Aggregate
import com.forsakenblank.atlas.data.AtlasRepository
import com.forsakenblank.atlas.data.LogEntry
import com.forsakenblank.atlas.data.TrackerKind
import com.forsakenblank.atlas.data.TrackerWithItem
import com.forsakenblank.atlas.ui.AtlasNavigator
import com.forsakenblank.atlas.ui.common.ColorRow
import com.forsakenblank.atlas.ui.common.atlasViewModel
import com.forsakenblank.atlas.ui.common.toItemColor
import com.forsakenblank.atlas.ui.settings.ConfirmDialog
import com.forsakenblank.atlas.ui.theme.LocalSettings
import com.forsakenblank.atlas.util.formatDay
import com.forsakenblank.atlas.util.formatDuration
import com.forsakenblank.atlas.util.formatTime
import com.forsakenblank.atlas.util.streaks
import com.forsakenblank.atlas.util.toLocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalCoroutinesApi::class)
class TrackerDetailViewModel(private val id: Long, private val repo: AtlasRepository) : ViewModel() {

    val tracker = repo.observeTracker(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val logs = repo.logs(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // other trackers drawn on the same chart
    val others = repo.everyTracker().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val compareIds = MutableStateFlow<List<Long>>(emptyList())
    val compared = combine(compareIds, others) { ids, all -> ids.mapNotNull { id -> all.firstOrNull { it.item.id == id } } }
        .flatMapLatest { picked ->
            if (picked.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(picked.map { t -> repo.logs(t.item.id) }) { logs -> picked.zip(logs.toList()) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setArchived(archived: Boolean) {
        viewModelScope.launch { repo.setArchived(listOf(id), archived) }
    }

    fun deleteLog(entry: LogEntry) {
        viewModelScope.launch { repo.deleteLog(entry.id) }
    }

    fun cancelTimer() {
        viewModelScope.launch { repo.cancelTimer(id) }
    }

    fun save(name: String, color: Int?, edited: Tracker) {
        val current = tracker.value ?: return
        viewModelScope.launch {
            repo.rename(current.item.copy(color = color), name)
            repo.updateTracker(edited)
        }
    }

    fun logValue(value: Double, note: String?) {
        viewModelScope.launch { repo.logValue(id, value, note) }
    }

    fun logPast(day: LocalDate, count: Int, value: Double, seconds: Long?, note: String?) {
        viewModelScope.launch { repo.logPast(id, day, count, value, seconds, note) }
    }

    fun tap() {
        viewModelScope.launch { repo.tap(id) }
    }

    fun moveToTrash(done: () -> Unit) {
        val current = tracker.value ?: return
        viewModelScope.launch {
            repo.moveToTrash(current.item)
            done()
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackerDetailScreen(id: Long, navigator: AtlasNavigator) {
    val vm = atlasViewModel { TrackerDetailViewModel(id, it.repository) }
    val tracker by vm.tracker.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val settings = LocalSettings.current
    var menuOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var logging by remember { mutableStateOf(false) }
    var loggingPast by remember { mutableStateOf(false) }
    var range by rememberSaveable { mutableStateOf(StatRange.WEEK) }
    var offset by rememberSaveable { mutableStateOf(0) }           // how many weeks, months or years back
    var chosenGroup by rememberSaveable { mutableStateOf<ChartGroup?>(null) }
    var lineChart by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }  // the bar that was tapped
    // timers show minutes first, a tap on the total goes on to hours, then days, then round again
    var timeUnit by rememberSaveable { mutableStateOf(TimeUnitView.MINUTES) }
    var confirmDelete by remember { mutableStateOf<LogEntry?>(null) }
    // a line can show the average of each point and the ones before it instead of the raw numbers
    var smoothing by rememberSaveable { mutableStateOf(false) }
    var window by rememberSaveable { mutableStateOf(7) }
    var sharedScale by rememberSaveable { mutableStateOf(false) }
    var choosingCompare by remember { mutableStateOf(false) }
    // the history below the chart loads a page at a time as it scrolls into view
    var shownLogs by rememberSaveable { mutableStateOf(LOG_PAGE) }
    val compared by vm.compared.collectAsStateWithLifecycle()
    val compareIds by vm.compareIds.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tracker?.item?.name.orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = { navigator.back() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "More") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                editing = true
                            },
                        )
                        val archived = tracker?.item?.archived == true
                        DropdownMenuItem(
                            text = { Text(if (archived) "Unarchive" else "Archive") },
                            leadingIcon = { Icon(if (archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                vm.setArchived(!archived)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Move to trash") },
                            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                vm.moveToTrash { navigator.back() }
                            },
                        )
                    }
                },
            )
        },
    ) { padding ->
        val t = tracker ?: return@Scaffold
        val accent = t.item.color.toItemColor(MaterialTheme.colorScheme.secondary)
        val byDay = remember(logs) { logs.groupBy { it.timestamp.toLocalDate() } }
        val streak = remember(byDay) { streaks(byDay.keys) }
        val archived = t.item.archived
        // an archived tracker only covers the days it was tracked, so its charts end on the last one
        val today = if (archived) byDay.keys.maxOrNull() ?: LocalDate.now() else LocalDate.now()
        val kind = t.tracker.kind
        val unitLabel = if (kind == TrackerKind.TIMER) "min" else t.tracker.unit.orEmpty()
        // totals make sense for counts and sums, averages for ratings and things like weight
        val averages = kind == TrackerKind.RATING || (kind == TrackerKind.NUMBER && t.tracker.aggregate != null && t.tracker.aggregate != Aggregate.SUM)
        val firstDay = byDay.keys.minOrNull() ?: today
        val period = statPeriod(range, offset, today, firstDay)
        val start = period.start
        val end = period.endInclusive
        val inRange = byDay.filterKeys { it >= start && it <= end }
        val rangeValues = inRange.mapNotNull { (_, dayLogs) -> dayValue(t.tracker, dayLogs) }
        val periodName = when (range) {
            StatRange.WEEK -> if (offset == 0 && !archived) "Last 7 days" else "${start.format(DateTimeFormatter.ofPattern("d MMM"))} to ${end.format(DateTimeFormatter.ofPattern("d MMM yyyy"))}"
            StatRange.MONTH -> start.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
            StatRange.YEAR -> "${start.year}"
            StatRange.ALL -> "All time"
        }
        val rangeLabel = (if (averages) "Average" else "Total") + if (kind == TrackerKind.TIMER) " (tap to change unit)" else ""
        fun show(value: Double): String =
            if (kind == TrackerKind.TIMER) timeUnit.format(value) else "${formatNumber(value)} $unitLabel".trim()
        val rangeStat = when {
            rangeValues.isEmpty() -> "None"
            averages -> show(rangeValues.average())
            else -> show(rangeValues.sum())
        }
        val groups = chartGroups(period)
        val group = chosenGroup?.takeIf { it in groups } ?: defaultChartGroup(period)
        val buckets = chartBuckets(period, group)
        val values = buckets.map { bucket -> bucketValue(t.tracker, byDay, firstDay, bucket, averages) ?: 0.0 }
        val comparedByDay = remember(compared) { compared.map { (other, otherLogs) -> other to otherLogs.groupBy { it.timestamp.toLocalDate() } } }
        val comparing = compared.isNotEmpty()
        val asLine = lineChart || comparing
        val smooth = asLine && smoothing && window > 1
        // every line on the chart: this tracker first, then the ones picked to compare with it
        val series = buildList {
            fun line(name: String, tr: Tracker, days: Map<LocalDate, List<LogEntry>>, color: Color, unit: String) {
                val avg = tr.kind == TrackerKind.RATING || (tr.kind == TrackerKind.NUMBER && tr.aggregate != null && tr.aggregate != Aggregate.SUM)
                val first = days.keys.minOrNull() ?: today
                val points = if (smooth) {
                    rollingAverage(buckets, group, window) { b -> bucketValue(tr, days, first, b, avg) }
                } else {
                    buckets.map { b -> bucketValue(tr, days, first, b, avg) ?: 0.0 }
                }
                add(ChartSeries(name, points, color, unit))
            }
            line(t.item.name, t.tracker, byDay, accent, unitLabel)
            comparedByDay.forEachIndexed { i, (other, otherDays) ->
                val color = other.item.color.toItemColor(COMPARE_COLOURS[i % COMPARE_COLOURS.size])
                val unit = if (other.tracker.kind == TrackerKind.TIMER) "min" else other.tracker.unit.orEmpty()
                line(other.item.name, other.tracker, otherDays, color, unit)
            }
        }
        val bucketName = { i: Int ->
            buckets[i].start.format(
                DateTimeFormatter.ofPattern(
                    when (group) {
                        ChartGroup.DAY -> "EEE d MMM yyyy"
                        ChartGroup.MONTH -> "MMMM yyyy"
                        ChartGroup.YEAR -> "yyyy"
                    },
                ),
            )
        }
        // shared over the days since the first log, days with nothing logged count
        val covered = maxOf(start, firstDay)
        val perPeriod = if (!averages && covered <= end) periodAverages(rangeValues.sum(), covered, end) else null
        val todaySummary = TrackerSummary(
            item = t.item,
            tracker = t.tracker,
            todayCount = byDay[today].orEmpty().size,
            todaySeconds = byDay[today].orEmpty().sumOf { it.durationSeconds ?: 0L },
            todayValue = dayValue(t.tracker, byDay[today].orEmpty()).takeIf { byDay[today].orEmpty().isNotEmpty() },
        )

        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (t.tracker.runningSince != null) {
                item {
                    OutlinedButton(onClick = vm::cancelTimer, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Close, contentDescription = null)
                        Text("  Discard the running timer")
                    }
                }
            }
            if (archived) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Archive, contentDescription = null)
                            Text(
                                "Archived. It isn't tracked any more and its charts cover the days it was. Delete it by hand to remove it.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                            )
                            TextButton(onClick = { vm.setArchived(false) }) { Text("Unarchive") }
                        }
                    }
                }
            }
            if (!archived) item {
                when (kind) {
                    TrackerKind.NUMBER, TrackerKind.RATING -> Button(onClick = { logging = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (kind == TrackerKind.RATING) "Rate today" else "Log an amount")
                    }
                    TrackerKind.COUNTER -> Button(onClick = vm::tap, modifier = Modifier.fillMaxWidth()) {
                        Text("Log one now (${todaySummary.todayLabel()})")
                    }
                    else -> Text(todaySummary.todayLabel(), style = MaterialTheme.typography.titleMedium)
                }
            }
            if (!archived) item {
                OutlinedButton(onClick = { loggingPast = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Log something in the past")
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Current streak", "${streak.current} d", Modifier.weight(1f))
                    StatCard("Best streak", "${streak.best} d", Modifier.weight(1f))
                }
            }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatRange.entries.forEach { r ->
                        FilterChip(
                            selected = range == r,
                            onClick = {
                                range = r
                                offset = 0
                                picked = null
                            },
                            label = { Text(r.label) },
                        )
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (range != StatRange.ALL) {
                        IconButton(
                            onClick = {
                                offset++
                                picked = null
                            },
                            enabled = start > firstDay,
                        ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Further back") }
                    }
                    Text(periodName, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    if (range != StatRange.ALL) {
                        IconButton(
                            onClick = {
                                offset--
                                picked = null
                            },
                            enabled = offset > 0,
                        ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Forward") }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        rangeLabel,
                        rangeStat,
                        Modifier.weight(1f),
                        onClick = if (kind == TrackerKind.TIMER) ({ timeUnit = timeUnit.next() }) else null,
                    )
                    StatCard("Days logged", "${inRange.size}", Modifier.weight(1f))
                }
            }
            if (perPeriod != null) {
                item {
                    val cards = buildList {
                        add("Average a day" to perPeriod.perDay)
                        if (range == StatRange.YEAR || range == StatRange.ALL) add("Average a month" to perPeriod.perMonth)
                        if (range == StatRange.ALL) add("Average a year" to perPeriod.perYear)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        cards.forEach { (label, value) ->
                            StatCard(label, show(value), Modifier.weight(1f), onClick = if (kind == TrackerKind.TIMER) ({ timeUnit = timeUnit.next() }) else null)
                        }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !asLine, enabled = !comparing, onClick = { lineChart = false }, label = { Text("Bars") })
                            FilterChip(selected = asLine, onClick = { lineChart = true }, label = { Text("Line") })
                            if (groups.size > 1) {
                                groups.forEach { g ->
                                    FilterChip(
                                        selected = group == g,
                                        onClick = {
                                            chosenGroup = g
                                            picked = null
                                        },
                                        label = { Text(g.label) },
                                    )
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = smooth,
                                onClick = {
                                    if (!asLine) lineChart = true
                                    smoothing = !smooth
                                },
                                label = { Text("Average") },
                            )
                            FilterChip(
                                selected = comparing,
                                onClick = { choosingCompare = true },
                                leadingIcon = { Icon(Icons.Outlined.StackedLineChart, contentDescription = null) },
                                label = { Text(if (comparing) "Comparing ${compared.size}" else "Compare") },
                            )
                            if (comparing) {
                                FilterChip(selected = sharedScale, onClick = { sharedScale = !sharedScale }, label = { Text("Same scale") })
                            }
                        }
                        if (smooth) {
                            val unitName = when (group) {
                                ChartGroup.DAY -> "days"
                                ChartGroup.MONTH -> "months"
                                ChartGroup.YEAR -> "years"
                            }
                            Text(
                                "Each point is the average of the last $window $unitName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Slider(
                                value = window.toFloat(),
                                onValueChange = { window = it.toInt().coerceIn(2, MAX_WINDOW) },
                                valueRange = 2f..MAX_WINDOW.toFloat(),
                                steps = MAX_WINDOW - 3,
                            )
                        }
                        val shown = picked?.takeIf { it in values.indices }
                        Text(
                            when {
                                shown == null -> "Tap the chart for one ${group.name.lowercase()}"
                                series.size == 1 -> "${bucketName(shown)}: ${show(series[0].values[shown])}"
                                else -> bucketName(shown)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (shown != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TrackerChart(
                            series = series,
                            goal = if (series.size > 1 || smooth) null else if (kind == TrackerKind.RATING) 5f else t.tracker.dailyGoal?.toFloat().takeIf { group == ChartGroup.DAY },
                            line = asLine,
                            sharedScale = sharedScale,
                            picked = shown,
                            onPick = { picked = it },
                        )
                        Row {
                            Text(bucketName(0), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                            Text(bucketName(buckets.lastIndex), style = MaterialTheme.typography.labelSmall)
                        }
                        if (series.size > 1) {
                            series.forEach { line ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(line.color))
                                    Spacer(Modifier.width(8.dp))
                                    Text(line.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    if (shown != null) {
                                        Text(
                                            "${formatNumber(line.values[shown])} ${line.unit}".trim(),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            if (!sharedScale) {
                                Text(
                                    "Each line has its own scale so their trends can be compared. Turn on Same scale to compare amounts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            if (logs.isNotEmpty()) item(key = "heatmap") { TrackerHeatmap(t.tracker, logs, accent) }
            item { Text("History", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
            if (logs.isEmpty()) {
                item {
                    Text(
                        "Nothing logged yet. Tap the tracker on Home or in Track to log.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(logs.take(shownLogs), key = { it.id }) { entry ->
                val detail = listOfNotNull(
                    entry.durationSeconds?.let { formatDuration(it) },
                    when (kind) {
                        TrackerKind.NUMBER -> "${formatNumber(entry.value)} ${t.tracker.unit.orEmpty()}".trim()
                        TrackerKind.RATING -> "${entry.value.toInt()} of 5 stars"
                        else -> null
                    },
                    entry.note,
                ).joinToString(", ")
                ListItem(
                    headlineContent = { Text("${formatDay(entry.timestamp)}, ${formatTime(entry.timestamp, settings.use24Hour)}") },
                    supportingContent = if (detail.isNotEmpty()) {
                        { Text(detail) }
                    } else {
                        null
                    },
                    trailingContent = {
                        IconButton(onClick = { if (settings.confirmLogDelete) confirmDelete = entry else vm.deleteLog(entry) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete entry")
                        }
                    },
                )
                HorizontalDivider()
            }
            if (shownLogs < logs.size) {
                item(key = "more-logs") {
                    // runs once this row scrolls into view, then the next page appears above it
                    LaunchedEffect(shownLogs) { shownLogs += LOG_PAGE }
                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                }
            }
        }
    }

    val t = tracker
    if (editing && t != null) {
        EditTrackerDialog(
            tracker = t,
            onDismiss = { editing = false },
            onSave = { name, color, edited ->
                vm.save(name, color, edited)
                editing = false
            },
        )
    }
    if (loggingPast && t != null) {
        PastLogDialog(
            kind = t.tracker.kind,
            name = t.item.name,
            unit = t.tracker.unit,
            onDismiss = { loggingPast = false },
            onSave = { day, count, value, seconds, note ->
                vm.logPast(day, count, value, seconds, note)
                loggingPast = false
            },
        )
    }
    if (logging && t != null) {
        val todayLogs = logs.filter { it.timestamp.toLocalDate() == LocalDate.now() }
        LogValueDialog(
            summary = TrackerSummary(t.item, t.tracker, todayLogs.size, 0L, dayValue(t.tracker, todayLogs).takeIf { todayLogs.isNotEmpty() }),
            onDismiss = { logging = false },
            onLog = { value, note ->
                vm.logValue(value, note)
                logging = false
            },
        )
    }
    if (choosingCompare && t != null) {
        val others by vm.others.collectAsStateWithLifecycle()
        CompareDialog(
            choices = others.filter { it.item.id != t.item.id },
            picked = compareIds,
            onDismiss = { choosingCompare = false },
            onPick = { ids ->
                vm.compareIds.value = ids
                picked = null
                choosingCompare = false
            },
        )
    }
    confirmDelete?.let { entry ->
        ConfirmDialog(
            title = "Delete this entry?",
            body = "${formatDay(entry.timestamp)}, ${formatTime(entry.timestamp, settings.use24Hour)}",
            button = "Delete",
            onDismiss = { confirmDelete = null },
        ) { vm.deleteLog(entry) }
    }
}

// the unit a timer total is shown in
private enum class TimeUnitView {
    MINUTES, HOURS, DAYS;

    fun next() = entries[(ordinal + 1) % entries.size]

    // the total comes in as minutes
    fun format(minutes: Double): String = when (this) {
        MINUTES -> "${formatNumber(minutes)} min"
        HOURS -> "${formatNumber(minutes / 60.0)} h"
        DAYS -> "${formatNumber(minutes / 1440.0)} d"
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Card(modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

private const val LOG_PAGE = 40
private const val MAX_WINDOW = 30

// lines picked to compare with get these when they have no colour of their own
private val COMPARE_COLOURS = listOf(
    Color(0xFFE57373), Color(0xFF64B5F6), Color(0xFF81C784), Color(0xFFFFB74D), Color(0xFFBA68C8), Color(0xFF4DD0E1),
)

private class ChartSeries(val name: String, val values: List<Double>, val color: Color, val unit: String)

// one bar or point: the total, or the average of the days logged for ratings and the like. nothing before the first log
private fun bucketValue(
    tracker: Tracker,
    byDay: Map<LocalDate, List<LogEntry>>,
    firstDay: LocalDate,
    bucket: ClosedRange<LocalDate>,
    averages: Boolean,
): Double? {
    if (bucket.endInclusive < firstDay) return null
    val perDay = ArrayList<Double>()
    var day = bucket.start
    while (day <= bucket.endInclusive) {
        byDay[day]?.let { dayValue(tracker, it) }?.let(perDay::add)
        day = day.plusDays(1)
    }
    return if (averages) perDay.average().takeIf { perDay.isNotEmpty() } else perDay.sum()
}

@Composable
private fun CompareDialog(choices: List<TrackerWithItem>, picked: List<Long>, onDismiss: () -> Unit, onPick: (List<Long>) -> Unit) {
    var chosen by remember { mutableStateOf(picked) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compare with") },
        text = {
            if (choices.isEmpty()) {
                Text("There are no other trackers yet.")
            } else {
                LazyColumn {
                    items(choices, key = { it.item.id }) { other ->
                        val id = other.item.id
                        Row(
                            Modifier.fillMaxWidth().clickable { chosen = if (id in chosen) chosen - id else chosen + id },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = id in chosen, onCheckedChange = { chosen = if (it) chosen + id else chosen - id })
                            Column(Modifier.weight(1f)) {
                                Text(other.item.name)
                                Text(
                                    other.tracker.kind.label + if (other.item.archived) " · archived" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onPick(chosen) }) { Text("Show") } },
        dismissButton = {
            TextButton(onClick = { if (picked.isEmpty()) onDismiss() else onPick(emptyList()) }) { Text(if (picked.isEmpty()) "Cancel" else "Stop comparing") }
        },
    )
}

@Composable
private fun TrackerChart(series: List<ChartSeries>, goal: Float?, line: Boolean, sharedScale: Boolean, picked: Int?, onPick: (Int) -> Unit) {
    val first = series.first()
    val count = first.values.size
    val track = first.color.copy(alpha = 0.15f)
    val faded = first.color.copy(alpha = 0.45f)
    val goalColor = MaterialTheme.colorScheme.outline
    val pickColor = MaterialTheme.colorScheme.outlineVariant
    val latest = rememberUpdatedState(onPick)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(180.dp)
            .pointerInput(count) {
                detectTapGestures { at ->
                    latest.value(((at.x / size.width) * count).toInt().coerceIn(0, count - 1))
                }
            },
    ) {
        if (count == 0) return@Canvas
        val shared = maxOf(series.maxOf { s -> s.values.maxOrNull() ?: 0.0 }.toFloat(), goal ?: 0f, 1f)
        fun maxOf(s: ChartSeries) = if (sharedScale || series.size == 1) shared else maxOf((s.values.maxOrNull() ?: 0.0).toFloat(), 0.0001f)
        val slot = size.width / count
        // a little room at the top so a peak's dot isn't cut in half
        val h = size.height * 0.94f
        val top = size.height - h
        if (line) {
            if (picked != null) {
                val x = picked * slot + slot / 2
                drawLine(pickColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2f)
            }
            series.forEach { s ->
                val max = maxOf(s)
                val points = s.values.mapIndexed { i, v -> Offset(i * slot + slot / 2, top + h - h * (v.toFloat() / max)) }
                val path = Path()
                points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
                drawPath(path, s.color, style = Stroke(width = 5f))
                // dots only while there is room for them
                if (count <= 60) points.forEachIndexed { i, p -> drawCircle(s.color, if (i == picked) 11f else 5f, p) }
                else picked?.let { drawCircle(s.color, 9f, points[it]) }
            }
        } else {
            val max = shared
            val barWidth = slot * 0.62f
            first.values.forEachIndexed { i, v ->
                val x = i * slot + (slot - barWidth) / 2
                drawRoundRect(track, Offset(x, 0f), Size(barWidth, size.height), CornerRadius(6f, 6f))
                val bar = size.height * (v.toFloat() / max)
                if (bar > 0f) {
                    val fill = if (picked == null || picked == i) first.color else faded
                    drawRoundRect(fill, Offset(x, size.height - bar), Size(barWidth, bar), CornerRadius(6f, 6f))
                }
            }
        }
        if (goal != null && goal > 0f) {
            val y = if (line) top + h - h * (goal / shared) else size.height - size.height * (goal / shared)
            drawLine(goalColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditTrackerDialog(
    tracker: TrackerWithItem,
    onDismiss: () -> Unit,
    onSave: (String, Int?, Tracker) -> Unit,
) {
    val kind = tracker.tracker.kind
    var period by remember { mutableStateOf(GoalPeriod.of(tracker.tracker.goalPeriod)) }
    var group by remember { mutableStateOf(tracker.tracker.groupName.orEmpty()) }
    var reminders by remember { mutableStateOf(parseReminderTimes(tracker.tracker.reminders)) }
    var newTime by remember { mutableStateOf("") }
    var name by remember { mutableStateOf(tracker.item.name) }
    var color by remember { mutableStateOf(tracker.item.color) }
    var goal by remember { mutableStateOf(tracker.tracker.dailyGoal?.toString().orEmpty()) }
    var unit by remember { mutableStateOf(tracker.tracker.unit.orEmpty()) }
    var aggregate by remember { mutableStateOf(tracker.tracker.aggregate ?: Aggregate.SUM) }
    var showOnHome by remember { mutableStateOf(tracker.tracker.showOnHome) }
    var showOnCalendar by remember { mutableStateOf(tracker.tracker.showOnCalendar) }
    val hasGoal = kind == TrackerKind.COUNTER || kind == TrackerKind.TIMER || kind == TrackerKind.NUMBER
    val hasUnit = kind == TrackerKind.COUNTER || kind == TrackerKind.NUMBER

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit tracker") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                if (hasGoal || kind == TrackerKind.YES_NO) {
                    Text("Goal for each", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GoalPeriod.entries.forEach { p ->
                            FilterChip(selected = period == p, onClick = { period = p }, label = { Text(p.label) })
                        }
                    }
                }
                if (hasGoal || (kind == TrackerKind.YES_NO && period != GoalPeriod.DAY)) {
                    val what = when {
                        kind == TrackerKind.YES_NO -> "Days ${period.span}"
                        kind == TrackerKind.TIMER -> "Minutes ${if (period == GoalPeriod.DAY) "a day" else period.span}"
                        else -> "Goal ${if (period == GoalPeriod.DAY) "a day" else period.span}"
                    }
                    OutlinedTextField(
                        value = goal,
                        onValueChange = { v -> goal = v.filter(Char::isDigit).take(6) },
                        label = { Text(what) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                OutlinedTextField(
                    value = group,
                    onValueChange = { group = it.take(32) },
                    label = { Text("Group") },
                    supportingText = { Text("Trackers with the same group show together on one card in Track") },
                    singleLine = true,
                )
                Text("Reminders", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    reminders.forEach { minute ->
                        InputChip(
                            selected = false,
                            onClick = { reminders = reminders - minute },
                            label = { Text(formatMinuteOfDay(minute, LocalSettings.current.use24Hour)) },
                            trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newTime,
                        onValueChange = { newTime = it.filter { c -> c.isDigit() || c == ':' }.take(5) },
                        label = { Text("Time, like 20:30") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    val parsed = parseClockTime(newTime)
                    TextButton(enabled = parsed != null, onClick = {
                        if (parsed != null) reminders = (reminders + parsed).distinct().sorted()
                        newTime = ""
                    }) { Text("Add") }
                }
                if (hasUnit) {
                    OutlinedTextField(value = unit, onValueChange = { unit = it.take(16) }, label = { Text("Unit") }, singleLine = true)
                }
                if (kind == TrackerKind.NUMBER) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Aggregate.entries.forEach { a ->
                            FilterChip(selected = aggregate == a, onClick = { aggregate = a }, label = { Text(a.label) })
                        }
                    }
                }
                ColorRow(selected = color, onSelect = { color = it })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Show on Home", modifier = Modifier.weight(1f))
                    Switch(checked = showOnHome, onCheckedChange = { showOnHome = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Show on the calendar")
                        Text(
                            "Off keeps it off the day cells, the full day view still lists it",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = showOnCalendar, onCheckedChange = { showOnCalendar = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val goalAllowed = hasGoal || (kind == TrackerKind.YES_NO && period != GoalPeriod.DAY)
                    onSave(
                        name.trim(),
                        color,
                        tracker.tracker.copy(
                            dailyGoal = goal.toIntOrNull()?.takeIf { it > 0 && goalAllowed },
                            showOnHome = showOnHome,
                            unit = unit.trim().takeIf { it.isNotEmpty() && hasUnit },
                            aggregate = if (kind == TrackerKind.NUMBER) aggregate else null,
                            showOnCalendar = showOnCalendar,
                            goalPeriod = period.code,
                            groupName = group.trim().ifEmpty { null },
                            reminders = reminders.takeIf { it.isNotEmpty() }?.joinToString(","),
                        ),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
