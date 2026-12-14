package com.forsakenblank.atlas.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Scoreboard
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.forsakenblank.atlas.data.ItemType
import com.forsakenblank.atlas.ui.AtlasNavigator
import com.forsakenblank.atlas.ui.common.AtlasCard
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.MenuHeader
import com.forsakenblank.atlas.ui.common.SectionTitle
import com.forsakenblank.atlas.ui.common.atlasApp
import com.forsakenblank.atlas.ui.common.menu
import com.forsakenblank.atlas.ui.score.Avatar
import com.forsakenblank.atlas.ui.theme.LocalSettings
import com.forsakenblank.atlas.ui.tools.Tool
import com.forsakenblank.atlas.util.Score
import kotlinx.coroutines.flow.first

// something pinned to Home, worked out from its "kind:id" pin
private class PinTarget(val pin: String, val title: String, val icon: ImageVector, val color: Color?, val open: () -> Unit)

// pins point at notes, sheets, trackers, tools and score games. anything deleted since is left out
@Composable
fun PinsCard(navigator: AtlasNavigator) {
    val app = atlasApp()
    val pins = LocalSettings.current.pins
    val games by app.repository.scoreGames().collectAsState(initial = emptyList())
    var targets by remember { mutableStateOf<List<PinTarget>>(emptyList()) }
    LaunchedEffect(pins, games) {
        targets = pins.mapNotNull { pin ->
            val kind = pin.substringBefore(':')
            val id = pin.substringAfter(':')
            when (kind) {
                "tool" -> Tool.fromId(id)?.let { PinTarget(pin, it.title, it.icon, null) { navigator.openTool(it.id) } }
                "game" -> games.firstOrNull { it.id == id.toLongOrNull() }?.let { g ->
                    PinTarget(pin, g.name, Icons.Outlined.Scoreboard, null) { navigator.openScoreGame(g.id) }
                }
                "note", "sheet", "tracker" -> id.toLongOrNull()?.let { app.repository.item(it) }?.takeIf { it.deletedAt == null }?.let { item ->
                    val icon = when (item.type) {
                        ItemType.SHEET -> Icons.Outlined.TableChart
                        ItemType.TRACKER -> Icons.Outlined.Insights
                        else -> Icons.Outlined.Description
                    }
                    PinTarget(pin, item.name.ifBlank { "Untitled" }, icon, item.color?.let(::Color)) {
                        when (item.type) {
                            ItemType.SHEET -> navigator.openSheet(item.id)
                            ItemType.TRACKER -> navigator.openTracker(item.id)
                            else -> navigator.openNote(item.id)
                        }
                    }
                }
                else -> null
            }
        }
    }
    if (targets.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Pinned")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(targets, key = { it.pin }) { target ->
                AtlasCard(
                    modifier = Modifier.width(150.dp),
                    onClick = target.open,
                    menu = {
                        menu(MenuHeader(target.title, "Pinned to Home", target.icon, target.color)) {
                            item("Open", target.icon) { target.open() }
                            item("Unpin from Home") { app.updateSettings { s -> s.copy(pins = s.pins - target.pin) } }
                        }
                    },
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(target.icon, contentDescription = null, tint = target.color ?: MaterialTheme.colorScheme.primary)
                        Text(target.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

// the game last played in the score counter, with the top three
@Composable
fun ScoreHomeCard(navigator: AtlasNavigator) {
    val app = atlasApp()
    val lastId = LocalSettings.current.lastScoreGame
    val games by app.repository.scoreGames().collectAsState(initial = emptyList())
    val game = games.firstOrNull { it.id == lastId } ?: games.maxByOrNull { it.updated }
    AtlasCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = { if (game != null) navigator.openScoreGame(game.id) else navigator.openTool(Tool.SCORE.id) },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.Scoreboard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(game?.name ?: "Score counter", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (game == null) {
                Text("Start a game to keep score here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val state = remember(game.json) { Score.decode(game.json) }
                val leaders = state.leaders()
                state.ranked().take(3).forEach { player ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Avatar(player, 28.dp)
                        Text(player.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (player.id in leaders) Icon(Icons.Outlined.EmojiEvents, contentDescription = "Leader", tint = Color(0xFFFFC107), modifier = Modifier.size(18.dp))
                        Text("%,d".format(state.score(player.id)), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// keeps the pins list in step when something is pinned or unpinned from a menu
fun pinKey(kind: String, id: Any): String = "$kind:$id"

suspend fun com.forsakenblank.atlas.AtlasApp.togglePin(pin: String) {
    val pinned = pin in settingsStore.settings.first().pins
    settingsStore.update { s -> s.copy(pins = if (pinned) s.pins - pin else (s.pins + pin).distinct()) }
}
