package com.forsakenblank.atlas.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AddHome
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.forsakenblank.atlas.data.Item
import com.forsakenblank.atlas.data.ItemType
import com.forsakenblank.atlas.platform.platform
import com.forsakenblank.atlas.ui.AtlasNavigator
import com.forsakenblank.atlas.ui.LocalSnackbar
import com.forsakenblank.atlas.ui.theme.LocalSettings
import com.forsakenblank.atlas.ui.track.TrackerSummary
import com.forsakenblank.atlas.ui.track.rememberTrackerTap
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// the right click menus for trackers, notes, sheets and folders, so every list offers the same things
class ItemMenus internal constructor(
    internal val build: (Item, TrackerSummary?, String?) -> Menu,
) {
    fun forItem(item: Item): Menu = build(item, null, null)
    fun forTracker(summary: TrackerSummary): Menu = build(summary.item, summary, null)
    fun forNote(item: Item, text: String?): Menu = build(item, null, text ?: "")
}

@Composable
fun rememberItemMenus(navigator: AtlasNavigator, onNewHere: ((Item, ItemType) -> Unit)? = null): ItemMenus {
    val app = atlasApp()
    val repo = app.repository
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val settings = LocalSettings.current
    val platform = platform()
    val tap = rememberTrackerTap()
    val folders by remember(repo) { repo.folders() }.collectAsState(initial = emptyList())
    var colouring by remember { mutableStateOf<Item?>(null) }
    var renaming by remember { mutableStateOf<Item?>(null) }

    fun announce(message: String, undo: (suspend () -> Unit)?) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(message, actionLabel = if (undo != null) "Undo" else null, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) undo?.invoke()
        }
    }

    fun open(item: Item) = when (item.type) {
        ItemType.NOTE -> navigator.openNote(item.id)
        ItemType.SHEET -> navigator.openSheet(item.id)
        ItemType.TRACKER -> navigator.openTracker(item.id)
        ItemType.FOLDER -> navigator.openSection(com.forsakenblank.atlas.data.Section.EXPLORER, false)
    }

    colouring?.let { item ->
        ColorPickerDialog(initial = item.color, onDismiss = { colouring = null }, onConfirm = {
            scope.launch { repo.setColor(item, it) }
            colouring = null
        })
    }
    renaming?.let { item ->
        TextInputDialog(title = "Rename", initial = item.name, onDismiss = { renaming = null }, onConfirm = {
            scope.launch { repo.rename(item, it) }
            renaming = null
        })
    }

    return remember(folders, settings.pins, settings.trashDays) {
        ItemMenus { item, summary, noteText ->
            val kindIcon = when (item.type) {
                ItemType.NOTE -> Icons.Outlined.Description
                ItemType.SHEET -> Icons.Outlined.TableChart
                ItemType.TRACKER -> Icons.Outlined.Insights
                ItemType.FOLDER -> Icons.Outlined.CreateNewFolder
            }
            val pinKey = "${item.type.name.lowercase()}:${item.id}"
            menu(MenuHeader(item.name.ifBlank { "Untitled" }, item.type.name.lowercase().replaceFirstChar { it.uppercase() }, kindIcon, item.color?.let(::Color))) {
                if (summary != null) {
                    item("Log now", Icons.Outlined.TouchApp) { tap(summary) }
                    item("Log for another day", Icons.Outlined.CalendarMonth) { navigator.openTracker(item.id) }
                    item("Undo last log", Icons.AutoMirrored.Outlined.Undo) {
                        scope.launch {
                            val last = repo.logs(item.id).first().maxByOrNull { it.timestamp }
                            if (last == null) {
                                snackbar.showSnackbar("Nothing logged yet")
                            } else {
                                repo.deleteLog(last.id)
                                snackbar.showSnackbar("Took off the last log of ${item.name}")
                            }
                        }
                    }
                    separator()
                    item("Edit", Icons.Outlined.Edit) { navigator.openTracker(item.id) }
                } else if (item.type != ItemType.FOLDER) {
                    item("Open", kindIcon, shortcut = "Enter") { open(item) }
                    if (platform.canOpenWindows && (item.type == ItemType.NOTE || item.type == ItemType.SHEET)) {
                        item("Open in its own window", Icons.AutoMirrored.Outlined.OpenInNew) {
                            platform.openWindow("${item.type.name.lowercase()}/${item.id}", item.name.ifBlank { "Untitled" })
                        }
                    }
                }
                if (item.type == ItemType.FOLDER && onNewHere != null) {
                    sub("New here", Icons.Outlined.CreateNewFolder) {
                        item("Note", Icons.Outlined.Description) { onNewHere(item, ItemType.NOTE) }
                        item("Tracker", Icons.Outlined.Insights) { onNewHere(item, ItemType.TRACKER) }
                        item("Sheet", Icons.Outlined.TableChart) { onNewHere(item, ItemType.SHEET) }
                        item("Folder", Icons.Outlined.CreateNewFolder) { onNewHere(item, ItemType.FOLDER) }
                    }
                }
                if (summary == null) item("Rename", Icons.Outlined.Edit) { renaming = item }
                separator()
                if (item.type == ItemType.NOTE) {
                    item(if (item.pinned) "Unpin" else "Pin to the top", Icons.Outlined.PushPin) { scope.launch { repo.setPinned(item, !item.pinned) } }
                }
                when {
                    summary != null -> item(if (summary.tracker.showOnHome) "Take off Home" else "Pin to Home", Icons.Outlined.AddHome) {
                        scope.launch { repo.setOnHome(listOf(item.id), !summary.tracker.showOnHome) }
                    }
                    item.type != ItemType.FOLDER -> item(if (pinKey in settings.pins) "Unpin from Home" else "Pin to Home", Icons.Outlined.AddHome) {
                        app.updateSettings { s -> s.copy(pins = if (pinKey in s.pins) s.pins - pinKey else (s.pins + pinKey).distinct()) }
                    }
                }
                item("Colour", Icons.Outlined.Palette) { colouring = item }
                sub("Move to", Icons.Outlined.DriveFileMove) {
                    item("Top level", checked = item.parentId == null) { scope.launch { repo.move(item, null) } }
                    folders.filter { it.id != item.id }.take(30).forEach { folder ->
                        item(folder.name, checked = item.parentId == folder.id) { scope.launch { repo.move(item, folder.id) } }
                    }
                }
                if (item.type != ItemType.FOLDER) {
                    item("Duplicate", Icons.Outlined.ContentCopy) {
                        scope.launch {
                            repo.duplicateItem(item)
                            snackbar.showSnackbar("Made a copy of ${item.name.ifBlank { "it" }}")
                        }
                    }
                }
                if (noteText != null) {
                    item("Share", Icons.Outlined.Share) {
                        scope.launch {
                            val text = repo.noteText(item.id)
                            platform.share(item.name.ifBlank { null }, listOf(item.name, text).filter { it.isNotBlank() }.joinToString("\n\n"))?.let { snackbar.showSnackbar(it) }
                        }
                    }
                }
                if (item.type == ItemType.NOTE || item.type == ItemType.TRACKER) {
                    item("Archive", Icons.Outlined.Archive) {
                        scope.launch { repo.setArchived(listOf(item.id), true) }
                        announce("Archived ${item.name.ifBlank { "it" }}") { repo.setArchived(listOf(item.id), false) }
                    }
                }
                separator()
                item("Move to trash", Icons.Outlined.Delete, shortcut = "Delete", danger = true) {
                    scope.launch { repo.moveToTrash(item) }
                    announce("Deleted ${item.name.ifBlank { "it" }}") { repo.restore(item) }
                }
            }
        }
    }
}
