package com.forsakenblank.atlas.ui.score

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.forsakenblank.atlas.AtlasApp
import com.forsakenblank.atlas.data.ScoreGame
import com.forsakenblank.atlas.util.PlayerStats
import com.forsakenblank.atlas.util.Score
import com.forsakenblank.atlas.util.ScoreState
import com.forsakenblank.atlas.util.playerStats
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SavedGame(val game: ScoreGame, val state: ScoreState)

class ScoreListModel(private val app: AtlasApp) : ViewModel() {
    private val repo = app.repository

    val games: StateFlow<List<SavedGame>> = repo.scoreGames()
        .map { list -> list.map { SavedGame(it, Score.decode(it.json)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stats: StateFlow<List<PlayerStats>> = games
        .map { list -> playerStats(list.map { it.state to it.game.finished }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun create(name: String, state: ScoreState, then: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repo.saveScoreGame(ScoreGame(name = name.ifBlank { "Game" }, json = Score.encode(state)))
            app.updateSettings { it.copy(lastScoreGame = id) }
            then(id)
        }
    }

    fun rename(game: ScoreGame, name: String) {
        viewModelScope.launch { repo.saveScoreGame(game.copy(name = name)) }
    }

    fun duplicate(saved: SavedGame) {
        viewModelScope.launch {
            repo.saveScoreGame(ScoreGame(name = saved.game.name + " copy", json = Score.encode(saved.state), finished = saved.game.finished))
        }
    }

    fun delete(game: ScoreGame) {
        viewModelScope.launch { repo.deleteScoreGame(game.id) }
    }

    fun restore(game: ScoreGame) {
        viewModelScope.launch { repo.saveScoreGame(game) }
    }
}

// one open game, with undo and redo for every change made while it is open
class ScoreGameModel(private val app: AtlasApp, private val id: Long) : ViewModel() {
    private val repo = app.repository

    private val _game = MutableStateFlow<ScoreGame?>(null)
    val game: StateFlow<ScoreGame?> = _game.asStateFlow()

    private val _state = MutableStateFlow(ScoreState())
    val state: StateFlow<ScoreState> = _state.asStateFlow()

    private val undoStack = ArrayDeque<ScoreState>()
    private val redoStack = ArrayDeque<ScoreState>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private var saving: Job? = null

    init {
        viewModelScope.launch {
            val loaded = repo.observeScoreGame(id).first() ?: return@launch
            _game.value = loaded
            _state.value = Score.decode(loaded.json)
            app.updateSettings { it.copy(lastScoreGame = id) }
        }
    }

    fun edit(transform: (ScoreState) -> ScoreState) {
        val before = _state.value
        val after = transform(before)
        if (after == before) return
        undoStack.addLast(before)
        if (undoStack.size > 200) undoStack.removeFirst()
        redoStack.clear()
        _state.value = after
        flags()
        save()
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_state.value)
        _state.value = previous
        flags()
        save()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_state.value)
        _state.value = next
        flags()
        save()
    }

    fun rename(name: String) {
        val game = _game.value ?: return
        _game.value = game.copy(name = name)
        save()
    }

    // a new game with the same players and rules, this one is kept as finished
    fun rematch(then: (Long) -> Unit) {
        val game = _game.value ?: return
        viewModelScope.launch {
            saving?.join()
            repo.saveScoreGame(game.copy(json = Score.encode(_state.value), finished = true))
            val fresh = Score.reset(_state.value)
            val newId = repo.saveScoreGame(ScoreGame(name = game.name, json = Score.encode(fresh)))
            then(newId)
        }
    }

    private fun flags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    // saves a moment after the last change, so fast taps are one write
    private fun save() {
        val game = _game.value ?: return
        saving?.cancel()
        saving = viewModelScope.launch {
            delay(250)
            val state = _state.value
            val saved = game.copy(json = Score.encode(state), finished = state.winnerIds.isNotEmpty())
            repo.saveScoreGame(saved)
            _game.value = saved
        }
    }
}
