package com.forsakenblank.atlas.ui.score

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Chair
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forsakenblank.atlas.platform.BackHandler
import com.forsakenblank.atlas.platform.KeepScreenOn
import com.forsakenblank.atlas.ui.AtlasNavigator
import com.forsakenblank.atlas.ui.LocalChrome
import com.forsakenblank.atlas.ui.common.AtlasCard
import com.forsakenblank.atlas.ui.common.Button
import com.forsakenblank.atlas.ui.common.ColorPickerDialog
import com.forsakenblank.atlas.ui.common.FilledTonalButton
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.IconButton
import com.forsakenblank.atlas.ui.common.MenuHeader
import com.forsakenblank.atlas.ui.common.OutlinedButton
import com.forsakenblank.atlas.ui.common.TextButton
import com.forsakenblank.atlas.ui.common.TextInputDialog
import com.forsakenblank.atlas.ui.common.atlasViewModel
import com.forsakenblank.atlas.ui.common.handCursor
import com.forsakenblank.atlas.ui.common.menu
import com.forsakenblank.atlas.ui.common.rememberHaptic
import com.forsakenblank.atlas.ui.theme.LocalSettings
import com.forsakenblank.atlas.ui.theme.onColor
import com.forsakenblank.atlas.util.Score
import com.forsakenblank.atlas.util.ScoreLayout
import com.forsakenblank.atlas.util.ScorePlayer
import com.forsakenblank.atlas.util.ScoreState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoreGameScreen(id: Long, navigator: AtlasNavigator) {
    val model = atlasViewModel { ScoreGameModel(it, id) }
    val game by model.game.collectAsStateWithLifecycle()
    val state by model.state.collectAsStateWithLifecycle()
    val canUndo by model.canUndo.collectAsStateWithLifecycle()
    val canRedo by model.canRedo.collectAsStateWithLifecycle()
    val chrome = LocalChrome.current
    val buzz = rememberHaptic()

    var selected by remember { mutableStateOf<String?>(null) }
    var amountFor by remember { mutableStateOf<ScorePlayer?>(null) }
    var setFor by remember { mutableStateOf<ScorePlayer?>(null) }
    var renameFor by remember { mutableStateOf<ScorePlayer?>(null) }
    var colourFor by remember { mutableStateOf<ScorePlayer?>(null) }
    var renamingGame by remember { mutableStateOf(false) }
    var editingRules by remember { mutableStateOf(false) }
    var showChart by remember { mutableStateOf(false) }
    var overflow by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    val big = chrome.immersive
    DisposableEffect(Unit) { onDispose { chrome.immersive = false } }
    KeepScreenOn(big)
    BackHandler(enabled = big) { chrome.immersive = false }

    fun add(player: ScorePlayer, delta: Long) {
        buzz()
        if (state.rules.roundMode) {
            model.edit { s -> s.copy(pending = s.pending + (player.id to (s.pending[player.id] ?: 0L) + delta)) }
        } else {
            model.edit { Score.add(it, player.id, delta) }
        }
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val shown = state.ordered()
    val firstStep = state.rules.steps.firstOrNull { it > 0 } ?: 1L

    val keys = Modifier
        .focusRequester(focus)
        .focusable()
        .onKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
            val digit = when (e.key) {
                Key.One, Key.NumPad1 -> 1; Key.Two, Key.NumPad2 -> 2; Key.Three, Key.NumPad3 -> 3
                Key.Four, Key.NumPad4 -> 4; Key.Five, Key.NumPad5 -> 5; Key.Six, Key.NumPad6 -> 6
                Key.Seven, Key.NumPad7 -> 7; Key.Eight, Key.NumPad8 -> 8; Key.Nine, Key.NumPad9 -> 9
                else -> null
            }
            when {
                digit != null && !e.isCtrlPressed -> {
                    shown.getOrNull(digit - 1)?.let { selected = it.id }
                    true
                }
                e.isCtrlPressed && e.key == Key.Z && e.isShiftPressed -> { model.redo(); true }
                e.isCtrlPressed && e.key == Key.Z -> { model.undo(); true }
                e.isCtrlPressed && e.key == Key.Y -> { model.redo(); true }
                e.key == Key.F && !e.isCtrlPressed -> { chrome.immersive = !chrome.immersive; true }
                e.key == Key.Plus || e.key == Key.Equals || e.key == Key.NumPadAdd -> {
                    shown.firstOrNull { it.id == selected }?.let { add(it, if (e.isShiftPressed) firstStep * 5 else firstStep) }
                    true
                }
                e.key == Key.Minus || e.key == Key.NumPadSubtract -> {
                    shown.firstOrNull { it.id == selected }?.let { add(it, -firstStep) }
                    true
                }
                e.key == Key.DirectionRight || e.key == Key.DirectionDown -> {
                    val i = shown.indexOfFirst { it.id == selected }
                    shown.getOrNull((i + 1).coerceAtMost(shown.lastIndex))?.let { selected = it.id }
                    true
                }
                e.key == Key.DirectionLeft || e.key == Key.DirectionUp -> {
                    val i = shown.indexOfFirst { it.id == selected }
                    shown.getOrNull((i - 1).coerceAtLeast(0))?.let { selected = it.id }
                    true
                }
                else -> false
            }
        }

    Scaffold(
        modifier = keys,
        topBar = {
            if (!big) {
                TopAppBar(
                    title = {
                        Column {
                            Text(game?.name ?: "Score", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (state.rules.roundMode || state.rules.target != null) {
                                Text(
                                    listOfNotNull(
                                        if (state.rules.roundMode) "Round ${state.round}" + (state.rules.roundLimit?.let { " of $it" } ?: "") else null,
                                        state.rules.target?.let { (if (state.rules.lowWins) "ends at " else "first to ") + "%,d".format(it) },
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = navigator::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    },
                    actions = {
                        IconButton(onClick = model::undo, enabled = canUndo) { Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo") }
                        IconButton(onClick = model::redo, enabled = canRedo) { Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo") }
                        IconButton(onClick = { model.edit { it.copy(sortByScore = !it.sortByScore) } }) {
                            Icon(
                                if (state.sortByScore) Icons.Outlined.Leaderboard else Icons.Outlined.Chair,
                                contentDescription = if (state.sortByScore) "Sorted by score, switch to seat order" else "In seat order, switch to sorted by score",
                            )
                        }
                        IconButton(onClick = { showChart = true }) { Icon(Icons.Outlined.ShowChart, contentDescription = "Score chart") }
                        IconButton(onClick = { chrome.immersive = true }) { Icon(Icons.Outlined.Fullscreen, contentDescription = "Full screen") }
                        Box {
                            IconButton(onClick = { overflow = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "More") }
                            DropdownMenu(expanded = overflow, onDismissRequest = { overflow = false }) {
                                DropdownMenuItem(text = { Text("Add player") }, leadingIcon = { Icon(Icons.Outlined.PersonAdd, null) }, enabled = state.players.size < Score.MAX_PLAYERS, onClick = {
                                    overflow = false
                                    model.edit { it.copy(players = it.players + Score.newPlayer(it.players.size)) }
                                })
                                DropdownMenuItem(text = { Text("Rules and buttons") }, leadingIcon = { Icon(Icons.Outlined.Tune, null) }, onClick = {
                                    overflow = false
                                    editingRules = true
                                })
                                HorizontalDivider()
                                ScoreLayout.entries.forEach { layout ->
                                    DropdownMenuItem(
                                        text = { Text(layout.label) },
                                        enabled = layout != ScoreLayout.HALVES || state.players.size == 2,
                                        leadingIcon = {
                                            Icon(
                                                when (layout) {
                                                    ScoreLayout.GRID -> Icons.Outlined.GridView
                                                    ScoreLayout.LIST -> Icons.Outlined.ViewAgenda
                                                    ScoreLayout.HALVES -> Icons.Outlined.ViewColumn
                                                },
                                                null,
                                            )
                                        },
                                        trailingIcon = { if (state.layout == layout) Text("✓") },
                                        onClick = {
                                            overflow = false
                                            model.edit { it.copy(layout = layout) }
                                        },
                                    )
                                }
                                DropdownMenuItem(text = { Text(if (state.highlightLast) "Stop highlighting last place" else "Highlight last place") }, onClick = {
                                    overflow = false
                                    model.edit { it.copy(highlightLast = !it.highlightLast) }
                                })
                                HorizontalDivider()
                                DropdownMenuItem(text = { Text("Rename game") }, leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) }, onClick = {
                                    overflow = false
                                    renamingGame = true
                                })
                                DropdownMenuItem(text = { Text("Reset scores") }, leadingIcon = { Icon(Icons.Outlined.RestartAlt, null) }, onClick = {
                                    overflow = false
                                    confirmReset = true
                                })
                                DropdownMenuItem(text = { Text("Rematch") }, leadingIcon = { Icon(Icons.Outlined.Replay, null) }, onClick = {
                                    overflow = false
                                    model.rematch { navigator.openScoreGame(it, replace = true) }
                                })
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxSize()) {
                Board(
                    state = state,
                    big = big,
                    selected = selected,
                    modifier = Modifier.weight(1f),
                    onSelect = { selected = it.id },
                    onAdd = ::add,
                    onAmount = { amountFor = it },
                    menuFor = { player ->
                        val i = state.players.indexOfFirst { it.id == player.id }
                        menu(MenuHeader(player.name, "%,d points".format(state.score(player.id)), color = Color(player.color))) {
                            item("Rename", Icons.Outlined.DriveFileRenameOutline) { renameFor = player }
                            item("Change colour", Icons.Outlined.Palette) { colourFor = player }
                            item("Set score", Icons.Outlined.Edit) { setFor = player }
                            item("Add or take off an amount", Icons.Outlined.Add) { amountFor = player }
                            separator()
                            item("Move up", Icons.Outlined.ArrowUpward, enabled = i > 0) { model.edit { Score.move(it, player.id, -1) } }
                            item("Move down", Icons.Outlined.ArrowDownward, enabled = i < state.players.lastIndex) { model.edit { Score.move(it, player.id, 1) } }
                            separator()
                            item("Remove", Icons.Outlined.Delete, danger = true, enabled = state.players.size > Score.MIN_PLAYERS) {
                                model.edit { Score.removePlayer(it, player.id) }
                            }
                        }
                    },
                )
                if (state.rules.roundMode) {
                    Surface(tonalElevation = 3.dp) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                if (state.pending.values.any { it != 0L }) "Points typed in for round ${state.round}" else "Type in this round's points, then end it",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Button(onClick = {
                                buzz()
                                model.edit { Score.endRound(it) }
                            }) { Text("End round ${state.round}") }
                        }
                    }
                }
            }
            if (big) {
                Row(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    IconButton(onClick = model::undo, enabled = canUndo) { Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo") }
                    IconButton(onClick = { chrome.immersive = false }) { Icon(Icons.Outlined.FullscreenExit, contentDescription = "Leave full screen") }
                }
            }
            AnimatedVisibility(state.over, enter = fadeIn() + scaleIn(initialScale = 0.9f), exit = fadeOut()) {
                WinScreen(
                    state = state,
                    onRematch = { model.rematch { navigator.openScoreGame(it, replace = true) } },
                    onKeepPlaying = { model.edit { it.copy(keepPlaying = true) } },
                    onDone = navigator::back,
                )
            }
        }
    }

    amountFor?.let { player ->
        AmountDialog(player, onDismiss = { amountFor = null }) { delta ->
            amountFor = null
            add(player, delta)
        }
    }
    setFor?.let { player ->
        TextInputDialog(title = "Set ${player.name}'s score", initial = state.score(player.id).toString(), label = "Score", onDismiss = { setFor = null }) { text ->
            setFor = null
            Score.parseAmount(text)?.let { v -> model.edit { Score.setScore(it, player.id, v) } }
        }
    }
    renameFor?.let { player ->
        TextInputDialog(title = "Rename player", initial = player.name, onDismiss = { renameFor = null }) { name ->
            renameFor = null
            model.edit { Score.updatePlayer(it, player.copy(name = name)) }
        }
    }
    colourFor?.let { player ->
        ColorPickerDialog(initial = player.color, onDismiss = { colourFor = null }) { c ->
            colourFor = null
            if (c != null) model.edit { Score.updatePlayer(it, player.copy(color = c)) }
        }
    }
    if (renamingGame) {
        TextInputDialog(title = "Rename game", initial = game?.name.orEmpty(), onDismiss = { renamingGame = false }) {
            renamingGame = false
            model.rename(it)
        }
    }
    if (editingRules) {
        GameSetupDialog(
            title = "Rules and buttons",
            initialName = game?.name.orEmpty(),
            initial = state,
            showPlayers = false,
            onDismiss = { editingRules = false },
            onDone = { name, next ->
                editingRules = false
                if (name != game?.name) model.rename(name)
                model.edit { next }
            },
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset scores?") },
            text = { Text("Everyone goes back to 0. The players stay, and Undo brings the scores back.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    model.edit(Score::reset)
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
    if (showChart) ScoreChartDialog(state) { showChart = false }
}

@Composable
private fun Board(
    state: ScoreState,
    big: Boolean,
    selected: String?,
    modifier: Modifier,
    onSelect: (ScorePlayer) -> Unit,
    onAdd: (ScorePlayer, Long) -> Unit,
    onAmount: (ScorePlayer) -> Unit,
    menuFor: (ScorePlayer) -> com.forsakenblank.atlas.ui.common.Menu,
) {
    val shown = state.ordered()
    val leaders = state.leaders()
    val lasts = state.lasts()
    val card: @Composable (ScorePlayer, Modifier, Boolean) -> Unit = { p, m, huge ->
        PlayerCard(
            player = p,
            state = state,
            leader = p.id in leaders,
            last = p.id in lasts,
            selected = p.id == selected,
            huge = huge,
            modifier = m,
            onSelect = { onSelect(p) },
            onAdd = { onAdd(p, it) },
            onAmount = { onAmount(p) },
            menu = { menuFor(p) },
        )
    }
    if (state.layout == ScoreLayout.HALVES && shown.size == 2) {
        BoxWithConstraints(modifier.fillMaxSize().padding(12.dp)) {
            if (maxWidth > maxHeight) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    shown.forEach { card(it, Modifier.weight(1f).fillMaxHeight(), true) }
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    shown.forEach { card(it, Modifier.weight(1f).fillMaxWidth(), true) }
                }
            }
        }
    } else if (state.layout == ScoreLayout.LIST) {
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            shown.forEach { card(it, Modifier.fillMaxWidth(), false) }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(if (big) 300.dp else 240.dp),
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(shown, key = { it.id }) { p -> card(p, Modifier.fillMaxWidth().animateItem(), big) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerCard(
    player: ScorePlayer,
    state: ScoreState,
    leader: Boolean,
    last: Boolean,
    selected: Boolean,
    huge: Boolean,
    modifier: Modifier,
    onSelect: () -> Unit,
    onAdd: (Long) -> Unit,
    onAmount: () -> Unit,
    menu: () -> com.forsakenblank.atlas.ui.common.Menu,
) {
    val color = Color(player.color)
    val base = MaterialTheme.colorScheme.surfaceContainer
    val bg = lerp(base, color, if (last) 0.10f else 0.18f)
    val score = state.score(player.id)
    val pending = state.pending[player.id] ?: 0L
    val list = state.layout == ScoreLayout.LIST && !huge

    // a little bump every time the score moves
    val bump = remember { Animatable(1f) }
    val still = LocalSettings.current.reduceMotion
    LaunchedEffect(score, pending) {
        if (!still) {
            bump.snapTo(1.08f)
            bump.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }

    AtlasCard(
        modifier = modifier
            .then(if (last) Modifier.border(2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f), MaterialTheme.shapes.large) else Modifier),
        color = bg,
        onClick = onSelect,
        menu = menu,
        selected = selected,
    ) {
        if (list) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(player, 40.dp)
                Column(Modifier.weight(1f)) {
                    NameRow(player, leader, last)
                    if (pending != 0L) Text("This round " + signed(pending), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                StepButton("−", big = false) { onAdd(-(state.rules.steps.firstOrNull { it > 0 } ?: 1L)) }
                RollingNumber(score, MaterialTheme.typography.headlineMedium.fontSize.value, Modifier.width(96.dp).scale(bump.value))
                StepButton("+", big = false) { onAdd(state.rules.steps.firstOrNull { it > 0 } ?: 1L) }
                TextButton(onClick = onAmount) { Text("…") }
            }
        } else {
            Column(
                Modifier.fillMaxWidth().then(if (huge) Modifier.fillMaxHeight() else Modifier).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (huge) Arrangement.SpaceBetween else Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(player, if (huge) 52.dp else 40.dp)
                    NameRow(player, leader, last, big = huge)
                }
                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val size = if (huge) (maxWidth.value / 3.2f).coerceIn(64f, 220f) else 56f
                    RollingNumber(score, size, Modifier.scale(bump.value))
                }
                if (pending != 0L) {
                    Text("This round " + signed(pending), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                val step = state.rules.steps.firstOrNull { it > 0 } ?: 1L
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StepButton("−", big = true, modifier = Modifier.weight(1f)) { onAdd(-step) }
                    StepButton("+", big = true, modifier = Modifier.weight(1f), primary = color) { onAdd(step) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    state.rules.steps.filter { it != step && it != -step }.forEach { amount ->
                        OutlinedButton(onClick = { onAdd(amount) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                            Text(signed(amount))
                        }
                    }
                    OutlinedButton(onClick = onAmount, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) { Text("Type…") }
                }
            }
        }
    }
}

@Composable
private fun NameRow(player: ScorePlayer, leader: Boolean, last: Boolean, big: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            player.name,
            style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (leader) Icon(Icons.Outlined.EmojiEvents, contentDescription = "In the lead", tint = Gold, modifier = Modifier.size(if (big) 28.dp else 20.dp))
        if (last) Text("Last", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
    }
}

// the number rolls up or down to its new value
@Composable
private fun RollingNumber(value: Long, size: Float, modifier: Modifier = Modifier) {
    val still = LocalSettings.current.reduceMotion
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            if (still) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else if (targetState > initialState) {
                (slideInVertically(tween(220)) { it } + fadeIn(tween(220))) togetherWith (slideOutVertically(tween(220)) { -it } + fadeOut(tween(160)))
            } else {
                (slideInVertically(tween(220)) { -it } + fadeIn(tween(220))) togetherWith (slideOutVertically(tween(220)) { it } + fadeOut(tween(160)))
            }
        },
        contentAlignment = Alignment.Center,
        modifier = modifier,
        label = "score",
    ) { v ->
        Text(
            "%,d".format(v),
            fontSize = size.sp,
            lineHeight = (size * 1.1f).sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
            maxLines = 1,
        )
    }
}

@Composable
private fun StepButton(label: String, big: Boolean, modifier: Modifier = Modifier, primary: Color? = null, onClick: () -> Unit) {
    if (primary != null) {
        Button(
            onClick = onClick,
            modifier = modifier.height(if (big) 64.dp else 44.dp),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = primary, contentColor = primary.onColor()),
        ) { Text(label, fontSize = if (big) 32.sp else 22.sp, fontWeight = FontWeight.Bold) }
    } else {
        FilledTonalButton(onClick = onClick, modifier = modifier.height(if (big) 64.dp else 44.dp)) {
            Text(label, fontSize = if (big) 32.sp else 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

fun signed(v: Long): String = if (v > 0) "+%,d".format(v) else "%,d".format(v).replace("-", "−")

@Composable
private fun AmountDialog(player: ScorePlayer, onDismiss: () -> Unit, onDone: (Long) -> Unit) {
    var text by remember { mutableStateOf("") }
    val value = Score.parseAmount(text)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Points for ${player.name}") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter { c -> c.isDigit() || c == '-' || c == '+' } },
                label = { Text("Amount, like 25 or -10") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { value?.let(onDone) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = {
            Row {
                TextButton(enabled = value != null && value != 0L, onClick = { value?.let { onDone(-kotlin.math.abs(it)) } }) { Text("Take off") }
                TextButton(enabled = value != null && value != 0L, onClick = { value?.let { onDone(if (text.trim().startsWith("-")) it else kotlin.math.abs(it)) } }) { Text("Add") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun WinScreen(state: ScoreState, onRematch: () -> Unit, onKeepPlaying: () -> Unit, onDone: () -> Unit) {
    val winners = state.players.filter { it.id in state.winnerIds }
    val ranked = state.ranked()
    val scores = state.scores
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)).clickable(enabled = false) {},
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = RoundedCornerShape(28.dp), tonalElevation = 6.dp, shadowElevation = 12.dp, modifier = Modifier.padding(24.dp).width(420.dp)) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = Gold, modifier = Modifier.size(72.dp))
                Text(
                    if (winners.size == 1) "${winners.first().name} wins!" else winners.joinToString(" and ") { it.name } + " tie!",
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) { winners.forEach { Avatar(it, 56.dp) } }
                HorizontalDivider()
                ranked.forEachIndexed { i, p ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", Modifier.width(28.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Color(p.color)))
                        Spacer(Modifier.width(8.dp))
                        Text(p.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("%,d".format(scores[p.id] ?: 0), fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Button(onClick = onRematch, modifier = Modifier.fillMaxWidth()) { Text("Rematch") }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onKeepPlaying, modifier = Modifier.weight(1f)) { Text("Keep playing") }
                    OutlinedButton(onClick = onDone, modifier = Modifier.weight(1f)) { Text("Done") }
                }
            }
        }
    }
}

@Composable
private fun ScoreChartDialog(state: ScoreState, onDismiss: () -> Unit) {
    val points = state.history()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (state.rules.roundMode) "Scores by round" else "Scores over the game") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (points.size < 2) {
                    Text("Add some points first and the chart fills in.")
                } else {
                    ScoreChart(state, points, Modifier.fillMaxWidth().height(260.dp))
                }
                FlowRow2(state)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRow2(state: ScoreState) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        state.players.forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(p.color)))
                Text(p.name, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// a line for each player, the round or change number along the bottom
@Composable
fun ScoreChart(state: ScoreState, points: List<Map<String, Long>>, modifier: Modifier) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    val values = points.flatMap { it.values }
    val min = minOf(0L, values.minOrNull() ?: 0L)
    val max = maxOf(1L, values.maxOrNull() ?: 1L)
    Canvas(modifier) {
        val span = (max - min).toFloat().coerceAtLeast(1f)
        fun y(v: Long) = size.height - (v - min) / span * size.height
        fun x(i: Int) = if (points.size <= 1) 0f else i * size.width / (points.size - 1)
        for (k in 0..4) {
            val gy = size.height * k / 4f
            drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
        }
        if (min < 0) drawLine(grid, Offset(0f, y(0)), Offset(size.width, y(0)), strokeWidth = 2f)
        state.players.forEach { p ->
            val color = Color(p.color)
            var prev: Offset? = null
            points.forEachIndexed { i, map ->
                val pt = Offset(x(i), y(map[p.id] ?: 0L))
                prev?.let { drawLine(color, it, pt, strokeWidth = 5f, cap = StrokeCap.Round) }
                prev = pt
            }
            prev?.let { drawCircle(color, 7f, it) }
            prev?.let { drawCircle(Color.White, 7f, it, style = Stroke(2f)) }
        }
    }
}

