package com.forsakenblank.atlas.ui.sync

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CallMade
import androidx.compose.material.icons.outlined.CallReceived
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Wifi
import com.forsakenblank.atlas.ui.common.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import com.forsakenblank.atlas.ui.common.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import com.forsakenblank.atlas.ui.common.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import com.forsakenblank.atlas.ui.common.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forsakenblank.atlas.platform.DeviceKind
import com.forsakenblank.atlas.platform.KeepScreenOn
import com.forsakenblank.atlas.sync.Change
import com.forsakenblank.atlas.sync.ClientStep
import com.forsakenblank.atlas.sync.HostInfo
import com.forsakenblank.atlas.sync.PlanItem
import com.forsakenblank.atlas.sync.SyncStatus
import com.forsakenblank.atlas.ui.AtlasNavigator
import com.forsakenblank.atlas.ui.common.AtlasCard
import com.forsakenblank.atlas.ui.common.PageScaffold
import com.forsakenblank.atlas.ui.common.SectionTitle
import com.forsakenblank.atlas.ui.common.atlasApp
import com.forsakenblank.atlas.ui.theme.LocalSettings
import kotlinx.coroutines.launch

@Composable
fun SyncScreen(navigator: AtlasNavigator) {
    val app = atlasApp()
    val sync = app.sync
    val host by sync.host.collectAsStateWithLifecycle()
    val hostStatus by sync.hostStatus.collectAsStateWithLifecycle()
    val step by sync.client.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // a phone that dims mid sync drops off the wi-fi
    KeepScreenOn(host != null || step is ClientStep.Working)

    // only the PC hosts, the phone connects to it, like Prism
    val isPc = app.platform.kind == DeviceKind.PC
    val me = app.platform.kind.label.let { if (isPc) it else it.lowercase() }
    // the sync keeps going when this page is closed
    val appScope = app.appScope

    PageScaffold("Sync", onBack = navigator::back) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    "Swap changes between your phone and PC over Wi-Fi. Both need Atlas open and to be on the same network. " +
                        "Nothing goes through the internet, and everything sent is locked with the code.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            when (val current = step) {
                is ClientStep.Review -> item(key = "review") {
                    ReviewCard(current, me, onCancel = sync::reset, onSync = { ticked -> appScope.launch { sync.run(ticked) } })
                }
                else -> {
                    if (isPc) {
                        item(key = "host") {
                            HostCard(
                                host = host,
                                status = hostStatus,
                                onToggle = { on -> scope.launch { if (on) runCatching { sync.startHosting() } else sync.stopHosting() } },
                            )
                        }
                    }
                    item(key = "connect") {
                        ConnectCard(
                            step = current,
                            isPc = isPc,
                            onConnect = { address, code -> appScope.launch { sync.connect(address, code) } },
                            onReset = sync::reset,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HostCard(host: HostInfo?, status: SyncStatus?, onToggle: (Boolean) -> Unit) {
    AtlasCard(Modifier.fillMaxWidth()) {
        ListItem(
            leadingContent = { Icon(Icons.Outlined.Wifi, contentDescription = null) },
            headlineContent = { Text("Let a phone connect") },
            supportingContent = { Text("This PC shows an address and a code to type on the phone. You can leave this page and keep using Atlas while it syncs.") },
            trailingContent = { Switch(checked = host != null, onCheckedChange = onToggle) },
            colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        )
        if (host == null && status != null) {
            Text(status.text, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp))
        }
        AnimatedVisibility(host != null) {
            val info = host ?: return@AnimatedVisibility
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("Address")
                if (info.addresses.isEmpty()) {
                    Text("No network found. Connect to Wi-Fi first.", color = MaterialTheme.colorScheme.error)
                } else {
                    info.addresses.forEach { Text(it, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) }
                }
                Label("Code")
                Text(
                    info.code.chunked(3).joinToString(" "),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                status?.let { StatusLine(it) }
            }
        }
    }
}

@Composable
private fun ConnectCard(step: ClientStep, isPc: Boolean, onConnect: (String, String) -> Unit, onReset: () -> Unit) {
    val settings = LocalSettings.current
    var address by rememberSaveable { mutableStateOf(settings.lastSyncAddress) }
    var code by rememberSaveable { mutableStateOf("") }
    val busy = step is ClientStep.Working

    AtlasCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (isPc) "Connect to another PC" else "Connect to your PC", style = MaterialTheme.typography.titleMedium)
            Text(
                if (isPc) "Turn on \"Let a phone connect\" on the other PC, then type what it shows." else "On the PC, open Sync and turn on \"Let a phone connect\", then type the address and code it shows.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it.trim() },
                label = { Text("Address") },
                placeholder = { Text("The address the other device shows") },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = code,
                onValueChange = { text -> code = text.filter(Char::isDigit).take(6) },
                label = { Text("Code") },
                singleLine = true,
                enabled = !busy,
                textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace, letterSpacing = 4.sp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
            )
            when (step) {
                is ClientStep.Working -> StatusLine(step.status)
                is ClientStep.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text(step.text, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                }
                is ClientStep.Done -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(step.text, modifier = Modifier.weight(1f))
                }
                else -> Unit
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onConnect(address, code) }, enabled = !busy && address.isNotBlank() && code.length == 6) {
                    Text(if (step is ClientStep.Failed) "Try again" else "Connect")
                }
                if (step is ClientStep.Done || step is ClientStep.Failed) {
                    TextButton(onClick = onReset) { Text("Clear") }
                }
            }
        }
    }
}

