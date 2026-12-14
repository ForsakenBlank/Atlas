package com.forsakenblank.atlas.ui.track

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.forsakenblank.atlas.data.LogEntry
import com.forsakenblank.atlas.data.Tracker
import com.forsakenblank.atlas.ui.common.AtlasCard
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.IconButton
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// a year of days in columns of weeks, darker the more was logged, like a GitHub contribution grid
@Composable
fun TrackerHeatmap(tracker: Tracker, logs: List<LogEntry>, accent: Color) {
    val zone = ZoneId.systemDefault()
    var year by remember { mutableStateOf(LocalDate.now().year) }
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    LaunchedEffect(year) { picked = null }
    val values = remember(logs, tracker) {
        logs.groupBy { Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }
            .mapValues { (_, dayLogs) -> dayValue(tracker, dayLogs) ?: 0.0 }
    }
    val first = LocalDate.of(year, 1, 1)
    val last = LocalDate.of(year, 12, 31)
    val start = first.minusDays((first.dayOfWeek.value - 1).toLong())
    val weeks = ((last.toEpochDay() - start.toEpochDay()) / 7 + 1).toInt()
    val top = values.filterKeys { it.year == year }.values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    val goal = tracker.dailyGoal?.takeIf { it > 0 && GoalPeriod.of(tracker.goalPeriod) == GoalPeriod.DAY }?.toDouble()
    val empty = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    val earliest = values.keys.minOrNull()?.year ?: LocalDate.now().year

    AtlasCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Year at a glance", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { year-- }, enabled = year > earliest) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Year before")
                }
                Text("$year", style = MaterialTheme.typography.labelLarge)
                IconButton(onClick = { year++ }, enabled = year < LocalDate.now().year) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Year after")
                }
            }
            val cell = 12.dp
            val gap = 3.dp
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                Canvas(
                    Modifier
                        .width((cell + gap) * weeks)
                        .height((cell + gap) * 7)
                        .pointerInput(year, weeks) {
                            detectTapGestures { at ->
                                val step = (cell + gap).toPx()
                                val day = start.plusDays((at.x / step).toInt() * 7L + (at.y / step).toInt().coerceIn(0, 6))
                                picked = day.takeIf { it.year == year }
                            }
                        },
                ) {
                    val size = cell.toPx()
                    val step = (cell + gap).toPx()
                    for (w in 0 until weeks) {
                        for (d in 0 until 7) {
                            val day = start.plusDays(w * 7L + d)
                            if (day.year != year) continue
                            val value = values[day] ?: 0.0
                            val share = if (goal != null) (value / goal).coerceIn(0.0, 1.0) else (value / top).coerceIn(0.0, 1.0)
                            val color = if (value <= 0.0) empty else accent.copy(alpha = (0.25f + 0.75f * share.toFloat()))
                            drawRoundRect(color, Offset(w * step, d * step), Size(size, size), CornerRadius(size / 4))
                            if (day == picked) {
                                drawRoundRect(Color.White.copy(alpha = 0.8f), Offset(w * step, d * step), Size(size, size), CornerRadius(size / 4), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                            }
                        }
                    }
                }
            }
            val shownDay = picked
            Text(
                if (shownDay == null) {
                    "${values.count { it.key.year == year && it.value > 0 }} days logged in $year. Tap a day to see it."
                } else {
                    val value = values[shownDay] ?: 0.0
                    shownDay.format(DateTimeFormatter.ofPattern("EEE d MMM")) + ": " + if (value <= 0.0) "nothing logged" else formatNumber(value) + (tracker.unit?.let { " $it" } ?: "")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
