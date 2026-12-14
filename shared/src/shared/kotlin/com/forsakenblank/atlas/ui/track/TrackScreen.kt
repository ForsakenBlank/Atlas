@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.forsakenblank.atlas.ui.track

import com.forsakenblank.atlas.ui.common.deleteKey

import com.forsakenblank.atlas.platform.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddHome
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.foundation.clickable
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import com.forsakenblank.atlas.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.forsakenblank.atlas.data.Aggregate
import com.forsakenblank.atlas.data.AtlasRepository
import com.forsakenblank.atlas.data.LongPress
import com.forsakenblank.atlas.data.TrackerKind
import com.forsakenblank.atlas.ui.AtlasNavigator
import com.forsakenblank.atlas.ui.LocalSnackbar
import com.forsakenblank.atlas.ui.common.ColorRow
import com.forsakenblank.atlas.ui.common.EmptyState
import com.forsakenblank.atlas.ui.common.SelectionBar
import com.forsakenblank.atlas.ui.common.atlasViewModel
import com.forsakenblank.atlas.ui.common.toggle
import com.forsakenblank.atlas.ui.settings.ConfirmDialog
import com.forsakenblank.atlas.ui.theme.LocalSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TrackViewModel(private val repo: AtlasRepository) : ViewModel() {
    val trackers = todaySummaries(repo).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val archived = repo.archivedTrackers().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun archive(ids: Set<Long>, archived: Boolean) {
        viewModelScope.launch { repo.setArchived(ids, archived) }
    }

    fun trash(ids: Set<Long>) {
        viewModelScope.launch { repo.moveToTrash(ids) }
    }

    fun restore(ids: Set<Long>) {
        viewModelScope.launch { repo.restoreAll(ids) }
    }

    fun reorder(ids: List<Long>) {
        viewModelScope.launch { repo.reorder(ids) }
    }

    fun setOnHome(ids: Set<Long>, show: Boolean) {
        viewModelScope.launch { repo.setOnHome(ids, show) }
    }
}

