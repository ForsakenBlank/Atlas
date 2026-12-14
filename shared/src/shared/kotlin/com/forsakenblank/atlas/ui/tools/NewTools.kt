package com.forsakenblank.atlas.ui.tools

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.forsakenblank.atlas.data.NamedTimer
import com.forsakenblank.atlas.ui.common.AtlasCard
import com.forsakenblank.atlas.ui.common.Button
import com.forsakenblank.atlas.ui.common.FilledTonalButton
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.IconButton
import com.forsakenblank.atlas.ui.common.OutlinedButton
import com.forsakenblank.atlas.ui.common.atlasApp
import com.forsakenblank.atlas.ui.common.rememberHaptic
import com.forsakenblank.atlas.ui.theme.ItemColors
import com.forsakenblank.atlas.ui.theme.LocalSettings
import com.forsakenblank.atlas.ui.theme.onColor
import com.forsakenblank.atlas.util.PackUnit
import com.forsakenblank.atlas.util.firstRound
import com.forsakenblank.atlas.util.formatMoney
import com.forsakenblank.atlas.util.parseNumberInput
import com.forsakenblank.atlas.util.splitIntoNTeams
import com.forsakenblank.atlas.util.unitPrice
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// timers: several named ones running at once, they keep going when Atlas closes because the end time is saved

private fun timerLabel(millis: Long): String {
    val total = (millis + 999) / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

@Composable
internal fun TimersTool() {
    val app = atlasApp()
    val settings = LocalSettings.current
    val timers = settings.namedTimers
    val buzz = rememberHaptic()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(250)
            now = System.currentTimeMillis()
        }
    }
    // a timer that runs out buzzes once and shows 00:00 until it is reset
    val finished = remember { mutableStateListOf<String>() }
    LaunchedEffect(now) {
        timers.filter { it.endsAt != null && it.endsAt <= now && it.id !in finished }.forEach {
            finished += it.id
            buzz()
            app.platform.vibrate(600)
            app.platform.showPopup(com.forsakenblank.atlas.platform.CornerPopup("Timer done", "${it.name} has finished"))
        }
    }
    fun update(transform: (List<NamedTimer>) -> List<NamedTimer>) = app.updateSettings { it.copy(namedTimers = transform(it.namedTimers)) }

    var name by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("5") }
    ResultCard("New timer") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(1f))
            NumberField(minutes, { minutes = it }, "Minutes", modifier = Modifier.width(110.dp))
        }
        FlowRow2(listOf(1, 3, 5, 10, 15, 25, 30, 60)) { m -> minutes = m.toString() }
        Button(
            onClick = {
                val secs = ((parseNumberInput(minutes) ?: 0.0) * 60).toLong()
                if (secs > 0) {
                    val id = java.util.UUID.randomUUID().toString().take(8)
                    update { it + NamedTimer(id, name.ifBlank { "Timer ${timers.size + 1}" }, secs, endsAt = System.currentTimeMillis() + secs * 1000) }
                    name = ""
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Start") }
    }
    timers.forEach { t ->
        val left = when {
            t.endsAt != null -> (t.endsAt - now).coerceAtLeast(0)
            t.leftMillis != null -> t.leftMillis
            else -> t.seconds * 1000
        }
        val done = t.endsAt != null && left == 0L
        AtlasCard(Modifier.fillMaxWidth(), color = if (done) MaterialTheme.colorScheme.errorContainer else null) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t.name, style = MaterialTheme.typography.titleMedium)
                    Text(timerLabel(left), style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.SemiBold)
                }
                if (t.endsAt != null && !done) {
                    IconButton(onClick = { update { l -> l.map { if (it.id == t.id) it.copy(endsAt = null, leftMillis = left) else it } } }) {
                        Icon(Icons.Outlined.Pause, contentDescription = "Pause")
                    }
                } else if (!done) {
                    IconButton(onClick = { update { l -> l.map { if (it.id == t.id) it.copy(endsAt = System.currentTimeMillis() + left, leftMillis = null) else it } } }) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = "Carry on")
                    }
                }
                IconButton(onClick = {
                    finished.remove(t.id)
                    update { l -> l.map { if (it.id == t.id) it.copy(endsAt = System.currentTimeMillis() + t.seconds * 1000, leftMillis = null) else it } }
                }) { Icon(Icons.Outlined.Replay, contentDescription = "Start again") }
                IconButton(onClick = { update { l -> l.filterNot { it.id == t.id } } }) { Icon(Icons.Outlined.Delete, contentDescription = "Remove") }
            }
        }
    }
    if (timers.isEmpty()) Hint("Timers you start show here and keep counting down even if you close Atlas.")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRow2(values: List<Int>, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEach { v -> OutlinedButton(onClick = { onPick(v) }) { Text("$v min") } }
    }
}

