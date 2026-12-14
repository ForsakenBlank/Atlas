package com.forsakenblank.atlas.ui.score

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Scoreboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forsakenblank.atlas.data.ScoreGame
import com.forsakenblank.atlas.ui.AtlasNavigator
import com.forsakenblank.atlas.ui.LocalSnackbar
import com.forsakenblank.atlas.ui.common.AtlasCard
import com.forsakenblank.atlas.ui.common.EmptyState
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.IconButton
import com.forsakenblank.atlas.ui.common.MenuHeader
import com.forsakenblank.atlas.ui.common.TextButton
import com.forsakenblank.atlas.ui.common.TextInputDialog
import com.forsakenblank.atlas.ui.common.atlasApp
import com.forsakenblank.atlas.ui.common.atlasViewModel
import com.forsakenblank.atlas.ui.common.menu
import com.forsakenblank.atlas.ui.theme.onColor
import com.forsakenblank.atlas.util.Score
import com.forsakenblank.atlas.util.ScorePlayer
import com.forsakenblank.atlas.util.ScoreRules
import com.forsakenblank.atlas.util.ScoreState
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ScoreScreen(navigator: AtlasNavigator) {
    val model = atlasViewModel { ScoreListModel(it) }
    val games by model.games.collectAsStateWithLifecycle()
    val stats by model.stats.collectAsStateWithLifecycle()
    val app = atlasApp()
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<ScoreGame?>(null) }

    Scaffold(
        floatingActionButton = {
            if (tab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { creating = true },
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { Text("New game") },
                )
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Games") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Player stats") })
            }
            if (tab == 0) {
                if (games.isEmpty()) {
                    EmptyState(
                        icon = Icons.Outlined.Scoreboard,
                        title = "No games yet",
                        body = "Start a game to keep score for cards, darts, board games or a quiz night.",
                    )
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        com.forsakenblank.atlas.ui.common.Button(onClick = { creating = true }) { Text("Start a game") }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(300.dp),
                        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val (playing, done) = games.partition { !it.game.finished }
                        if (playing.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { GroupLabel("In progress") }
                        items(playing, key = { it.game.id }) { saved ->
                            GameCard(saved, onOpen = { navigator.openScoreGame(saved.game.id) }, menu = {
                                gameMenu(saved, navigator, onRename = { renaming = saved.game }, onDuplicate = { model.duplicate(saved) }, onPin = {
                                    app.updateSettings { s -> s.copy(pins = (s.pins + "game:${saved.game.id}").distinct()) }
                                }, onDelete = {
                                    model.delete(saved.game)
                                    scope.launch {
                                        val r = snackbar.showSnackbar("Deleted ${saved.game.name}", "Undo", duration = SnackbarDuration.Short)
                                        if (r == SnackbarResult.ActionPerformed) model.restore(saved.game)
                                    }
                                })
                            })
                        }
                        if (done.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { GroupLabel("Finished") }
                        items(done, key = { it.game.id }) { saved ->
                            GameCard(saved, onOpen = { navigator.openScoreGame(saved.game.id) }, menu = {
                                gameMenu(saved, navigator, onRename = { renaming = saved.game }, onDuplicate = { model.duplicate(saved) }, onPin = {
                                    app.updateSettings { s -> s.copy(pins = (s.pins + "game:${saved.game.id}").distinct()) }
                                }, onDelete = {
                                    model.delete(saved.game)
                                    scope.launch {
                                        val r = snackbar.showSnackbar("Deleted ${saved.game.name}", "Undo", duration = SnackbarDuration.Short)
                                        if (r == SnackbarResult.ActionPerformed) model.restore(saved.game)
                                    }
                                })
                            })
                        }
                    }
                }
            } else {
                StatsList(stats)
            }
        }
    }

    if (creating) {
        GameSetupDialog(
            title = "New game",
            initialName = "Game ${games.size + 1}",
            initial = null,
            onDismiss = { creating = false },
            onDone = { name, state ->
                creating = false
                model.create(name, state) { navigator.openScoreGame(it) }
            },
        )
    }
    renaming?.let { game ->
        TextInputDialog(title = "Rename game", initial = game.name, onDismiss = { renaming = null }) {
            model.rename(game, it)
            renaming = null
        }
    }
}

