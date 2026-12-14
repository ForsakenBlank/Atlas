package com.forsakenblank.atlas.util

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// everything about one score counter game, saved as json in score_games.json

@Serializable
data class ScorePlayer(
    val id: String,
    val name: String,
    val color: Int,
    val avatar: String? = null, // an emoji, null shows the first letter of the name
)

// one change to one player's score, round is the round it counted towards
@Serializable
data class ScoreChange(
    val playerId: String,
    val delta: Long,
    val at: Long,
    val round: Int = 1,
)

@Serializable
data class ScoreRules(
    val target: Long? = null, // the game ends when someone reaches it
    val lowWins: Boolean = false, // golf, Hearts: the lowest score wins
    val roundLimit: Int? = null, // the game ends after this many rounds
    val noNegative: Boolean = false,
    val roundMode: Boolean = false, // points are typed in for everyone, then the round is ended
    val steps: List<Long> = listOf(1, 5, 10, -1),
)

enum class ScoreLayout(val label: String) { GRID("Grid"), LIST("List"), HALVES("Two halves") }

@Serializable
data class ScoreState(
    val players: List<ScorePlayer> = emptyList(),
    val rules: ScoreRules = ScoreRules(),
    val changes: List<ScoreChange> = emptyList(),
    val round: Int = 1,
    val sortByScore: Boolean = false,
    val highlightLast: Boolean = true,
    val layout: ScoreLayout = ScoreLayout.GRID,
    val winnerIds: List<String> = emptyList(), // set once the game is over, more than one on a tie
    val pending: Map<String, Long> = emptyMap(), // round mode points typed in but not ended yet
    val keepPlaying: Boolean = false, // the win screen was waved away
) {
    val over: Boolean get() = winnerIds.isNotEmpty() && !keepPlaying

    fun score(playerId: String): Long = changes.filter { it.playerId == playerId }.sumOf { it.delta }

    val scores: Map<String, Long> get() = players.associate { it.id to score(it.id) }

    // best first, ties keep seat order
    fun ranked(): List<ScorePlayer> {
        val s = scores
        val sorted = players.withIndex().sortedWith(
            compareBy<IndexedValue<ScorePlayer>> { if (rules.lowWins) s.getValue(it.value.id) else -s.getValue(it.value.id) }.thenBy { it.index }
        )
        return sorted.map { it.value }
    }

    fun ordered(): List<ScorePlayer> = if (sortByScore) ranked() else players

    // the leader gets a crown, nobody does while every score is the same
    fun leaders(): Set<String> {
        if (players.size < 2) return emptySet()
        val s = scores
        val values = s.values.toSet()
        if (values.size < 2 && changes.isEmpty()) return emptySet()
        val best = if (rules.lowWins) values.min() else values.max()
        if (values.size < 2) return emptySet()
        return s.filterValues { it == best }.keys
    }

    fun lasts(): Set<String> {
        if (players.size < 3 || !highlightLast) return emptySet()
        val s = scores
        val values = s.values.toSet()
        if (values.size < 2) return emptySet()
        val worst = if (rules.lowWins) values.max() else values.min()
        return s.filterValues { it == worst }.keys
    }

    // the score each player had at the end of every round (or after every change when not playing in rounds)
    fun history(): List<Map<String, Long>> {
        val running = players.associate { it.id to 0L }.toMutableMap()
        val points = mutableListOf<Map<String, Long>>(running.toMap())
        if (rules.roundMode) {
            val byRound = changes.groupBy { it.round }
            val last = maxOf(round - 1, changes.maxOfOrNull { it.round } ?: 0)
            for (r in 1..last) {
                byRound[r].orEmpty().forEach { running[it.playerId] = (running[it.playerId] ?: 0) + it.delta }
                points += running.toMap()
            }
        } else {
            changes.forEach {
                running[it.playerId] = (running[it.playerId] ?: 0) + it.delta
                points += running.toMap()
            }
        }
        return points
    }
}