// world clock

private val zoneChoices = listOf(
    "Europe/London", "Europe/Dublin", "Europe/Paris", "Europe/Berlin", "Europe/Madrid", "Europe/Rome", "Europe/Athens",
    "Europe/Istanbul", "Europe/Moscow", "Africa/Cairo", "Africa/Lagos", "Africa/Johannesburg", "Asia/Dubai", "Asia/Karachi",
    "Asia/Kolkata", "Asia/Dhaka", "Asia/Bangkok", "Asia/Singapore", "Asia/Hong_Kong", "Asia/Shanghai", "Asia/Seoul",
    "Asia/Tokyo", "Australia/Perth", "Australia/Sydney", "Pacific/Auckland", "Pacific/Honolulu", "America/Anchorage",
    "America/Los_Angeles", "America/Denver", "America/Chicago", "America/New_York", "America/Toronto", "America/Mexico_City",
    "America/Bogota", "America/Sao_Paulo", "America/Buenos_Aires", "Atlantic/Reykjavik",
)

private fun placeName(zone: String) = zone.substringAfterLast('/').replace('_', ' ')

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorldClockTool() {
    val app = atlasApp()
    val settings = LocalSettings.current
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = ZonedDateTime.now()
        }
    }
    val clock = DateTimeFormatter.ofPattern(if (settings.use24Hour) "HH:mm" else "h:mm a")
    val day = DateTimeFormatter.ofPattern("EEE d MMM")
    val here = now.zone
    ResultCard("Here") {
        Text(clock.format(now), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.SemiBold)
        Text("${day.format(now)} · ${placeName(here.id)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    settings.worldClocks.forEach { id ->
        val zone = runCatching { ZoneId.of(id) }.getOrNull() ?: return@forEach
        val there = now.withZoneSameInstant(zone)
        val diffHours = (there.offset.totalSeconds - now.offset.totalSeconds) / 3600.0
        AtlasCard(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(placeName(id), style = MaterialTheme.typography.titleMedium)
                    val rel = when {
                        diffHours == 0.0 -> "Same time as here"
                        diffHours > 0 -> "${niceHours(diffHours)} ahead"
                        else -> "${niceHours(-diffHours)} behind"
                    }
                    val dayNote = when (there.toLocalDate().compareTo(now.toLocalDate())) {
                        0 -> ""
                        1 -> ", tomorrow"
                        else -> ", yesterday"
                    }
                    Text(rel + dayNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(clock.format(there), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { app.updateSettings { it.copy(worldClocks = it.worldClocks - id) } }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Remove ${placeName(id)}")
                }
            }
        }
    }
    var adding by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("") }
    if (!adding) {
        OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Text("Add a place")
        }
    } else {
        ResultCard("Add a place") {
            OutlinedTextField(filter, { filter = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            val all = (zoneChoices + java.time.ZoneId.getAvailableZoneIds().filter { it.contains('/') && !it.startsWith("Etc") }.sorted()).distinct()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                all.filter { it !in settings.worldClocks && (filter.isBlank() || placeName(it).contains(filter.trim(), true)) }.take(30).forEach { id ->
                    OutlinedButton(onClick = {
                        app.updateSettings { it.copy(worldClocks = it.worldClocks + id) }
                        adding = false
                        filter = ""
                    }) { Text(placeName(id)) }
                }
            }
        }
    }
}

private fun niceHours(h: Double): String = if (h == Math.floor(h)) "${h.toInt()} h" else "%.1f h".format(h)

// team picker

@Composable
internal fun TeamsTool() {
    var names by rememberSaveable { mutableStateOf("") }
    var teamCount by rememberSaveable { mutableStateOf(2) }
    var teams by remember { mutableStateOf<List<List<String>>>(emptyList()) }
    val buzz = rememberHaptic()
    val people = names.lines().map { it.trim() }.filter { it.isNotEmpty() }
    OutlinedTextField(
        names, { names = it }, label = { Text("Names, one per line") },
        minLines = 5, modifier = Modifier.fillMaxWidth(),
    )
    Stepper("Teams", teamCount, { teamCount = it }, 2..maxOf(2, minOf(10, people.size.coerceAtLeast(2))))
    Button(onClick = {
        buzz()
        teams = splitIntoNTeams(people, teamCount)
    }, enabled = people.size >= 2, modifier = Modifier.fillMaxWidth()) { Text(if (teams.isEmpty()) "Make teams" else "Shuffle again") }
    teams.forEachIndexed { i, team ->
        val color = Color(ItemColors[(i * 3) % ItemColors.size])
        AtlasCard(Modifier.fillMaxWidth(), color = color.copy(alpha = 0.18f)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Team ${i + 1}", style = MaterialTheme.typography.titleMedium, color = color)
                team.forEach { Text(it) }
            }
        }
    }
}

