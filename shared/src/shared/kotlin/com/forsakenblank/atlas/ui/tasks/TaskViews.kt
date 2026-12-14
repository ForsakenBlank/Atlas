package com.forsakenblank.atlas.ui.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.forsakenblank.atlas.data.Repeat
import com.forsakenblank.atlas.data.Task
import com.forsakenblank.atlas.ui.common.AtlasCard
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.IconButton
import com.forsakenblank.atlas.ui.common.Menu
import com.forsakenblank.atlas.ui.common.MenuHeader
import com.forsakenblank.atlas.ui.common.TextButton
import com.forsakenblank.atlas.ui.common.atlasApp
import com.forsakenblank.atlas.ui.common.menu
import com.forsakenblank.atlas.util.formatMinuteOfDay
import com.forsakenblank.atlas.util.toLocalDate
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// the three ways Tasks can be shown
enum class TaskView(val id: String, val label: String) {
    LIST("list", "List"), BOARD("board", "Board"), PLANNER("planner", "Day planner");

    companion object {
        fun of(id: String): TaskView = entries.firstOrNull { it.id == id } ?: LIST
    }
}

// the right click and long press menu for a task, the same everywhere tasks show
fun taskMenu(
    task: Task,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDue: (LocalDate?) -> Unit,
    onPriority: (Int) -> Unit,
    onDelete: () -> Unit,
): Menu = menu(MenuHeader(task.title, task.due?.toLocalDate()?.let { dueDayLabel(it) } ?: "No due date")) {
    item(if (task.done) "Mark as not done" else "Complete") { onToggle(!task.done) }
    item("Edit", shortcut = "Enter") { onEdit() }
    separator()
    sub("Due", Icons.Outlined.Event) {
        val today = LocalDate.now()
        item("Today") { onDue(today) }
        item("Tomorrow") { onDue(today.plusDays(1)) }
        item("Next week") { onDue(today.plusWeeks(1)) }
        item("No due date") { onDue(null) }
        item("Pick a date...") { onEdit() }
    }
    sub("Priority", Icons.Outlined.Flag) {
        priorityNames.forEachIndexed { level, name -> item(name, checked = task.priority == level) { onPriority(level) } }
    }
    separator()
    item("Delete", Icons.Outlined.Delete, shortcut = "Delete", danger = true) { onDelete() }
}

