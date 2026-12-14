@file:OptIn(ExperimentalMaterial3Api::class)

package com.forsakenblank.atlas.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.forsakenblank.atlas.ui.theme.onColor

// one menu model for right clicks on the pc and long presses on the phone

class MenuHeader(val title: String, val subtitle: String? = null, val icon: ImageVector? = null, val color: Color? = null)

sealed interface MenuEntry

class MenuAction(
    val label: String,
    val icon: ImageVector? = null,
    val shortcut: String? = null,
    val danger: Boolean = false,
    val enabled: Boolean = true,
    val checked: Boolean = false,
    val onClick: () -> Unit,
) : MenuEntry

class MenuSub(val label: String, val icon: ImageVector?, val entries: List<MenuEntry>) : MenuEntry

object MenuSeparator : MenuEntry

class Menu(val header: MenuHeader?, val entries: List<MenuEntry>)

class MenuBuilder {
    val entries = mutableListOf<MenuEntry>()

    fun item(
        label: String,
        icon: ImageVector? = null,
        shortcut: String? = null,
        danger: Boolean = false,
        enabled: Boolean = true,
        checked: Boolean = false,
        onClick: () -> Unit,
    ) {
        entries += MenuAction(label, icon, shortcut, danger, enabled, checked, onClick)
    }

    fun separator() {
        if (entries.isNotEmpty() && entries.last() != MenuSeparator) entries += MenuSeparator
    }

    fun sub(label: String, icon: ImageVector? = null, build: MenuBuilder.() -> Unit) {
        val inner = MenuBuilder().apply(build).entries
        if (inner.isNotEmpty()) entries += MenuSub(label, icon, inner)
    }
}

fun menu(header: MenuHeader? = null, build: MenuBuilder.() -> Unit): Menu =
    Menu(header, MenuBuilder().apply(build).entries.dropLastWhile { it == MenuSeparator })

// holds the menu on screen, at a point in the window or as a sheet when there is no point
class MenuHost {
    internal var shown by mutableStateOf<Pair<Menu, Offset?>?>(null)

    fun show(menu: Menu, at: Offset?) {
        if (menu.entries.isNotEmpty()) shown = menu to at
    }

    fun dismiss() {
        shown = null
    }
}

val LocalMenuHost = staticCompositionLocalOf { MenuHost() }

// wraps a window's content, menus opened anywhere inside it are drawn here
@Composable
fun MenuLayer(host: MenuHost, content: @Composable () -> Unit) {
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val pc = isPc()
    CompositionLocalProvider(LocalMenuHost provides host) {
        Box(Modifier.fillMaxSize().onGloballyPositioned { coords = it }) {
            content()
            val (menu, at) = host.shown ?: return@Box
            val local = at?.let { point -> coords?.takeIf { it.isAttached }?.windowToLocal(point) }
            if (pc && local != null) {
                Box(Modifier.offset { IntOffset(local.x.toInt(), local.y.toInt()) }.size(1.dp)) {
                    DropdownMenu(expanded = true, onDismissRequest = host::dismiss) {
                        PopupEntries(menu.entries, host::dismiss)
                    }
                }
            } else {
                MenuSheet(menu, host::dismiss)
            }
        }
    }
}

@Composable
private fun PopupEntries(entries: List<MenuEntry>, dismiss: () -> Unit) {
    entries.forEach { entry ->
        when (entry) {
            MenuSeparator -> HorizontalDivider(Modifier.padding(vertical = 4.dp))
            is MenuAction -> DropdownMenuItem(
                text = { Text(entry.label) },
                enabled = entry.enabled,
                onClick = {
                    dismiss()
                    entry.onClick()
                },
                leadingIcon = entryIcon(entry.icon, entry.checked, entry.danger),
                trailingIcon = entry.shortcut?.let {
                    {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                colors = if (entry.danger) {
                    androidx.compose.material3.MenuDefaults.itemColors(
                        textColor = MaterialTheme.colorScheme.error,
                        leadingIconColor = MaterialTheme.colorScheme.error,
                    )
                } else {
                    androidx.compose.material3.MenuDefaults.itemColors()
                },
                modifier = Modifier.handCursor(),
            )
            is MenuSub -> SubmenuItem(entry, dismiss)
        }
    }
}

// a submenu flies out to the side of its row
@Composable
private fun SubmenuItem(entry: MenuSub, dismiss: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    Box(Modifier.onSizeChanged { size = it }) {
        DropdownMenuItem(
            text = { Text(entry.label) },
            onClick = { open = !open },
            leadingIcon = entryIcon(entry.icon, false, false),
            trailingIcon = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
            modifier = Modifier.handCursor(),
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            offset = with(density) { DpOffset(size.width.toDp(), -size.height.toDp()) },
        ) {
            PopupEntries(entry.entries, dismiss)
        }
    }
}

private fun entryIcon(icon: ImageVector?, checked: Boolean, danger: Boolean): (@Composable () -> Unit)? = when {
    checked -> {
        { Icon(Icons.Outlined.Check, contentDescription = null) }
    }
    icon != null -> {
        { Icon(icon, contentDescription = null, tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    else -> null
}

// the phone's version, a sheet with the item at the top like Spotify's
@Composable
private fun MenuSheet(menu: Menu, dismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = state) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
            menu.header?.let { header ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val tint = header.color ?: MaterialTheme.colorScheme.primaryContainer
                    Box(Modifier.size(44.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) {
                        header.icon?.let { Icon(it, contentDescription = null, tint = tint.onColor()) }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(header.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        header.subtitle?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
            }
            SheetEntries(menu.entries, dismiss, indent = false)
        }
    }
}

@Composable
private fun SheetEntries(entries: List<MenuEntry>, dismiss: () -> Unit, indent: Boolean) {
    entries.forEach { entry ->
        when (entry) {
            MenuSeparator -> HorizontalDivider(Modifier.padding(vertical = 4.dp, horizontal = 16.dp))
            is MenuAction -> {
                val color = if (entry.danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                ListItem(
                    headlineContent = { Text(entry.label, color = if (entry.enabled) color else color.copy(alpha = 0.4f)) },
                    leadingContent = entryIcon(entry.icon, entry.checked, entry.danger),
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .padding(start = if (indent) 24.dp else 0.dp)
                        .atlasClickable(
                            onClick = {
                                dismiss()
                                entry.onClick()
                            },
                            enabled = entry.enabled,
                            scaleOnPress = false,
                        ),
                )
            }
            is MenuSub -> {
                var open by remember { mutableStateOf(false) }
                ListItem(
                    headlineContent = { Text(entry.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingContent = entryIcon(entry.icon, false, false),
                    trailingContent = { Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.atlasClickable(onClick = { open = !open }, scaleOnPress = false),
                )
                if (open) SheetEntries(entry.entries, dismiss, indent = true)
            }
        }
    }
}