// wheel spinner

@Composable
internal fun WheelTool() {
    var names by rememberSaveable { mutableStateOf("Pizza\nCurry\nBurgers\nSushi\nTacos") }
    var result by remember { mutableStateOf<String?>(null) }
    val options = names.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val angle = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val buzz = rememberHaptic()
    val colors = ItemColors
    var spinning by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.TopCenter) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(1f).padding(12.dp).rotate(angle.value)) {
                if (options.isEmpty()) return@Canvas
                val sweep = 360f / options.size
                options.forEachIndexed { i, _ ->
                    drawArc(Color(colors[(i * 5) % colors.size]), startAngle = -90f + i * sweep, sweepAngle = sweep, useCenter = true, size = Size(size.width, size.height))
                }
                drawCircle(Color.White.copy(alpha = 0.85f), radius = size.minDimension * 0.06f)
            }
            // the names sit on top, turning with the wheel
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).padding(12.dp).rotate(angle.value), contentAlignment = Alignment.Center) {
                val radius = with(LocalDensity.current) { maxWidth.toPx() } * 0.3f
                if (options.isNotEmpty()) {
                    val sweep = 360f / options.size
                    options.forEachIndexed { i, name ->
                        val mid = Math.toRadians((-90f + i * sweep + sweep / 2).toDouble())
                        Text(
                            name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Color(colors[(i * 5) % colors.size]).onColor(),
                            modifier = Modifier
                                .widthIn(max = 110.dp)
                                .offset { IntOffset((cos(mid) * radius).toInt(), (sin(mid) * radius).toInt()) },
                        )
                    }
                }
            }
            // the pointer at the top
            Canvas(Modifier.size(28.dp)) {
                val p = Path().apply {
                    moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close()
                }
                drawPath(p, Color(0xFF222222))
            }
        }
    }
    Button(
        enabled = options.size >= 2 && !spinning,
        onClick = {
            spinning = true
            result = null
            scope.launch {
                val turns = 5 + Random.nextInt(3)
                val target = angle.value + turns * 360f + Random.nextFloat() * 360f
                angle.animateTo(target, tween(3600, easing = CubicBezierEasing(0.1f, 0.8f, 0.2f, 1f)))
                // the slice under the pointer at the top
                val sweep = 360f / options.size
                val at = ((360f - (angle.value % 360f)) % 360f)
                result = options[(at / sweep).toInt().coerceIn(0, options.lastIndex)]
                buzz()
                spinning = false
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Spin") }
    result?.let {
        ResultCard("The wheel picked") {
            Text(it, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
    OutlinedTextField(names, { names = it }, label = { Text("Options, one per line") }, minLines = 4, modifier = Modifier.fillMaxWidth())
}

// tournament bracket

@Composable
internal fun BracketTool() {
    var names by rememberSaveable { mutableStateOf("") }
    var rounds by remember { mutableStateOf<List<List<Pair<String?, String?>>>>(emptyList()) }
    // the winner picked in each match, by round and match number
    val winners = remember { mutableStateOf(mapOf<Pair<Int, Int>, String>()) }
    val players = names.lines().map { it.trim() }.filter { it.isNotEmpty() }

    fun rebuild(first: List<Pair<String?, String?>>, picks: Map<Pair<Int, Int>, String>): List<List<Pair<String?, String?>>> {
        val out = mutableListOf(first)
        var current = first
        var r = 0
        while (current.size > 1) {
            val next = current.chunked(2).mapIndexed { m, pair ->
                fun winnerOf(match: Int): String? {
                    val (a, b) = current[match]
                    return picks[r to match] ?: when {
                        a != null && b == null -> a
                        b != null && a == null -> b
                        else -> null
                    }
                }
                winnerOf(m * 2) to (if (pair.size > 1) winnerOf(m * 2 + 1) else null)
            }
            out += next
            current = next
            r++
        }
        return out
    }

    OutlinedTextField(names, { names = it }, label = { Text("Players or teams, one per line") }, minLines = 4, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {
            winners.value = emptyMap()
            rounds = rebuild(firstRound(players, Random), emptyMap())
        }, enabled = players.size >= 2, modifier = Modifier.weight(1f)) { Text("Make bracket") }
        OutlinedButton(onClick = {
            winners.value = emptyMap()
            rounds = rebuild(firstRound(players), emptyMap())
        }, enabled = players.size >= 2, modifier = Modifier.weight(1f)) { Text("In this order") }
    }
    if (rounds.isNotEmpty()) {
        Hint("Tap a name to send them through to the next round.")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            rounds.forEachIndexed { r, matches ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), modifier = Modifier.width(170.dp)) {
                    Text(
                        when (matches.size) { 1 -> if (r == rounds.lastIndex && rounds.size > 1) "Final" else "Final"; 2 -> "Semi finals"; 4 -> "Quarter finals"; else -> "Round ${r + 1}" },
                        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                    )
                    matches.forEachIndexed { m, (a, b) ->
                        AtlasCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(8.dp)) {
                                listOf(a, b).forEach { name ->
                                    val won = winners.value[r to m] == name && name != null
                                    Text(
                                        name ?: if (r == 0) "bye" else "…",
                                        fontWeight = if (won) FontWeight.Bold else FontWeight.Normal,
                                        color = if (name == null) MaterialTheme.colorScheme.onSurfaceVariant else if (won) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .then(if (name != null && r < rounds.lastIndex && a != null && b != null) Modifier.clickable {
                                                winners.value = winners.value + ((r to m) to name)
                                                rounds = rebuild(rounds.first(), winners.value)
                                            } else Modifier)
                                            .padding(6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            val champion = rounds.lastOrNull()?.singleOrNull()?.let { (a, b) -> if (b == null) a else null }
            if (champion != null && rounds.size > 1) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(140.dp).padding(top = 24.dp)) {
                    Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = Color(0xFFFFC107), modifier = Modifier.size(48.dp))
                    Text(champion, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

// best value: which pack is cheapest for what you get

private class Pack(val name: String = "", val price: String = "", val amount: String = "", val count: String = "1")

@Composable
internal fun BestValueTool() {
    val symbol = LocalSettings.current.currencySymbol
    var unit by rememberSaveable { mutableStateOf(PackUnit.GRAM) }
    val packs = remember { mutableStateListOf(Pack(name = "Pack A"), Pack(name = "Pack B")) }
    ChoiceRow(PackUnit.entries, unit, { it.label }) { unit = it }
    val prices = packs.map { p ->
        val pence = parseNumberInput(p.price)?.let { Math.round(it * 100) } ?: 0
        val amount = parseNumberInput(p.amount) ?: 0.0
        unitPrice(pence, amount, unit, p.count.toIntOrNull() ?: 1)
    }
    val best = prices.filterNotNull().minOrNull()
    packs.forEachIndexed { i, p ->
        val price = prices[i]
        val isBest = price != null && price == best && prices.count { it != null } > 1
        AtlasCard(Modifier.fillMaxWidth(), color = if (isBest) MaterialTheme.colorScheme.primaryContainer else null) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(p.name, { packs[i] = Pack(it, p.price, p.amount, p.count) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(onClick = { packs.removeAt(i) }, enabled = packs.size > 2) { Icon(Icons.Outlined.Delete, contentDescription = "Remove") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(p.price, { packs[i] = Pack(p.name, it, p.amount, p.count) }, "Price", modifier = Modifier.weight(1f), prefix = symbol)
                    NumberField(p.amount, { packs[i] = Pack(p.name, p.price, it, p.count) }, "Size", modifier = Modifier.weight(1f), suffix = unit.label)
                    NumberField(p.count, { packs[i] = Pack(p.name, p.price, p.amount, it) }, "Packs", modifier = Modifier.width(90.dp), wholeNumber = true)
                }
                if (price != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${formatMoney(price / 100.0, symbol)} per ${unit.base}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (isBest) {
                            Text("Best value", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        } else if (best != null && best > 0) {
                            Text("+%.0f%%".format((price / best - 1) * 100), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
    FilledTonalButton(onClick = { packs += Pack(name = "Pack ${('A' + packs.size)}") }, enabled = packs.size < 12, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Outlined.Add, contentDescription = null)
        Text("Add another")
    }
    Hint("Example: sweets at ${symbol}3.48 for 400 g work out at ${formatMoney(87.0 / 100, symbol)} per 100 g.")
}

