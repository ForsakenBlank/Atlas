package com.forsakenblank.atlas.ui.track

import com.forsakenblank.atlas.data.Aggregate
import com.forsakenblank.atlas.data.AtlasRepository
import com.forsakenblank.atlas.data.Item
import com.forsakenblank.atlas.data.LogEntry
import com.forsakenblank.atlas.data.Tracker
import com.forsakenblank.atlas.data.TrackerDay
import com.forsakenblank.atlas.data.TrackerKind
import com.forsakenblank.atlas.data.TrackerWithItem
import com.forsakenblank.atlas.util.formatDuration
import com.forsakenblank.atlas.util.startOfDay
import com.forsakenblank.atlas.util.streaks
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class TrackerSummary(
    val item: Item,
    val tracker: Tracker,
    val todayCount: Int,
    val todaySeconds: Long,
    val todayValue: Double? = null, // number and rating trackers, null when nothing is logged today
    val streak: Int = 0,
    // the same three for this week or month, when the goal is for a week or a month
    val periodCount: Int = todayCount,
    val periodSeconds: Long = todaySeconds,
    val periodValue: Double? = todayValue,
) {
    val id: Long get() = item.id
    val kind: TrackerKind get() = tracker.kind
    val running: Boolean get() = tracker.runningSince != null
    val doneToday: Boolean get() = todayCount > 0
    val aggregate: Aggregate get() = tracker.aggregate ?: Aggregate.SUM

    val period: GoalPeriod get() = GoalPeriod.of(tracker.goalPeriod)

    // null when there is no goal to measure against
    val progress: Float?
        get() = when (kind) {
            TrackerKind.YES_NO -> if (period == GoalPeriod.DAY) {
                if (doneToday) 1f else 0f
            } else {
                // a weekly yes or no goal counts the days ticked, like the gym 3 times a week
                tracker.dailyGoal?.takeIf { it > 0 }?.let { periodCount / it.toFloat() } ?: if (doneToday) 1f else 0f
            }
            TrackerKind.COUNTER -> tracker.dailyGoal?.takeIf { it > 0 }?.let { periodCount / it.toFloat() }
            TrackerKind.TIMER -> tracker.dailyGoal?.takeIf { it > 0 }?.let { periodSeconds / (it * 60f) }
            TrackerKind.NUMBER -> tracker.dailyGoal?.takeIf { it > 0 }?.let { ((periodValue ?: 0.0) / it).toFloat() }
            TrackerKind.RATING -> null
        }?.coerceIn(0f, 1f)

    val goalMet: Boolean get() = (progress ?: if (doneToday) 1f else 0f) >= 1f

    fun todayLabel(): String {
        val unit = tracker.unit?.let { " $it" }.orEmpty()
        val goal = tracker.dailyGoal
        if (period != GoalPeriod.DAY && goal != null) {
            val span = period.span
            return when (kind) {
                TrackerKind.YES_NO -> "$periodCount of $goal days $span"
                TrackerKind.COUNTER -> "$periodCount of $goal$unit $span"
                TrackerKind.TIMER -> "${if (periodSeconds == 0L) "0m" else formatDuration(periodSeconds)} of ${goal}m $span"
                TrackerKind.NUMBER -> "${formatNumber(periodValue ?: 0.0)} of $goal$unit $span"
                TrackerKind.RATING -> todayValue?.let { "Rated ${formatNumber(it)} of 5" } ?: "Not rated today"
            }
        }
        return when (kind) {
            TrackerKind.YES_NO -> if (doneToday) "Done today" else "Not yet today"
            TrackerKind.COUNTER -> tracker.dailyGoal?.let { "$todayCount of $it$unit" } ?: "$todayCount$unit today"
            TrackerKind.TIMER -> {
                val time = if (todaySeconds == 0L) "0m" else formatDuration(todaySeconds)
                tracker.dailyGoal?.let { "$time of ${it}m" } ?: "$time today"
            }
            TrackerKind.NUMBER -> {
                val value = todayValue
                when {
                    value == null -> "Nothing logged today"
                    tracker.dailyGoal != null -> "${formatNumber(value)} of ${tracker.dailyGoal}$unit"
                    else -> "${formatNumber(value)}$unit today"
                }
            }
            TrackerKind.RATING -> todayValue?.let { "Rated ${formatNumber(it)} of 5" } ?: "Not rated today"
        }
    }
}

fun formatNumber(value: Double): String {
    val rounded = (value * 100).roundToInt() / 100.0
    return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
}

// one number for a day of logs, which is what charts and goals compare against
fun dayValue(tracker: Tracker, logs: List<LogEntry>): Double? = when (tracker.kind) {
    TrackerKind.COUNTER, TrackerKind.YES_NO -> logs.size.toDouble()
    TrackerKind.TIMER -> logs.sumOf { it.durationSeconds ?: 0L } / 60.0
    TrackerKind.RATING -> if (logs.isEmpty()) null else logs.map { it.value }.average()
    TrackerKind.NUMBER -> if (logs.isEmpty()) null else when (tracker.aggregate ?: Aggregate.SUM) {
        Aggregate.SUM -> logs.sumOf { it.value }
        Aggregate.AVERAGE -> logs.map { it.value }.average()
        Aggregate.LAST -> logs.maxBy { it.timestamp }.value
    }
}

// what a tracker's goal is measured over
enum class GoalPeriod(val code: String?, val label: String, val span: String) {
    DAY(null, "Day", "today"),
    WEEK("WEEK", "Week", "this week"),
    MONTH("MONTH", "Month", "this month");