@Composable
fun TrackScreen(navigator: AtlasNavigator) {
    val vm = atlasViewModel { TrackViewModel(it.repository) }
    val trackers by vm.trackers.collectAsStateWithLifecycle()
    val archived by vm.archived.collectAsStateWithLifecycle()
    var archivedOpen by remember { mutableStateOf(false) }
    val settings = LocalSettings.current
    val tap = rememberTrackerTap()
    var creating by remember { mutableStateOf(false) }
    var reordering by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var confirmTrash by remember { mutableStateOf(false) }
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val selecting = selected.isNotEmpty()
    val holdToSelect = settings.shortcutLongPress == LongPress.SELECT
    val menus = com.forsakenblank.atlas.ui.common.rememberItemMenus(navigator)
    val multi = com.forsakenblank.atlas.ui.common.rememberMultiSelect()
    val order = trackers.map { it.id }

    LaunchedEffect(trackers) {
        val ids = trackers.map { it.id }.toSet()
        if (!ids.containsAll(selected)) selected = selected intersect ids
    }
    BackHandler(enabled = selecting) { selected = emptySet() }

    fun announce(message: String, undo: () -> Unit) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) undo()
        }
    }

    Box(Modifier.fillMaxSize().deleteKey(selecting) { confirmTrash = true }) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = settings.shortcutSize.minWidth.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (trackers.isEmpty() && archived.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(
                        icon = Icons.Outlined.Insights,
                        title = "No trackers yet",
                        body = "A tracker counts, ticks off or times anything. Tap it once to log.",
                    )
                }
            } else if (trackers.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (holdToSelect) "Tap to log, hold to select. Open one to see its stats and history." else "Tap to log, hold to see stats and history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (trackers.size > 1) TextButton(onClick = { reordering = true }) { Text("Reorder") }
                    }
                }
            }
            // trackers sharing a group show on one card, the rest as their own buttons, in the order they come
            val groups = trackers.filter { !it.tracker.groupName.isNullOrBlank() }.groupBy { it.tracker.groupName!!.trim() }
            val placed = mutableSetOf<String>()
            trackers.forEach { summary ->
                val group = summary.tracker.groupName?.trim()?.takeIf { it.isNotEmpty() }
                if (group == null) {
                    item(key = summary.id) {
                        TrackerButton(
                            summary = summary,
                            onTap = {
                                val picked = multi(order, summary.id, selected)
                                when {
                                    picked != null -> selected = picked
                                    selecting -> selected = selected.toggle(summary.id)
                                    else -> tap(summary)
                                }
                            },
                            onLongPress = {
                                when {
                                    selecting -> selected = selected.toggle(summary.id)
                                    holdToSelect -> selected = setOf(summary.id)
                                    else -> navigator.openTracker(summary.id)
                                }
                            },
                            selecting = selecting,
                            selected = summary.id in selected,
                            menu = { menus.forTracker(summary) },
                        )
                    }
                } else if (placed.add(group)) {
                    val members = groups[group].orEmpty()
                    item(key = "group-$group", span = { GridItemSpan(maxLineSpan) }) {
                        TrackerGroupCard(group, members, settings.shortcutSize.minWidth.dp) { member ->
                            TrackerButton(
                                summary = member,
                                onTap = {
                                    val picked = multi(order, member.id, selected)
                                    when {
                                        picked != null -> selected = picked
                                        selecting -> selected = selected.toggle(member.id)
                                        else -> tap(member)
                                    }
                                },
                                onLongPress = {
                                    when {
                                        selecting -> selected = selected.toggle(member.id)
                                        holdToSelect -> selected = setOf(member.id)
                                        else -> navigator.openTracker(member.id)
                                    }
                                },
                                selecting = selecting,
                                selected = member.id in selected,
                                menu = { menus.forTracker(member) },
                            )
                        }
                    }
                }
            }
            if (archived.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "archived-header") {
                    ListItem(
                        modifier = Modifier.clickable { archivedOpen = !archivedOpen },
                        leadingContent = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                        headlineContent = { Text("Archived (${archived.size})") },
                        supportingContent = { Text("Not tracked any more. Their history stays until you delete them.") },
                        trailingContent = { Icon(if (archivedOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = if (archivedOpen) "Hide" else "Show") },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
                if (archivedOpen) {
                    items(archived, key = { "archived-${it.item.id}" }, span = { GridItemSpan(maxLineSpan) }) { t ->
                        ListItem(
                            modifier = Modifier.clickable { navigator.openTracker(t.item.id) },
                            headlineContent = { Text(t.item.name) },
                            supportingContent = { Text(t.tracker.kind.label) },
                            trailingContent = {
                                TextButton(onClick = {
                                    vm.archive(setOf(t.item.id), false)
                                    announce("${t.item.name} is tracked again") { vm.archive(setOf(t.item.id), true) }
                                }) { Text("Unarchive") }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                }
            }
        }

        if (selecting) {
            val chosen = trackers.filter { it.id in selected }
            val allOnHome = chosen.all { it.tracker.showOnHome }
            SelectionBar(
                count = selected.size,
                onClear = { selected = emptySet() },
                onSelectAll = if (selected.size < trackers.size) ({ selected = trackers.map { it.id }.toSet() }) else null,
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
            ) {
                if (selected.size == 1) {
                    IconButton(onClick = {
                        val id = selected.first()
                        selected = emptySet()
                        navigator.openTracker(id)
                    }) { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Open tracker") }
                }
                IconButton(onClick = {
                    val ids = selected
                    vm.setOnHome(ids, !allOnHome)
                    selected = emptySet()
                    announce(if (allOnHome) "Taken off Home" else "Added to Home") { vm.setOnHome(ids, allOnHome) }
                }) {
                    Icon(
                        if (allOnHome) Icons.Outlined.VisibilityOff else Icons.Outlined.AddHome,
                        contentDescription = if (allOnHome) "Take off Home" else "Add to Home",
                    )
                }
                IconButton(onClick = {
                    val ids = selected
                    selected = emptySet()
                    vm.archive(ids, true)
                    announce(if (ids.size == 1) "Archived 1 tracker" else "Archived ${ids.size} trackers") { vm.archive(ids, false) }
                }) { Icon(Icons.Outlined.Archive, contentDescription = "Archive") }
                IconButton(onClick = { confirmTrash = true }) { Icon(Icons.Outlined.Delete, contentDescription = "Move to trash") }
            }
        } else {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("New tracker") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }

    if (confirmTrash) {
        val count = selected.size
        val kept = if (settings.trashDays <= 0) "until you empty the trash" else "for ${settings.trashDays} days"
        ConfirmDialog(
            title = if (count == 1) "Move this tracker to the trash?" else "Move $count trackers to the trash?",
            body = "Their history goes with them. You can restore them $kept.",
            button = "Move to trash",
            onDismiss = { confirmTrash = false },
        ) {
            val ids = selected
            selected = emptySet()
            vm.trash(ids)
            announce(if (ids.size == 1) "Moved 1 tracker to the trash" else "Moved ${ids.size} trackers to the trash") { vm.restore(ids) }
        }
    }

    if (creating) {
        NewTrackerDialog(parentId = null, onDismiss = { creating = false }, onCreated = { creating = false })
    }
    if (reordering) {
        com.forsakenblank.atlas.ui.common.ReorderDialog(
            title = "Reorder trackers",
            items = trackers,
            key = { it.id },
            label = { it.item.name },
            onDismiss = { reordering = false },
        ) { order ->
            reordering = false
            vm.reorder(order.map { it.id })
        }
    }
}

val TrackerKind.label: String
    get() = when (this) {
        TrackerKind.COUNTER -> "Counter"
        TrackerKind.YES_NO -> "Yes or no"
        TrackerKind.TIMER -> "Timer"
        TrackerKind.NUMBER -> "Number"
        TrackerKind.RATING -> "Rating"
    }

private val TrackerKind.help: String
    get() = when (this) {
        TrackerKind.COUNTER -> "Each tap adds one, like cold showers or glasses of water."
        TrackerKind.YES_NO -> "Tap to mark today done, like going to the gym."
        TrackerKind.TIMER -> "Tap to start, tap again to stop and save the time, like studying."
        TrackerKind.NUMBER -> "Tap to type an amount, like weight, steps or money spent."
        TrackerKind.RATING -> "Tap to give today one to five stars, like mood or sleep quality."
    }

val Aggregate.label: String
    get() = when (this) {
        Aggregate.SUM -> "Add them up"
        Aggregate.AVERAGE -> "Average"
        Aggregate.LAST -> "Latest only"
    }

@Composable
fun NewTrackerDialog(parentId: Long?, onDismiss: () -> Unit, onCreated: (Long) -> Unit) {
    val vm = atlasViewModel { NewTrackerViewModel(it.repository) }
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(TrackerKind.COUNTER) }
    var goal by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var color by remember { mutableStateOf<Int?>(null) }
    var showOnHome by remember { mutableStateOf(true) }
    var aggregate by remember { mutableStateOf(Aggregate.SUM) }
    val scope = rememberCoroutineScope()
    val hasGoal = kind == TrackerKind.COUNTER || kind == TrackerKind.TIMER || kind == TrackerKind.NUMBER
    val hasUnit = kind == TrackerKind.COUNTER || kind == TrackerKind.NUMBER

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New tracker") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TrackerKind.entries.forEach { k ->
                        FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.label) })
                    }
                }
                Text(kind.help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (hasGoal) {
                    OutlinedTextField(
                        value = goal,
                        onValueChange = { v -> goal = v.filter(Char::isDigit).take(6) },
                        label = { Text(if (kind == TrackerKind.TIMER) "Daily goal in minutes (optional)" else "Daily goal (optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (hasUnit) {
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it.take(16) },
                        label = { Text(if (kind == TrackerKind.NUMBER) "Unit (optional, like kg or steps)" else "Unit (optional, like glasses)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (kind == TrackerKind.NUMBER) {
                    Text("When you log more than once a day", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Aggregate.entries.forEach { a ->
                            FilterChip(selected = aggregate == a, onClick = { aggregate = a }, label = { Text(a.label) })
                        }
                    }
                }
                Text("Colour", style = MaterialTheme.typography.labelLarge)
                ColorRow(selected = color, onSelect = { color = it })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Show on Home", modifier = Modifier.weight(1f))
                    Switch(checked = showOnHome, onCheckedChange = { showOnHome = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    scope.launch {
                        val id = vm.create(
                            name = name.trim(),
                            kind = kind,
                            parentId = parentId,
                            color = color,
                            goal = goal.toIntOrNull()?.takeIf { it > 0 && hasGoal },
                            unit = unit.trim().takeIf { it.isNotEmpty() && hasUnit },
                            showOnHome = showOnHome,
                            aggregate = if (kind == TrackerKind.NUMBER) aggregate else null,
                        )
                        onCreated(id)
                    }
                },
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

class NewTrackerViewModel(private val repo: AtlasRepository) : ViewModel() {
    suspend fun create(
        name: String,
        kind: TrackerKind,
        parentId: Long?,
        color: Int?,
        goal: Int?,
        unit: String?,
        showOnHome: Boolean,
        aggregate: Aggregate?,
    ): Long = repo.createTracker(name, kind, parentId, color, goal, unit, showOnHome, aggregate)
}

// a group of trackers on one card, with how far the group as a whole has got today
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TrackerGroupCard(
    name: String,
    members: List<TrackerSummary>,
    buttonWidth: androidx.compose.ui.unit.Dp,
    button: @Composable (TrackerSummary) -> Unit,
) {
    val done = members.count { it.goalMet }
    val progress = members.mapNotNull { it.progress }.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        ?: (done / members.size.coerceAtLeast(1).toFloat())
    com.forsakenblank.atlas.ui.common.AtlasCard(Modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("$done of ${members.size} done", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                members.forEach { member ->
                    androidx.compose.foundation.layout.Box(Modifier.width(buttonWidth)) { button(member) }
                }
            }
        }
    }
}