private fun gameMenu(
    saved: SavedGame,
    navigator: AtlasNavigator,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
) = menu(MenuHeader(saved.game.name, "${saved.state.players.size} players", Icons.Outlined.Scoreboard)) {
    item("Open", Icons.Outlined.OpenInNew) { navigator.openScoreGame(saved.game.id) }
    item("Rename", Icons.Outlined.DriveFileRenameOutline, onClick = onRename)
    item("Duplicate", Icons.Outlined.ContentCopy, onClick = onDuplicate)
    item("Pin to Home", Icons.Outlined.PushPin, onClick = onPin)
    separator()
    item("Delete", Icons.Outlined.Delete, shortcut = "Del", danger = true, onClick = onDelete)
}

@Composable
private fun GroupLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
}

private val whenFormat = DateTimeFormatter.ofPattern("d MMM, HH:mm")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameCard(saved: SavedGame, onOpen: () -> Unit, menu: () -> com.forsakenblank.atlas.ui.common.Menu) {
    val state = saved.state
    val ranked = state.ranked()
    val scores = state.scores
    AtlasCard(modifier = Modifier.fillMaxWidth(), onClick = onOpen, menu = menu) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(saved.game.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val at = Instant.ofEpochMilli(saved.game.updated).atZone(ZoneId.systemDefault())
                    Text(
                        "${state.players.size} players" + (if (state.rules.roundMode) ", round ${state.round}" else "") + " · " + whenFormat.format(at),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (saved.game.finished) Icon(Icons.Outlined.EmojiEvents, contentDescription = "Finished", tint = Gold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                ranked.take(8).forEach { Avatar(it, 32.dp) }
            }
            ranked.take(3).forEachIndexed { i, p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(p.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("%,d".format(scores[p.id] ?: 0), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

val Gold = Color(0xFFFFC107)

@Composable
fun Avatar(player: ScorePlayer, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val bg = Color(player.color)
    Box(
        modifier
            .size(size)
            .background(bg, CircleShape)
            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val label = player.avatar?.takeIf { it.isNotBlank() } ?: player.name.trim().take(1).uppercase().ifEmpty { "?" }
        Text(
            label,
            color = bg.onColor(),
            style = if (size >= 48.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun StatsList(stats: List<com.forsakenblank.atlas.util.PlayerStats>) {
    if (stats.isEmpty()) {
        EmptyState(Icons.Outlined.EmojiEvents, "No stats yet", "Play a game and everyone's games, wins and best score show up here.")
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Text("Player", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf("Games", "Wins", "Win %", "Best").forEach {
                Text(it, Modifier.width(64.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        stats.forEachIndexed { i, s ->
            AtlasCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (i == 0 && s.wins > 0) Icon(Icons.Outlined.EmojiEvents, contentDescription = "Most wins", tint = Gold, modifier = Modifier.size(18.dp))
                        Text(s.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("${s.games}", Modifier.width(64.dp))
                    Text("${s.wins}", Modifier.width(64.dp))
                    Text(if (s.games == 0) "-" else "${s.wins * 100 / s.games}%", Modifier.width(64.dp))
                    Text(s.best?.let { "%,d".format(it) } ?: "-", Modifier.width(64.dp))
                }
            }
        }
    }
}

// setting up a game, or changing the rules of one being played
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameSetupDialog(
    title: String,
    initialName: String,
    initial: ScoreState?,
    showPlayers: Boolean = true,
    onDismiss: () -> Unit,
    onDone: (String, ScoreState) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    val players = remember { mutableStateListOf<ScorePlayer>().apply { addAll(initial?.players ?: List(2) { Score.newPlayer(it) }) } }
    val rules = initial?.rules ?: ScoreRules()
    var steps by remember { mutableStateOf(rules.steps.joinToString(", ") { if (it > 0) "+$it" else "$it" }) }
    var target by remember { mutableStateOf(rules.target?.toString().orEmpty()) }
    var roundLimit by remember { mutableStateOf(rules.roundLimit?.toString().orEmpty()) }
    var lowWins by remember { mutableStateOf(rules.lowWins) }
    var noNegative by remember { mutableStateOf(rules.noNegative) }
    var roundMode by remember { mutableStateOf(rules.roundMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("Game name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (showPlayers) {
                    Text("Players (${players.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    players.forEachIndexed { index, player ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // tapping the dot gives the next colour
                            Avatar(
                                player, 36.dp,
                                Modifier.clickable {
                                    val next = Score.playerColors[(Score.playerColors.indexOf(player.color) + 1) % Score.playerColors.size]
                                    players[index] = player.copy(color = next)
                                },
                            )
                            OutlinedTextField(
                                player.name, { players[index] = player.copy(name = it) },
                                singleLine = true, modifier = Modifier.weight(1f), placeholder = { Text("Name") },
                            )
                            OutlinedTextField(
                                player.avatar.orEmpty(), { players[index] = player.copy(avatar = it.take(2).ifBlank { null }) },
                                singleLine = true, modifier = Modifier.width(64.dp), placeholder = { Text("🙂") },
                            )
                            IconButton(onClick = { players.removeAt(index) }, enabled = players.size > Score.MIN_PLAYERS) {
                                Icon(Icons.Outlined.Remove, contentDescription = "Remove player")
                            }
                        }
                    }
                    TextButton(
                        onClick = { players += Score.newPlayer(players.size) },
                        enabled = players.size < Score.MAX_PLAYERS,
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text("Add player")
                    }
                    HorizontalDivider()
                }
                Text("Buttons", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(
                    steps, { steps = it }, label = { Text("Step buttons") }, singleLine = true,
                    supportingText = { Text("Amounts with commas between, like +1, +5, +10, -1") }, modifier = Modifier.fillMaxWidth(),
                )
                Text("Rules", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(target, { target = it.filter(Char::isDigit) }, label = { Text("Target score") }, singleLine = true, modifier = Modifier.weight(1f), placeholder = { Text("None") })
                    OutlinedTextField(roundLimit, { roundLimit = it.filter(Char::isDigit) }, label = { Text("Round limit") }, singleLine = true, modifier = Modifier.weight(1f), placeholder = { Text("None") })
                }
                RuleSwitch("Play in rounds", "Type everyone's points, then end the round", roundMode) { roundMode = it }
                RuleSwitch("Lowest score wins", "For golf, Hearts and the like", lowWins) { lowWins = it }
                RuleSwitch("No negative scores", "Scores never go below zero", noNegative) { noNegative = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = players.size >= Score.MIN_PLAYERS,
                onClick = {
                    val parsedSteps = steps.split(',', ' ').mapNotNull { Score.parseAmount(it) }.filter { it != 0L }.distinct().take(8)
                    val newRules = ScoreRules(
                        target = target.toLongOrNull(),
                        lowWins = lowWins,
                        roundLimit = roundLimit.toIntOrNull()?.takeIf { it > 0 },
                        noNegative = noNegative,
                        roundMode = roundMode,
                        steps = parsedSteps.ifEmpty { listOf(1L) },
                    )
                    val named = players.mapIndexed { i, p -> if (p.name.isBlank()) p.copy(name = "Player ${i + 1}") else p.copy(name = p.name.trim()) }
                    val base = initial ?: ScoreState()
                    onDone(name.trim().ifEmpty { "Game" }, Score.checkWin(base.copy(players = named, rules = newRules)))
                },
            ) { Text(if (initial == null) "Start" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RuleSwitch(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
