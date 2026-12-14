package com.forsakenblank.atlas.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Scoreboard
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forsakenblank.atlas.data.Event
import com.forsakenblank.atlas.data.Item
import com.forsakenblank.atlas.data.ItemType
import com.forsakenblank.atlas.data.MoneyEntry
import com.forsakenblank.atlas.data.Section
import com.forsakenblank.atlas.data.TrackerKind
import com.forsakenblank.atlas.ui.AtlasNavigator
import com.forsakenblank.atlas.ui.LocalSnackbar
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.IconButton
import com.forsakenblank.atlas.ui.common.atlasApp
import com.forsakenblank.atlas.ui.common.atlasClickable
import com.forsakenblank.atlas.ui.common.icon
import com.forsakenblank.atlas.ui.sectionIcon
import com.forsakenblank.atlas.ui.settings.SettingsCategory
import com.forsakenblank.atlas.ui.tasks.parseQuickTask
import com.forsakenblank.atlas.ui.theme.LocalSettings
import com.forsakenblank.atlas.ui.tools.Tool
import com.forsakenblank.atlas.ui.track.TrackerSummary
import com.forsakenblank.atlas.ui.track.kindIcon
import com.forsakenblank.atlas.ui.track.rememberTrackerTap
import com.forsakenblank.atlas.ui.track.todaySummaries
import com.forsakenblank.atlas.util.startMillis
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

// a floating card in the top third of the window, like a launcher
@Composable
private fun FloatingPanel(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 48.dp), contentAlignment = Alignment.TopCenter) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 6.dp,
                shadowElevation = 16.dp,
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            ) { content() }
        }
    }
}

private class PaletteEntry(val title: String, val hint: String, val icon: ImageVector, val keywords: String = "", val run: () -> Unit)

