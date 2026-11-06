package com.forsakenblank.atlas.ui.tools

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Toll
import androidx.compose.material.icons.outlined.Scoreboard
import androidx.compose.material.icons.outlined.AvTimer
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.ui.graphics.vector.ImageVector

enum class Tool(val id: String, val title: String, val blurb: String, val icon: ImageVector) {
    SCORE("score", "Score counter", "Keep score for games, with rounds and a leaderboard", Icons.Outlined.Scoreboard),
    TIMERS("timers", "Timers", "Several named timers at once", Icons.Outlined.AvTimer),
    WORLD_CLOCK("world-clock", "World clock", "The time in other countries", Icons.Outlined.Public),
    TEAMS("teams", "Team picker", "Split names into random teams", Icons.Outlined.Groups),
    WHEEL("wheel", "Wheel spinner", "Spin a wheel to pick one", Icons.Outlined.Album),
    BRACKET("bracket", "Tournament", "A knockout bracket for any number of players", Icons.Outlined.AccountTree),
    BEST_VALUE("best-value", "Best value", "Compare packs by price per gram, litre or item", Icons.Outlined.Sell),
    DICE("dice", "Dice", "Roll any dice, even 2d6+3", Icons.Outlined.Casino),
    COIN("coin", "Coin flip", "Heads or tails, with a tally", Icons.Outlined.Toll),
    RANDOM_NUMBER("random-number", "Random number", "Any range, with or without repeats", Icons.Outlined.Numbers),
    PICKER("picker", "Picker", "Pick one, shuffle or make teams", Icons.Outlined.Shuffle),
    ODDS("odds", "Odds converter", "Fractional, decimal, American and %", Icons.Outlined.SwapHoriz),
    STREAK_ODDS("streak-odds", "Streak odds", "Your chances over many tries", Icons.Outlined.Repeat),
    PERCENT("percent", "Percentages", "Percent of, change, add or take off", Icons.Outlined.Percent),
    TIP("tip", "Tip and split", "Share a bill and the tip", Icons.Outlined.Receipt),
    UNITS("units", "Unit converter", "Length, weight, temperature and more", Icons.Outlined.Straighten),
    DATES("dates", "Dates", "Days between, add days, find the weekday", Icons.Outlined.DateRange),
    COUNTER("counter", "Counter", "A tally with big buttons", Icons.Outlined.AddCircle),
    STOPWATCH("stopwatch", "Stopwatch", "Laps with splits", Icons.Outlined.Timer);

    companion object {
        fun fromId(id: String?): Tool? = entries.firstOrNull { it.id == id }
    }
}
