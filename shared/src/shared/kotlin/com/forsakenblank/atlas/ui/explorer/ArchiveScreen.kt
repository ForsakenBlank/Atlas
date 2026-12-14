package com.forsakenblank.atlas.ui.explorer

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.forsakenblank.atlas.data.AtlasRepository
import com.forsakenblank.atlas.data.Item
import com.forsakenblank.atlas.data.ItemType
import com.forsakenblank.atlas.ui.AtlasNavigator
import com.forsakenblank.atlas.ui.common.EmptyState
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.IconButton
import com.forsakenblank.atlas.ui.common.MenuHeader
import com.forsakenblank.atlas.ui.common.PageScaffold
import com.forsakenblank.atlas.ui.common.atlasClickable
import com.forsakenblank.atlas.ui.common.atlasViewModel
import com.forsakenblank.atlas.ui.common.icon
import com.forsakenblank.atlas.ui.common.menu
import com.forsakenblank.atlas.util.formatDay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ArchiveViewModel(private val repo: AtlasRepository) : ViewModel() {
    val items = repo.archivedItems().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun unarchive(item: Item) {
        viewModelScope.launch { repo.setArchived(listOf(item.id), false) }
    }

    fun trash(item: Item) {
        viewModelScope.launch { repo.moveToTrash(item) }
    }
}

// notes, trackers and sheets put away without deleting them, they keep everything and come back in a tap
@Composable
fun ArchiveScreen(navigator: AtlasNavigator) {
    val vm = atlasViewModel { ArchiveViewModel(it.repository) }
    val items by vm.items.collectAsStateWithLifecycle()

    fun open(item: Item) = when (item.type) {
        ItemType.NOTE -> navigator.openNote(item.id)
        ItemType.SHEET -> navigator.openSheet(item.id)
        ItemType.TRACKER -> navigator.openTracker(item.id)
        ItemType.FOLDER -> Unit
    }

    PageScaffold(title = "Archive", onBack = navigator::back) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            if (items.isEmpty()) {
                item {
                    EmptyState(Icons.Outlined.Archive, "Nothing archived", "Archive a note or tracker from its menu to tidy it away without deleting it.")
                }
            }
            items(items, key = { it.id }) { item ->
                ListItem(
                    headlineContent = { Text(item.name.ifBlank { "Untitled" }) },
                    supportingContent = { Text("Archived ${formatDay(item.updated).lowercase()}") },
                    leadingContent = { Icon(item.type.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    trailingContent = {
                        Row {
                            IconButton(onClick = { vm.unarchive(item) }) { Icon(Icons.Outlined.Unarchive, contentDescription = "Take out of the archive") }
                        }
                    },
                    modifier = Modifier.atlasClickable(
                        onClick = { open(item) },
                        scaleOnPress = false,
                        menu = {
                            menu(MenuHeader(item.name.ifBlank { "Untitled" }, "Archived", item.type.icon())) {
                                item("Open", Icons.Outlined.OpenInNew) { open(item) }
                                item("Take out of the archive", Icons.Outlined.Unarchive) { vm.unarchive(item) }
                                separator()
                                item("Move to trash", Icons.Outlined.Delete, danger = true) { vm.trash(item) }
                            }
                        },
                    ),
                )
            }
        }
    }
}