    // the first moment of the stretch that holds `today`, weeks start on Monday
    fun start(today: LocalDate): LocalDate = when (this) {
        DAY -> today
        WEEK -> today.minusDays((today.dayOfWeek.value - 1).toLong())
        MONTH -> today.withDayOfMonth(1)
    }

    companion object {
        fun of(code: String?): GoalPeriod = entries.firstOrNull { it.code == code } ?: DAY
    }
}

// logs can reach back to the start of the week or month, today's are picked out of them
fun summarise(trackers: List<TrackerWithItem>, recentLogs: List<LogEntry>, days: List<TrackerDay> = emptyList()): List<TrackerSummary> {
    val byTracker = recentLogs.groupBy { it.trackerId }
    val daysByTracker = days.groupBy({ it.trackerId }, { runCatching { LocalDate.parse(it.day) }.getOrNull() })
    val today = LocalDate.now()
    val zone = java.time.ZoneId.systemDefault()
    val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
    return trackers.map { t ->
        val all = byTracker[t.item.id].orEmpty()
        val logs = all.filter { it.timestamp >= todayStart }
        val period = GoalPeriod.of(t.tracker.goalPeriod)
        val periodStart = period.start(today).atStartOfDay(zone).toInstant().toEpochMilli()
        val periodLogs = all.filter { it.timestamp >= periodStart }
        val numeric = t.tracker.kind == TrackerKind.NUMBER || t.tracker.kind == TrackerKind.RATING
        val periodCount = if (t.tracker.kind == TrackerKind.YES_NO) {
            periodLogs.map { java.time.Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }.distinct().size
        } else {
            periodLogs.size
        }
        TrackerSummary(
            item = t.item,
            tracker = t.tracker,
            todayCount = logs.size,
            todaySeconds = logs.sumOf { it.durationSeconds ?: 0L },
            todayValue = if (numeric) dayValue(t.tracker, logs) else null,
            streak = streaks(daysByTracker[t.item.id].orEmpty().filterNotNull().toSet()).current,
            periodCount = periodCount,
            periodSeconds = periodLogs.sumOf { it.durationSeconds ?: 0L },
            periodValue = if (numeric) dayValue(t.tracker, periodLogs) else null,
        )
    }
}

// emits the start of today and again after midnight, so "today" never goes stale
private val today: Flow<Long> = flow {
    while (true) {
        emit(startOfDay())
        delay(60_000)
    }
}.distinctUntilChanged()

@OptIn(ExperimentalCoroutinesApi::class)
fun todaySummaries(repo: AtlasRepository): Flow<List<TrackerSummary>> =
    today.flatMapLatest { start ->
        // a year back is plenty for the streak shown on buttons
        val yearAgo = start - TimeUnit.DAYS.toMillis(366)
        // back to whichever began first, this week or this month, so weekly and monthly goals can be counted
        val today = LocalDate.now()
        val from = minOf(GoalPeriod.WEEK.start(today), GoalPeriod.MONTH.start(today)).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        combine(repo.trackers(), repo.logsSince(minOf(from, start)), repo.loggedDays(yearAgo)) { t, logs, days -> summarise(t, logs, days) }
    }

// what the snackbar says after a tap, worked out before the tap happens
fun TrackerSummary.tapMessage(): String? = when (kind) {
    TrackerKind.COUNTER -> "Logged ${item.name}"
    TrackerKind.YES_NO -> if (doneToday) null else "${item.name} done for today"
    TrackerKind.TIMER -> if (running) "Saved ${item.name} time" else null
    TrackerKind.NUMBER, TrackerKind.RATING -> "Logged ${item.name}"
}

// true when this tap is the one that reaches the daily goal
fun TrackerSummary.tapHitsGoal(value: Double? = null, now: Long = System.currentTimeMillis()): Boolean {
    val goal = tracker.dailyGoal?.takeIf { it > 0 }
    if (goalMet) return false
    return when (kind) {
        TrackerKind.YES_NO -> !doneToday && (period == GoalPeriod.DAY || goal == null || periodCount + 1 >= goal)
        TrackerKind.COUNTER -> goal != null && periodCount + 1 >= goal
        TrackerKind.TIMER -> {
            val since = tracker.runningSince ?: return false
            goal != null && periodSeconds + (now - since) / 1000 >= goal * 60L
        }
        TrackerKind.NUMBER -> {
            if (goal == null || value == null) return false
            val after = when (aggregate) {
                Aggregate.SUM -> (periodValue ?: 0.0) + value
                Aggregate.LAST -> value
                Aggregate.AVERAGE -> ((todayValue ?: 0.0) * todayCount + value) / (todayCount + 1)
            }
            after >= goal
        }
        TrackerKind.RATING -> false
    }
}

// "480,1230" into minutes of the day, anything that is not a time is dropped
fun parseReminderTimes(text: String?): List<Int> =
    text.orEmpty().split(',').mapNotNull { it.trim().toIntOrNull()?.takeIf { m -> m in 0 until 24 * 60 } }.distinct().sorted()

// "20:30", "2030" or "8" into minutes of the day
fun parseClockTime(text: String): Int? {
    val t = text.trim()
    val (h, m) = when {
        ':' in t -> t.substringBefore(':').toIntOrNull() to t.substringAfter(':').ifEmpty { "0" }.toIntOrNull()
        t.length >= 3 -> t.dropLast(2).toIntOrNull() to t.takeLast(2).toIntOrNull()
        else -> t.toIntOrNull() to 0
    }
    if (h == null || m == null || h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}