@Composable
private fun ReviewCard(review: ClientStep.Review, me: String, onCancel: () -> Unit, onSync: (Map<String, Boolean>) -> Unit) {
    val plan = review.plan
    val peer = review.peer.name
    val ticked = remember(plan) { mutableStateMapOf<String, Boolean>().apply { putAll(plan.defaults()) } }
    val names = review.names
    val currency = LocalSettings.current.currencySymbol
    val label = remember(names, currency) { Labels(names, currency, peer) }
    val total = plan.items.size

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (review.firstTime && total > 0) {
            Text(
                "First sync between these two. Anything only one side has goes across, and things both made the same way, like starter packs, are joined up instead of doubled.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DirectionCard(Icons.Outlined.CallReceived, "From the $peer to this $me", plan.incoming, label, ticked)
        DirectionCard(Icons.Outlined.CallMade, "From this $me to the $peer", plan.outgoing, label, ticked)

        Text(
            if (total > 0) "Tick what you want. Unticked changes are skipped (new things will be offered again next time)." else "Already in sync.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { onSync(ticked.toMap()) }) { Text(if (total > 0) "Sync" else "Done") }
            OutlinedButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}

@Composable
private fun DirectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    items: List<PlanItem>,
    label: Labels,
    ticked: MutableMap<String, Boolean>,
) {
    AtlasCard(Modifier.fillMaxWidth()) {
        SectionHeader(icon, title, if (items.isEmpty()) "Nothing new." else if (items.size == 1) "1 change" else "${items.size} changes")
        if (items.isNotEmpty()) {
            items.groupBy { label.category(it) }.toSortedMap().forEach { (category, group) ->
                CategoryGroup(category, group, label, ticked)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

// a changed-on-both item shows in both directions, ticking one unticks the other
private fun MutableMap<String, Boolean>.tick(item: PlanItem, on: Boolean) {
    this[item.key] = on
    if (on) item.pairKey?.let { this[it] = false }
}

@Composable
private fun CategoryGroup(category: String, group: List<PlanItem>, label: Labels, ticked: MutableMap<String, Boolean>) {
    var open by remember { mutableStateOf(false) }
    val count = group.count { ticked[it.key] == true }
    val state = when (count) {
        group.size -> ToggleableState.On
        0 -> ToggleableState.Off
        else -> ToggleableState.Indeterminate
    }
    Row(
        Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TriStateCheckbox(state = state, onClick = {
            val next = state != ToggleableState.On
            group.forEach { ticked.tick(it, next) }
        })
        Column(Modifier.weight(1f)) {
            Text(category, style = MaterialTheme.typography.titleSmall)
            Text(
                label.groupSummary(group),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            if (count == group.size) "${group.size}" else "$count of ${group.size}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { open = !open }) { Text(if (open) "Hide" else "Show") }
    }
    AnimatedVisibility(open) {
        Column {
            group.take(300).forEach { item ->
                Row(Modifier.fillMaxWidth().padding(start = 40.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = ticked[item.key] == true, onCheckedChange = { yes -> ticked.tick(item, yes) })
                    Column(Modifier.weight(1f)) {
                        Text(label.title(item), style = MaterialTheme.typography.bodyMedium)
                        Text(label.detail(item), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (group.size > 300) {
                Text("and ${group.size - 300} more", Modifier.padding(start = 56.dp, bottom = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SectionHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        headlineContent = { Text(title, fontWeight = FontWeight.SemiBold) },
        supportingContent = { Text(subtitle) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
    )
}

@Composable
private fun StatusLine(status: SyncStatus) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(status.text, style = MaterialTheme.typography.bodyMedium)
        val fraction = status.fraction
        if (fraction != null) {
            LinearProgressIndicator(progress = { fraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.sp)
}