// Ctrl+K: every section, the common actions and anything you have made, found by typing
@Composable
fun CommandPalette(navigator: AtlasNavigator, onDismiss: () -> Unit) {
    val app = atlasApp()
    val repo = app.repository
    val shell = LocalShellActions.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var index by remember { mutableIntStateOf(0) }
    val found by remember(query) { if (query.isBlank()) flowOf(emptyList()) else repo.searchItems(query.trim()) }.collectAsStateWithLifecycle(emptyList())
    val games by repo.scoreGames().collectAsStateWithLifecycle(emptyList())
    val settings = LocalSettings.current

    val fixed = remember(settings.hiddenSections) {
        buildList {
            Section.entries.filter { it !in settings.hiddenSections }.forEach { s ->
                add(PaletteEntry(s.label, "Go to section", sectionIcon(s, false), s.blurb) { navigator.openSection(s, isTab = s in settings.tabs) })
            }
            add(PaletteEntry("New note", "Action", Icons.Outlined.Description, "write create") {
                scope.launch { navigator.openNote(repo.createNote(parentId = null, markdown = settings.newNotesMarkdown)) }
            })
            add(PaletteEntry("New task", "Action  Ctrl+Space", Icons.Outlined.TaskAlt, "todo add") { shell.quickAdd = "task " })
            add(PaletteEntry("New event", "Action", Icons.Outlined.Event, "calendar") { navigator.openEvent(null) })
            add(PaletteEntry("New score game", "Action", Icons.Outlined.Scoreboard, "score counter game") { navigator.openSection(Section.SCORE, isTab = false) })
            add(PaletteEntry("Quick log", "Action  Ctrl+L", Icons.Outlined.Bolt, "tracker log") { shell.quickLog = true })
            add(PaletteEntry("Quick add", "Action  Ctrl+Space", Icons.Outlined.Add, "add anything") { shell.quickAdd = "" })
            add(PaletteEntry("Settings", "Ctrl+,", Icons.Outlined.Settings, "preferences options") { navigator.openSettings() })
            add(PaletteEntry("Appearance", "Settings", Icons.Outlined.Palette, "theme fonts look") { navigator.openSettingsCategory(SettingsCategory.APPEARANCE) })
            add(PaletteEntry("Themes", "Settings", Icons.Outlined.Palette, "colours") { navigator.openThemes() })
            add(PaletteEntry("Sync", "Wi-Fi sync with your phone", Icons.Outlined.Sync, "phone pc wifi") { navigator.openSync() })
            add(PaletteEntry("Search everything", "Ctrl+F", Icons.Outlined.Search, "find") { navigator.openSearch() })
            add(PaletteEntry("Archive", "Archived notes and trackers", Icons.Outlined.Archive, "archived") { navigator.openArchive() })
            add(PaletteEntry("Trash", "Deleted items", Icons.Outlined.Delete, "bin deleted") { navigator.openTrash() })
            Tool.entries.forEach { t -> add(PaletteEntry(t.title, "Tool", t.icon, t.blurb) { navigator.openTool(t.id) }) }
        }
    }
    val q = query.trim().lowercase()
    val entries = buildList {
        addAll(fixed.filter { q.isEmpty() || it.title.lowercase().contains(q) || it.keywords.lowercase().contains(q) || it.hint.lowercase().contains(q) }
            .sortedByDescending { it.title.lowercase().startsWith(q) })
        found.filter { it.deletedAt == null }.take(20).forEach { item -> add(itemEntry(item, navigator)) }
        if (q.isNotEmpty()) {
            games.filter { it.name.lowercase().contains(q) }.take(5).forEach { g ->
                add(PaletteEntry(g.name, "Score game", Icons.Outlined.Scoreboard) { navigator.openScoreGame(g.id) })
            }
        }
    }.let { if (q.isEmpty()) it.take(12) else it }
    if (index > entries.lastIndex) index = 0

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val list = rememberLazyListState()
    LaunchedEffect(index) { if (entries.isNotEmpty()) list.animateScrollToItem(index) }

    fun run(entry: PaletteEntry) {
        onDismiss()
        entry.run()
    }

    FloatingPanel(onDismiss) {
        Column {
            TextField(
                value = query,
                onValueChange = {
                    query = it
                    index = 0
                },
                placeholder = { Text("Jump to a section, item or action") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { entries.getOrNull(index)?.let(::run) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.DirectionDown -> { index = (index + 1).coerceAtMost(entries.lastIndex.coerceAtLeast(0)); true }
                            Key.DirectionUp -> { index = (index - 1).coerceAtLeast(0); true }
                            Key.Enter, Key.NumPadEnter -> { entries.getOrNull(index)?.let(::run); true }
                            Key.Escape -> { onDismiss(); true }
                            else -> false
                        }
                    },
            )
            HorizontalDivider()
            LazyColumn(state = list, modifier = Modifier.heightIn(max = 420.dp).padding(vertical = 6.dp)) {
                itemsIndexed(entries) { i, entry ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (i == index) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                            .atlasClickable(onClick = { run(entry) }, scaleOnPress = false)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(entry.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(entry.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(entry.hint, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (entries.isEmpty()) {
                    item { Text("Nothing matches", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

private fun itemEntry(item: Item, navigator: AtlasNavigator) = PaletteEntry(
    item.name.ifBlank { "Untitled" },
    item.type.name.lowercase().replaceFirstChar(Char::uppercase),
    item.type.icon(),
) {
    when (item.type) {
        ItemType.NOTE -> navigator.openNote(item.id)
        ItemType.SHEET -> navigator.openSheet(item.id)
        ItemType.TRACKER -> navigator.openTracker(item.id)
        ItemType.FOLDER -> navigator.openSection(Section.EXPLORER, isTab = false)
    }
}

// Ctrl+L: every tracker one tap away
@Composable
fun QuickLog(navigator: AtlasNavigator, onDismiss: () -> Unit) {
    val repo = atlasApp().repository
    val trackers by remember { todaySummaries(repo) }.collectAsStateWithLifecycle(emptyList())
    val tap = rememberTrackerTap()
    var query by remember { mutableStateOf("") }
    var index by remember { mutableIntStateOf(0) }
    val shown = trackers.filter { query.isBlank() || it.item.name.contains(query.trim(), ignoreCase = true) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    FloatingPanel(onDismiss) {
        Column {
            TextField(
                value = query,
                onValueChange = {
                    query = it
                    index = 0
                },
                placeholder = { Text("Log a tracker. Type to filter, Enter logs") },
                leadingIcon = { Icon(Icons.Outlined.Bolt, contentDescription = null) },
                singleLine = true,
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.DirectionDown -> { index = (index + 1).coerceAtMost(shown.lastIndex.coerceAtLeast(0)); true }
                            Key.DirectionUp -> { index = (index - 1).coerceAtLeast(0); true }
                            Key.Enter, Key.NumPadEnter -> { shown.getOrNull(index)?.let(tap); true }
                            Key.Escape -> { onDismiss(); true }
                            else -> false
                        }
                    },
            )
            HorizontalDivider()
            LazyColumn(Modifier.heightIn(max = 440.dp).padding(vertical = 6.dp)) {
                itemsIndexed(shown, key = { _, it -> it.id }) { i, summary ->
                    QuickLogRow(summary, highlighted = i == index, onTap = { tap(summary) }, onOpen = {
                        onDismiss()
                        navigator.openTracker(summary.id)
                    })
                }
                if (shown.isEmpty()) item { Text("No trackers here yet", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun QuickLogRow(summary: TrackerSummary, highlighted: Boolean, onTap: () -> Unit, onOpen: () -> Unit) {
    val color = summary.item.color?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlighted) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .atlasClickable(onClick = onTap, onDoubleClick = null, scaleOnPress = false)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(color.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
            Icon(kindIcon(summary), contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(summary.item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(summary.todayLabel(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val action = when {
            summary.kind == TrackerKind.TIMER && summary.running -> Icons.Outlined.Stop
            summary.kind == TrackerKind.TIMER -> Icons.Outlined.PlayArrow
            summary.kind == TrackerKind.YES_NO && summary.doneToday -> Icons.Outlined.CheckCircle
            else -> Icons.Outlined.Add
        }
        IconButton(onClick = onTap) { Icon(action, contentDescription = "Log ${summary.item.name}") }
        IconButton(onClick = onOpen) { Icon(Icons.Outlined.DataUsage, contentDescription = "Open tracker") }
    }
}

// what a line typed into quick add will make
sealed class QuickAddResult(val label: String) {
    class TaskResult(val title: String, val due: LocalDate?, val priority: Int) : QuickAddResult("Task")
    class NoteResult(val title: String) : QuickAddResult("Note")
    class EventResult(val title: String, val day: LocalDate) : QuickAddResult("Event")
    class MoneyResult(val pence: Long, val note: String) : QuickAddResult("Money")
    class LogResult(val tracker: String, val value: Double?) : QuickAddResult("Log")
}

// "task buy milk friday", "note shopping list", "event dentist tue", "spent 3.50 coffee", "log water 2"
fun parseQuickAdd(text: String, today: LocalDate): QuickAddResult? {
    val t = text.trim()
    if (t.isEmpty()) return null
    val word = t.substringBefore(' ').lowercase()
    val rest = t.substringAfter(' ', "").trim()
    return when (word) {
        "task", "todo", "t" -> rest.takeIf { it.isNotEmpty() }?.let { val q = parseQuickTask(it, today); QuickAddResult.TaskResult(q.title, q.due, q.priority) }
        "note", "n" -> QuickAddResult.NoteResult(rest)
        "event", "e" -> rest.takeIf { it.isNotEmpty() }?.let { val q = parseQuickTask(it, today); QuickAddResult.EventResult(q.title, q.due ?: today) }
        "spent", "spend", "paid", "earned", "got", "money", "£", "$" -> {
            val amount = rest.substringBefore(' ').removePrefix("£").removePrefix("$").toDoubleOrNull() ?: return null
            val note = rest.substringAfter(' ', "").trim()
            val sign = if (word == "earned" || word == "got") 1 else -1
            QuickAddResult.MoneyResult(sign * Math.round(kotlin.math.abs(amount) * 100), note)
        }
        "log", "l" -> {
            val parts = rest.split(' ')
            val value = parts.lastOrNull()?.toDoubleOrNull()
            val name = if (value != null) parts.dropLast(1).joinToString(" ") else rest
            name.takeIf { it.isNotBlank() }?.let { QuickAddResult.LogResult(it, value) }
        }
        // with no keyword it is a task, which is what people type most
        else -> parseQuickTask(t, today).let { QuickAddResult.TaskResult(it.title, it.due, it.priority) }
    }
}

// Ctrl+Space: one line that becomes a task, note, event, money entry or tracker log
@Composable
fun QuickAdd(initial: String, navigator: AtlasNavigator, onDismiss: () -> Unit) {
    val app = atlasApp()
    val repo = app.repository
    val settings = LocalSettings.current
    val snackbar = LocalSnackbar.current
    val scope = app.appScope
    var text by remember { mutableStateOf(initial) }
    val today = LocalDate.now(ZoneId.systemDefault())
    val result = parseQuickAdd(text, today)
    val trackers by remember { todaySummaries(repo) }.collectAsStateWithLifecycle(emptyList())
    val accounts by repo.moneyAccounts().collectAsStateWithLifecycle(emptyList())
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun submit() {
        val r = result ?: return
        onDismiss()
        scope.launch {
            val message = when (r) {
                is QuickAddResult.TaskResult -> {
                    repo.quickAddTask(r.title, r.due?.startMillis())
                    "Task added" + (r.due?.let { " for $it" } ?: "")
                }
                is QuickAddResult.NoteResult -> {
                    val id = repo.createNote(parentId = null, title = r.title, markdown = settings.newNotesMarkdown)
                    navigator.openNote(id)
                    null
                }
                is QuickAddResult.EventResult -> {
                    val start = r.day.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    repo.saveEvent(Event(title = r.title, startsAt = start, endsAt = start + settings.defaultEventMinutes * 60_000L, allDay = true))
                    "Event added on ${r.day}"
                }
                is QuickAddResult.MoneyResult -> {
                    val account = accounts.firstOrNull()
                    if (account == null) "Make a money account first" else {
                        repo.saveMoneyEntry(MoneyEntry(accountId = account.id, day = today.toEpochDay(), amountPence = r.pence, note = r.note.ifBlank { null }))
                        "Added to ${account.name}"
                    }
                }
                is QuickAddResult.LogResult -> {
                    val tracker = trackers.firstOrNull { it.item.name.equals(r.tracker, true) }
                        ?: trackers.firstOrNull { it.item.name.contains(r.tracker, true) }
                    when {
                        tracker == null -> "No tracker called ${r.tracker}"
                        r.value != null -> { repo.logValue(tracker.id, r.value); "Logged ${r.value} for ${tracker.item.name}" }
                        else -> { repo.tap(tracker.id); "Logged ${tracker.item.name}" }
                    }
                }
            }
            if (message != null) snackbar.showSnackbar(message)
        }
    }

    FloatingPanel(onDismiss) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("task buy milk friday") },
                label = { Text("Quick add") },
                leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) { onDismiss(); true } else false
                },
            )
            val preview = when (result) {
                null -> "Start with task, note, event, spent, earned or log"
                is QuickAddResult.TaskResult -> "Task: ${result.title}" + (result.due?.let { ", due $it" } ?: "") + "!".repeat(result.priority).let { if (it.isEmpty()) "" else ", priority $it" }
                is QuickAddResult.NoteResult -> "Note: ${result.title.ifBlank { "Untitled" }}, opens it to write"
                is QuickAddResult.EventResult -> "All day event: ${result.title} on ${result.day}"
                is QuickAddResult.MoneyResult -> "Money: %s%.2f %s".format(settings.currencySymbol, result.pence / 100.0, result.note)
                is QuickAddResult.LogResult -> "Log ${result.tracker}" + (result.value?.let { ": $it" } ?: "")
            }
            Text(preview, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Examples: task essay fri !!   ·   note ideas   ·   event dentist tue   ·   spent 3.50 coffee   ·   log water 2",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

