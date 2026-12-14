package com.forsakenblank.atlas.ui.shell

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.forsakenblank.atlas.data.Section
import com.forsakenblank.atlas.data.SidebarStyle
import com.forsakenblank.atlas.ui.common.Icon
import com.forsakenblank.atlas.ui.common.WithTooltip
import com.forsakenblank.atlas.ui.common.atlasApp
import com.forsakenblank.atlas.ui.common.atlasClickable
import com.forsakenblank.atlas.ui.common.isPc
import com.forsakenblank.atlas.ui.sectionIcon
import com.forsakenblank.atlas.ui.theme.LocalSettings
import com.forsakenblank.atlas.ui.theme.onColor

// the side of the window: the Atlas logo, every section in groups, then sync and settings at the bottom
@Composable
fun Sidebar(
    current: Section?,
    labels: Boolean,
    onOpen: (Section) -> Unit,
    onSync: () -> Unit,
    onSettings: () -> Unit,
    onPalette: () -> Unit,
    onToggle: () -> Unit,
    settingsOpen: Boolean,
    syncOpen: Boolean,
) {
    val settings = LocalSettings.current
    val app = atlasApp()
    val hidden = settings.hiddenSections
    val saved = settings.paneSplits["sidebar"] ?: 236f
    var width by remember(saved) { mutableFloatStateOf(saved) }
    val shownWidth: Dp = if (labels) width.dp else 76.dp
    val animated by animateDpAsState(shownWidth, label = "sidebar")

    val container = when (settings.sidebarStyle) {
        SidebarStyle.SOLID -> MaterialTheme.colorScheme.surfaceContainerLow
        SidebarStyle.GLASS -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
        SidebarStyle.TRANSPARENT -> Color.Transparent
    }
    Row(Modifier.fillMaxHeight()) {
        Surface(
            color = container,
            border = if (settings.sidebarStyle == SidebarStyle.GLASS) BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)) else null,
            modifier = Modifier.width(animated).fillMaxHeight(),
        ) {
            Column(Modifier.fillMaxHeight().padding(horizontal = if (labels) 12.dp else 10.dp, vertical = 12.dp)) {
                Logo(labels)
                Spacer(Modifier.height(12.dp))
                if (labels && isPc()) {
                    JumpButton(onPalette)
                    Spacer(Modifier.height(8.dp))
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Section.groups.forEach { (group, sections) ->
                        val visible = sections.filter { it !in hidden }
                        if (visible.isEmpty()) return@forEach
                        if (labels) {
                            Text(
                                group.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
                            )
                        } else {
                            Spacer(Modifier.height(10.dp))
                        }
                        visible.forEach { section ->
                            SideItem(
                                icon = sectionIcon(section, section == current),
                                label = section.label,
                                selected = section == current,
                                labels = labels,
                                onClick = { if (section != current) onOpen(section) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                SideItem(Icons.Outlined.Sync, "Sync", selected = syncOpen, labels = labels, onClick = onSync)
                SideItem(Icons.Outlined.Settings, "Settings", selected = settingsOpen, labels = labels, onClick = onSettings, shortcut = "Ctrl+,")
                SideItem(
                    if (labels) Icons.Outlined.ChevronLeft else Icons.Outlined.ChevronRight,
                    if (labels) "Collapse sidebar" else "Expand sidebar",
                    selected = false, labels = labels, onClick = onToggle, shortcut = "Ctrl+B", muted = true,
                )
            }
        }
        // drag the edge to make the sidebar wider or narrower, the width is remembered
        if (labels && isPc()) {
            val density = LocalDensity.current
            Box(
                Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .pointerHoverIcon(com.forsakenblank.atlas.platform.resizeCursor(horizontal = true))
                    .draggable(
                        orientation = Orientation.Horizontal,
                        state = rememberDraggableState { delta -> width = (width + with(density) { delta.toDp().value }).coerceIn(180f, 340f) },
                        onDragStopped = { app.updateSettings { s -> s.copy(paneSplits = s.paneSplits + ("sidebar" to width)) } },
                    ),
            )
        }
    }
}

@Composable
private fun Logo(labels: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = if (labels) 6.dp else 6.dp)) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(primary, tertiary))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Route, contentDescription = "Atlas", tint = primary.onColor())
        }
        if (labels) {
            Spacer(Modifier.width(12.dp))
            Text("Atlas", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun JumpButton(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .atlasClickable(onClick = onClick, scaleOnPress = false)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Text("Jump to…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text("Ctrl K", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
    }
}

// one row of the sidebar: a soft pill behind it on hover, the icon nudges over and the label brightens
@Composable
private fun SideItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    labels: Boolean,
    onClick: () -> Unit,
    shortcut: String? = null,
    muted: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val still = LocalSettings.current.reduceMotion
    val pill by animateColorAsState(
        when {
            selected -> MaterialTheme.colorScheme.secondaryContainer
            hovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
            else -> Color.Transparent
        },
        label = "pill",
    )
    val nudge by animateDpAsState(if (hovered && !selected && !still) 3.dp else 0.dp, label = "nudge")
    val bright by animateFloatAsState(if (selected || hovered) 1f else if (muted) 0.6f else 0.8f, label = "bright")
    val content = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    WithTooltip(if (labels) null else label, source) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(if (labels) 40.dp else 48.dp)
                .clip(RoundedCornerShape(if (labels) 12.dp else 16.dp))
                .background(pill)
                .hoverable(source)
                .atlasClickable(onClick = onClick, interactionSource = source, scaleOnPress = true)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (labels) Arrangement.Start else Arrangement.Center,
        ) {
            Icon(icon, contentDescription = if (labels) null else label, tint = content.copy(alpha = bright), modifier = Modifier.offset(x = nudge).size(22.dp))
            if (labels) {
                Spacer(Modifier.width(14.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = content.copy(alpha = bright),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).offset(x = nudge),
                )
                if (shortcut != null && hovered) {
                    Text(shortcut, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
