package com.forsakenblank.atlas.ui.notes

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.forsakenblank.atlas.data.NoteRow
import com.forsakenblank.atlas.data.NoteVersion
import com.forsakenblank.atlas.platform.decodeImage
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.IconButton
import com.forsakenblank.atlas.ui.common.TextButton
import com.forsakenblank.atlas.ui.common.atlasApp
import com.forsakenblank.atlas.util.linksTo
import com.forsakenblank.atlas.util.noteLinks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64

// a picture from a note, read out of the database once and kept while it is on screen
@Composable
fun NotePicture(src: String, alt: String, modifier: Modifier = Modifier) {
    val app = atlasApp()
    val image by produceState<ImageBitmap?>(null, src) {
        value = withContext(Dispatchers.IO) {
            val name = src.removePrefix("attachment:")
            val attachment = if (src.startsWith("attachment:")) app.repository.attachment(name) else null
            attachment?.let { runCatching { decodeImage(Base64.getDecoder().decode(it.data)) }.getOrNull() }
        }
    }
    val bitmap = image
    if (bitmap == null) {
        Text(if (alt.isNotBlank()) "[$alt]" else "[picture]", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
    } else {
        Image(
            bitmap,
            contentDescription = alt.ifBlank { null },
            contentScale = ContentScale.Fit,
            modifier = modifier.widthIn(max = 640.dp).heightIn(max = 480.dp).clip(RoundedCornerShape(10.dp)),
        )
    }
}

// what a picture file is, from its name, for when it is stored
fun mimeFor(fileName: String?): String = when (fileName?.substringAfterLast('.', "")?.lowercase()) {
    "png" -> "image/png"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    "bmp" -> "image/bmp"
    else -> "image/jpeg"
}

// [[links]] out of this note, and the notes that link back to it
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteLinksBlock(title: String, text: String, selfId: Long, onOpen: (Long) -> Unit, onCreate: (String) -> Unit) {
    val app = atlasApp()
    val notes by app.repository.notes().collectAsState(initial = emptyList<NoteRow>())
    val links = remember(text) { noteLinks(text) }
    val backlinks = remember(notes, title, selfId) {
        notes.filter { it.item.id != selfId && linksTo(it.text.orEmpty(), title) }
    }
    if (links.isEmpty() && backlinks.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HorizontalDivider()
        if (links.isNotEmpty()) {
            Text("Links", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                links.forEach { name ->
                    val target = notes.firstOrNull { it.item.name.equals(name, ignoreCase = true) && it.item.id != selfId }
                    AssistChip(
                        onClick = { if (target != null) onOpen(target.item.id) else onCreate(name) },
                        label = { Text(if (target != null) name else "Make \"$name\"", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(if (target != null) Icons.Outlined.Link else Icons.Outlined.Add, contentDescription = null) },
                    )
                }
            }
        }
        if (backlinks.isNotEmpty()) {
            Text("Linked from", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                backlinks.forEach { row ->
                    AssistChip(
                        onClick = { onOpen(row.item.id) },
                        label = { Text(row.item.name.ifBlank { "Untitled" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                    )
                }
            }
        }
    }
}

private val versionTime = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm")

fun NoteVersion.name(): String =
    label?.takeIf { it.isNotBlank() } ?: Instant.ofEpochMilli(savedAt).atZone(ZoneId.systemDefault()).format(versionTime)

// every saved version of a note, newest first. each can be restored, named or deleted
@Composable
fun VersionsDialog(itemId: Long, onDismiss: () -> Unit, onRestore: (NoteVersion) -> Unit) {
    val app = atlasApp()
    val scope = rememberCoroutineScope()
    val versions by app.repository.noteVersions(itemId).collectAsState(initial = emptyList())
    var renaming by remember { mutableStateOf<NoteVersion?>(null) }
    var looking by remember { mutableStateOf<NoteVersion?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Version history") },
        text = {
            if (versions.isEmpty()) {
                Text("No versions yet. Use Save a version, or turn on Save versions as you type in Settings, Notes.")
            } else {
                LazyColumn(Modifier.heightIn(max = 460.dp)) {
                    items(versions, key = { it.id }) { version ->
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                                TextButton(onClick = { looking = version }) {
                                    Column {
                                        Text(version.name(), style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            (if (version.auto) "Saved as you typed" else "Saved by hand") + " · " + version.text.take(60).replace('\n', ' '),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { onRestore(version) }) { Icon(Icons.Outlined.Restore, contentDescription = "Restore this version") }
                            IconButton(onClick = { renaming = version }) { Icon(Icons.Outlined.Edit, contentDescription = "Name this version") }
                            IconButton(onClick = { scope.launch { app.repository.deleteNoteVersion(version.id) } }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete this version")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
    renaming?.let { version ->
        NameVersionDialog(initial = version.label.orEmpty(), title = "Name this version", onDismiss = { renaming = null }) { name ->
            scope.launch { app.repository.renameNoteVersion(version, name.ifBlank { null }) }
            renaming = null
        }
    }
    looking?.let { version ->
        AlertDialog(
            onDismissRequest = { looking = null },
            title = { Text(version.name()) },
            text = {
                LazyColumn(Modifier.heightIn(max = 460.dp)) {
                    item { Text(version.title.ifBlank { "Untitled" }, style = MaterialTheme.typography.titleMedium) }
                    item { Text(version.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp)) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    looking = null
                    onRestore(version)
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { looking = null }) { Text("Close") } },
        )
    }
}

@Composable
fun NameVersionDialog(initial: String, title: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("Name, or leave blank for the time") }, singleLine = true)
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
