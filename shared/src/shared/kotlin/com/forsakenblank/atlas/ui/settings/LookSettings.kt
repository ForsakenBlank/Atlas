package com.forsakenblank.atlas.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.forsakenblank.atlas.data.AppSettings
import com.forsakenblank.atlas.data.HomeCard
import com.forsakenblank.atlas.data.HomeCards
import com.forsakenblank.atlas.platform.decodeImage
import com.forsakenblank.atlas.platform.platform
import com.forsakenblank.atlas.ui.LocalSnackbar
import com.forsakenblank.atlas.ui.common.DragHandle
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.IconButton
import com.forsakenblank.atlas.ui.common.ReorderableColumn
import com.forsakenblank.atlas.ui.common.TextButton
import com.forsakenblank.atlas.ui.common.atlasApp
import com.forsakenblank.atlas.ui.shell.backgroundFile
import com.forsakenblank.atlas.ui.theme.LocalSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// three cards at the radius being dragged to, so the change shows before letting go
@Composable
fun CornerPreview(radius: Float) {
    val r = radius.coerceIn(0f, 32f)
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        val colors = MaterialTheme.colorScheme
        Box(
            Modifier.size(width = 96.dp, height = 56.dp)
                .background(colors.surfaceContainerHigh, RoundedCornerShape(r.dp))
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(r.dp)),
        )
        Box(Modifier.size(width = 72.dp, height = 36.dp).background(colors.primary, RoundedCornerShape((r * 3 / 4).dp)), contentAlignment = Alignment.Center) {
            Text("Button", style = MaterialTheme.typography.labelMedium, color = colors.onPrimary)
        }
        Box(Modifier.size(36.dp).background(colors.secondaryContainer, RoundedCornerShape((r / 2).dp)))
    }
}

// the AppSettings toggles that hid a Home card before 1.1, so turning a card back on here also turns those on
private fun AppSettings.oldToggle(id: String): Boolean = when (id) {
    HomeCards.GREETING -> showGreeting
    HomeCards.NOW_NEXT -> showNowNext
    HomeCards.AGENDA -> showAgenda
    HomeCards.SECTIONS -> showSectionsRow
    HomeCards.NOTES -> showPinnedNotes
    HomeCards.COUNTDOWNS -> showCountdowns
    else -> true
}

private fun AppSettings.withOldToggle(id: String, on: Boolean): AppSettings = when (id) {
    HomeCards.GREETING -> copy(showGreeting = on)
    HomeCards.NOW_NEXT -> copy(showNowNext = on)
    HomeCards.AGENDA -> copy(showAgenda = on)
    HomeCards.SECTIONS -> copy(showSectionsRow = on)
    HomeCards.NOTES -> copy(showPinnedNotes = on)
    HomeCards.COUNTDOWNS -> copy(showCountdowns = on)
    else -> this
}

// every card Home can show, in order, with any new ones added at the end
fun AppSettings.homeLayout(): List<HomeCard> {
    val known = homeCards.filter { it.id in HomeCards.labels }.distinctBy { it.id }
    val missing = HomeCards.default.filter { card -> known.none { it.id == card.id } }
    return (known + missing).map { if (!oldToggle(it.id)) it.copy(hidden = true) else it }
}

// drag cards up and down, the eye hides one, Wide or Half sets how much of a wide window it takes
@Composable
fun HomeLayoutDialog(onDismiss: () -> Unit) {
    val app = atlasApp()
    val settings = LocalSettings.current
    var cards by remember { mutableStateOf(settings.homeLayout()) }

    fun save(next: List<HomeCard>) {
        val before = cards
        cards = next
        app.updateSettings { s ->
            next.fold(s.copy(homeCards = next)) { acc, card ->
                val was = before.firstOrNull { it.id == card.id }
                if (was != null && was.hidden && !card.hidden) acc.withOldToggle(card.id, true) else acc
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Home layout") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "Drag a card by its handle to move it. Half cards sit two to a row on wide windows.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                ReorderableColumn(cards, key = { it.id }, onMove = ::save, gap = 6.dp) { card, handle, _ ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(start = 8.dp, end = 4.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                            DragHandle(handle)
                            Text(
                                HomeCards.labels[card.id] ?: card.id,
                                modifier = Modifier.weight(1f).padding(start = 8.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (card.hidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            )
                            FilterChip(
                                selected = !card.wide,
                                onClick = { save(cards.map { if (it.id == card.id) it.copy(wide = !it.wide) else it }) },
                                label = { Text(if (card.wide) "Wide" else "Half") },
                                enabled = !card.hidden,
                            )
                            Box(Modifier.width(4.dp))
                            IconButton(onClick = { save(cards.map { if (it.id == card.id) it.copy(hidden = !it.hidden) else it }) }) {
                                Icon(
                                    if (card.hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (card.hidden) "Show" else "Hide",
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = { TextButton(onClick = { save(HomeCards.default) }) { Text("Reset") } },
    )
}

// picks a picture for behind every page, it is copied next to the database so it survives the original moving
@Composable
fun rememberBackgroundPicker(): () -> Unit {
    val app = atlasApp()
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val platform = platform()
    return platform.rememberOpenBytes(listOf("png", "jpg", "jpeg", "webp", "gif", "bmp")) { bytes, _ ->
        if (bytes == null) return@rememberOpenBytes
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                if (decodeImage(bytes) == null) return@withContext false
                backgroundFile(platform.appDir).apply { parentFile?.mkdirs() }.writeBytes(bytes)
                true
            }
            if (ok) {
                app.updateSettings { it.copy(backgroundImage = true) }
                app.backgroundVersion.value++
                snackbar.showSnackbar("Background picture set. Change the blur and dim below.")
            } else {
                snackbar.showSnackbar("That file is not a picture Atlas can open")
            }
        }
    }
}