// a kanban board: to do, doing and done. cards move with the arrows or from their menu
@Composable
fun TaskBoard(
    tasks: List<Task>,
    subtasks: Map<Long, List<Task>>,
    onToggle: (Task, Boolean) -> Unit,
    onStage: (Task, Int) -> Unit,
    onOpen: (Task) -> Unit,
    menuFor: (Task) -> Menu,
) {
    val columns = listOf(
        "To do" to tasks.filter { !it.done && it.stage <= 0 },
        "Doing" to tasks.filter { !it.done && it.stage >= 1 },
        "Done" to tasks.filter { it.done }.sortedByDescending { it.doneAt ?: it.created }.take(30),
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val narrow = maxWidth < 720.dp
        val columnWidth = if (narrow) 280.dp else (maxWidth - 48.dp) / 3
        Row(
            Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            columns.forEachIndexed { index, (title, list) ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.width(columnWidth).fillMaxHeight(),
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
                            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text("${list.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 96.dp)) {
                            items(list, key = { it.id }) { task ->
                                val steps = subtasks[task.id].orEmpty()
                                AtlasCard(Modifier.fillMaxWidth(), onClick = { onOpen(task) }, menu = { menuFor(task) }) {
                                    Column(Modifier.padding(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(checked = task.done, onCheckedChange = { onToggle(task, it) })
                                            Text(
                                                task.title,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                                textDecoration = if (task.done) TextDecoration.LineThrough else null,
                                            )
                                        }
                                        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            val due = task.due?.toLocalDate()
                                            Text(
                                                listOfNotNull(
                                                    due?.let { dueDayLabel(it) },
                                                    if (steps.isNotEmpty()) "${steps.count { it.done }}/${steps.size} steps" else null,
                                                ).joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (index == 1) {
                                                IconButton(onClick = { onStage(task, 0) }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to To do") }
                                                IconButton(onClick = { onToggle(task, true) }) { Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Move to Done") }
                                            }
                                            if (index == 0) {
                                                IconButton(onClick = { onStage(task, 1) }) { Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Move to Doing") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val PLAN_FROM = 6 * 60
private const val PLAN_TO = 24 * 60
private val HOUR_HEIGHT = 56.dp

// one day: tasks due that day on the left, a timeline on the right. drag a task onto a time to plan it,
// drag a planned block up or down to move it, or tap a task and then tap a time
@Composable
fun DayPlanner(
    tasks: List<Task>,
    use24Hour: Boolean,
    onPlan: (Task, Int?) -> Unit,
    onOpen: (Task) -> Unit,
) {
    var day by remember { mutableStateOf(LocalDate.now()) }
    var chosen by remember { mutableStateOf<Long?>(null) }
    var timeline by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val density = LocalDensity.current
    val hourPx = with(density) { HOUR_HEIGHT.toPx() }
    val scroll = rememberScrollState(initial = with(density) { (HOUR_HEIGHT * 2).roundToPx() })
    val dayTasks = tasks.filter { !it.done && it.due?.toLocalDate() == day }
    val planned = dayTasks.filter { it.planStart != null }
    val unplanned = dayTasks.filter { it.planStart == null }
    // the task being dragged and where the pointer is, in window pixels
    var dragging by remember { mutableStateOf<Task?>(null) }
    var dragAt by remember { mutableStateOf(Offset.Zero) }

    fun minuteAt(windowY: Float): Int? {
        val box = timeline?.takeIf { it.isAttached } ?: return null
        val bounds = box.boundsInWindow()
        if (windowY < bounds.top || windowY > bounds.bottom) return null
        val local = box.windowToLocal(Offset(0f, windowY)).y
        val minute = PLAN_FROM + (local / hourPx * 60f).roundToInt()
        return ((minute / 15) * 15).coerceIn(PLAN_FROM, PLAN_TO - 15)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { day = day.minusDays(1) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Day before") }
            Text(
                if (day == LocalDate.now()) "Today" else day.format(DateTimeFormatter.ofPattern("EEEE d MMMM")),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (day != LocalDate.now()) TextButton(onClick = { day = LocalDate.now() }) { Text("Today") }
            IconButton(onClick = { day = day.plusDays(1) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Day after") }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val side = maxWidth >= 640.dp
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.width(if (side) 240.dp else 150.dp).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    Text("Not planned yet", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
                    if (unplanned.isEmpty()) {
                        Text(
                            if (dayTasks.isEmpty()) "Nothing due this day. Tasks due this day show here." else "Everything due is planned.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    unplanned.forEach { task ->
                        var origin by remember { mutableStateOf(Offset.Zero) }
                        val picked = chosen == task.id
                        Surface(
                            color = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .onGloballyPositioned { origin = it.boundsInWindow().topLeft }
                                .pointerInput(task.id) {
                                    detectDragGestures(
                                        onDragStart = { at ->
                                            dragging = task
                                            dragAt = origin + at
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragAt += amount
                                        },
                                        onDragEnd = {
                                            minuteAt(dragAt.y)?.let { onPlan(task, it) }
                                            dragging = null
                                        },
                                        onDragCancel = { dragging = null },
                                    )
                                }
                                .pointerInput(task.id, picked) { detectTapGestures(onTap = { chosen = if (picked) null else task.id }, onDoubleTap = { onOpen(task) }) },
                        ) {
                            Text(task.title, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(10.dp))
                        }
                    }
                    if (unplanned.isNotEmpty()) {
                        Text(
                            "Drag a task onto a time, or tap it and then tap a time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll)) {
                    val total = HOUR_HEIGHT * ((PLAN_TO - PLAN_FROM) / 60)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(total)
                            .onGloballyPositioned { timeline = it }
                            .pointerInput(chosen, unplanned) {
                                detectTapGestures { at ->
                                    val id = chosen ?: return@detectTapGestures
                                    val task = unplanned.firstOrNull { it.id == id } ?: return@detectTapGestures
                                    val minute = ((PLAN_FROM + (at.y / hourPx * 60f).toInt()) / 15) * 15
                                    onPlan(task, minute.coerceIn(PLAN_FROM, PLAN_TO - 15))
                                    chosen = null
                                }
                            },
                    ) {
                        for (h in PLAN_FROM / 60 until PLAN_TO / 60) {
                            Row(Modifier.offset(y = HOUR_HEIGHT * (h - PLAN_FROM / 60)).fillMaxWidth()) {
                                Text(
                                    formatMinuteOfDay(h * 60, use24Hour),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(52.dp),
                                )
                                Box(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                            }
                        }
                        planned.forEach { task -> PlannedBlock(task, hourPx, use24Hour, onPlan, onOpen) }
                    }
                }
            }
            val moving = dragging
            if (moving != null) {
                // a copy of the task follows the pointer while it is dragged
                var root by remember { mutableStateOf<LayoutCoordinates?>(null) }
                Box(Modifier.fillMaxSize().onGloballyPositioned { root = it }) {
                    val local = root?.takeIf { it.isAttached }?.windowToLocal(dragAt) ?: Offset.Zero
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        shadowElevation = 6.dp,
                        modifier = Modifier.offset { IntOffset(local.x.roundToInt() - 20, local.y.roundToInt() - 20) }.widthIn(max = 220.dp).zIndex(3f),
                    ) {
                        val minute = minuteAt(dragAt.y)
                        Text(
                            moving.title + (minute?.let { " · " + formatMinuteOfDay(it, use24Hour) } ?: ""),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlannedBlock(task: Task, hourPx: Float, use24Hour: Boolean, onPlan: (Task, Int?) -> Unit, onOpen: (Task) -> Unit) {
    val start = task.planStart ?: return
    val length = (task.planMinutes ?: 30).coerceAtLeast(15)
    var shift by remember(task.id, start) { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val top = with(density) { ((start - PLAN_FROM) / 60f * hourPx + shift).toDp() }
    val height = with(density) { (length / 60f * hourPx).toDp() }
    val moved = (((start + (shift / hourPx * 60f)).roundToInt() / 15) * 15).coerceIn(PLAN_FROM, PLAN_TO - 15)
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .padding(start = 56.dp, end = 4.dp)
            .offset(y = top)
            .fillMaxWidth()
            .height(height)
            .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .pointerInput(task.id, start) {
                detectDragGestures(
                    onDrag = { change, amount ->
                        change.consume()
                        shift += amount.y
                    },
                    onDragEnd = { onPlan(task, moved) },
                    onDragCancel = { shift = 0f },
                )
            }
            .pointerInput(task.id) { detectTapGestures(onTap = { onOpen(task) }) },
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(task.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    formatMinuteOfDay(moved, use24Hour) + " · $length min",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
            IconButton(onClick = { onPlan(task, null) }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "Take off the plan", modifier = Modifier.size(16.dp))
            }
        }
    }
}

// steps inside a task, ticked off on their own
@Composable
fun SubtaskSection(parent: Task) {
    val app = atlasApp()
    val scope = rememberCoroutineScope()
    val all by app.repository.tasks().collectAsState(initial = emptyList())
    val steps = all.filter { it.parentId == parent.id }.sortedBy { it.created }
    var adding by remember { mutableStateOf("") }
    fun add() {
        val title = adding.trim()
        if (title.isEmpty()) return
        adding = ""
        scope.launch { app.repository.saveTask(Task(title = title, parentId = parent.id, due = parent.due, subjectId = parent.subjectId, remind = false)) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            if (steps.isEmpty()) "Steps" else "Steps, ${steps.count { it.done }} of ${steps.size} done",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        steps.forEach { step ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = step.done, onCheckedChange = { done -> scope.launch { app.repository.setTaskDone(step, done) } })
                Text(
                    step.title,
                    modifier = Modifier.weight(1f),
                    textDecoration = if (step.done) TextDecoration.LineThrough else null,
                    color = if (step.done) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                )
                IconButton(onClick = { scope.launch { app.repository.deleteTask(step.id) } }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Remove step")
                }
            }
        }
        OutlinedTextField(
            value = adding,
            onValueChange = { adding = it },
            placeholder = { Text("Add a step") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
            trailingIcon = { if (adding.isNotBlank()) TextButton(onClick = { add() }) { Text("Add") } },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// what happened to the earlier dates of a repeating task, with a button to skip the next one
@Composable
fun RepeatHistory(task: Task, onSkipped: () -> Unit) {
    if (task.repeatRule == Repeat.NONE && task.history.isNullOrBlank()) return
    val app = atlasApp()
    val entries = remember(task.history) {
        task.history.orEmpty().split(',').mapNotNull { part ->
            val day = part.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
            LocalDate.ofEpochDay(day) to (part.substringAfter(':') == "d")
        }.reversed()
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("History", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            if (task.repeatRule != Repeat.NONE && !task.done) {
                TextButton(onClick = {
                    app.appScope.launch { app.repository.skipTask(task) }
                    onSkipped()
                }) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Skip this one")
                }
            }
        }
        if (entries.isEmpty()) {
            Text("Each time you tick or skip it, it is listed here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val done = entries.count { it.second }
            Text(
                "Done $done of ${entries.size} times. " + entries.take(8).joinToString(", ") { (d, ok) -> d.format(DateTimeFormatter.ofPattern("d MMM")) + if (ok) " done" else " skipped" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