object Score {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        coerceInputValues = true
    }

    fun decode(text: String): ScoreState = runCatching { json.decodeFromString(ScoreState.serializer(), text) }.getOrDefault(ScoreState())

    fun encode(state: ScoreState): String = json.encodeToString(ScoreState.serializer(), state)

    // the colours new players get, in turn
    val playerColors = listOf(
        0xFFE57373, 0xFF64B5F6, 0xFF81C784, 0xFFFFD54F, 0xFFBA68C8, 0xFF4DB6AC, 0xFFFFB74D, 0xFFF06292,
        0xFF7986CB, 0xFFAED581, 0xFF4FC3F7, 0xFFA1887F, 0xFF90A4AE, 0xFFF4A259, 0xFF9575CD, 0xFF4DD0E1,
        0xFFDCE775, 0xFFFF8A65, 0xFF66BB6A, 0xFFEC407A,
    ).map { it.toInt() }

    const val MIN_PLAYERS = 2
    const val MAX_PLAYERS = 20

    fun newPlayer(index: Int, name: String = "Player ${index + 1}"): ScorePlayer =
        ScorePlayer(id = java.util.UUID.randomUUID().toString().take(8), name = name, color = playerColors[index % playerColors.size])

    // adds points to one player, keeps to the rules and checks for a winner
    fun add(state: ScoreState, playerId: String, delta: Long, now: Long = System.currentTimeMillis()): ScoreState {
        if (delta == 0L || state.players.none { it.id == playerId }) return state
        val current = state.score(playerId)
        val applied = if (state.rules.noNegative && current + delta < 0) -current else delta
        if (applied == 0L) return state
        val next = state.copy(changes = state.changes + ScoreChange(playerId, applied, now, state.round))
        return checkWin(next)
    }

    fun setScore(state: ScoreState, playerId: String, value: Long, now: Long = System.currentTimeMillis()): ScoreState =
        add(state, playerId, value - state.score(playerId), now)

    // round mode: everyone's typed points go in together, then the next round starts
    fun endRound(state: ScoreState, now: Long = System.currentTimeMillis()): ScoreState {
        var changes = state.changes
        val running = state.scores.toMutableMap()
        for (player in state.players) {
            val typed = state.pending[player.id] ?: 0L
            if (typed == 0L) continue
            val current = running.getValue(player.id)
            val applied = if (state.rules.noNegative && current + typed < 0) -current else typed
            running[player.id] = current + applied
            if (applied != 0L) changes = changes + ScoreChange(player.id, applied, now, state.round)
        }
        val next = state.copy(changes = changes, pending = emptyMap(), round = state.round + 1)
        return checkWin(next, roundEnded = true)
    }

    fun checkWin(state: ScoreState, roundEnded: Boolean = false): ScoreState {
        if (state.winnerIds.isNotEmpty() || state.players.size < 2) return state
        val s = state.scores
        val rules = state.rules
        val reached = rules.target != null && s.values.any { it >= rules.target }
        // in rounds a target only counts once the round is over, so everyone gets their go
        val targetDone = reached && (!rules.roundMode || roundEnded)
        val roundsDone = rules.roundLimit != null && roundEnded && state.round > rules.roundLimit
        if (!targetDone && !roundsDone) return state
        val best = if (rules.lowWins) s.values.min() else s.values.max()
        return state.copy(winnerIds = s.filterValues { it == best }.keys.toList())
    }

    // scores back to nothing, players and rules stay
    fun reset(state: ScoreState): ScoreState =
        state.copy(changes = emptyList(), round = 1, winnerIds = emptyList(), pending = emptyMap(), keepPlaying = false)

    fun removePlayer(state: ScoreState, playerId: String): ScoreState =
        state.copy(players = state.players.filterNot { it.id == playerId }, changes = state.changes.filterNot { it.playerId == playerId })

    fun move(state: ScoreState, playerId: String, by: Int): ScoreState {
        val list = state.players.toMutableList()
        val from = list.indexOfFirst { it.id == playerId }
        if (from < 0) return state
        val to = (from + by).coerceIn(0, list.lastIndex)
        list.add(to, list.removeAt(from))
        return state.copy(players = list)
    }

    fun updatePlayer(state: ScoreState, player: ScorePlayer): ScoreState =
        state.copy(players = state.players.map { if (it.id == player.id) player else it })

    // parses what was typed in the amount box, "+5", "-3", "12"
    fun parseAmount(text: String): Long? = text.trim().replace(" ", "").removePrefix("+").toLongOrNull()
}

// totals for one person across every game they played in, matched by name
data class PlayerStats(val name: String, val games: Int, val wins: Int, val best: Long?)

fun playerStats(games: List<Pair<ScoreState, Boolean>>): List<PlayerStats> {
    data class Acc(var name: String, var games: Int = 0, var wins: Int = 0, var best: Long? = null)
    val byName = LinkedHashMap<String, Acc>()
    for ((state, _) in games) {
        if (state.changes.isEmpty()) continue
        val scores = state.scores
        for (player in state.players) {
            val key = player.name.trim().lowercase()
            if (key.isEmpty()) continue
            val acc = byName.getOrPut(key) { Acc(player.name.trim()) }
            acc.games++
            if (player.id in state.winnerIds) acc.wins++
            val score = scores.getValue(player.id)
            // best means highest unless the game was one where low wins
            if (!state.rules.lowWins) acc.best = maxOf(acc.best ?: Long.MIN_VALUE, score)
        }
    }
    return byName.values.map { PlayerStats(it.name, it.games, it.wins, it.best) }.sortedWith(compareByDescending<PlayerStats> { it.wins }.thenByDescending { it.games })
}
