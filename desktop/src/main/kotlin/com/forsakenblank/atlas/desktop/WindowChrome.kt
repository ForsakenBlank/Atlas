package com.forsakenblank.atlas.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.FilterNone
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.WindowState
import com.forsakenblank.atlas.platform.CornerPopup
import com.forsakenblank.atlas.ui.common.atlasClickable
import com.forsakenblank.atlas.ui.theme.onColor
import kotlinx.coroutines.delay
import java.awt.Cursor
import java.awt.Window

// Atlas's own title bar, in the theme's colours: the logo, a jump box and the window buttons
@Composable
fun WindowScope.TitleBar(state: WindowState, title: String, onJump: (() -> Unit)?, onClose: () -> Unit) {
    val maximized = state.placement == WindowPlacement.Maximized
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().height(38.dp)) {
        WindowDraggableArea(
            Modifier.fillMaxSize().pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    state.placement = if (state.placement == WindowPlacement.Maximized) WindowPlacement.Floating else WindowPlacement.Maximized
                })
            },
        ) {
            Row(Modifier.fillMaxSize().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                val primary = MaterialTheme.colorScheme.primary
                Box(
                    Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(Brush.linearGradient(listOf(primary, MaterialTheme.colorScheme.tertiary))),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Route, contentDescription = null, tint = primary.onColor(), modifier = Modifier.size(14.dp)) }
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                if (onJump != null) {
                    Row(
                        Modifier
                            .width(320.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                            .atlasClickable(onClick = onJump, scaleOnPress = false)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Jump to anything", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text("Ctrl K", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                    }
                }
                Spacer(Modifier.weight(1f))
                WindowButton(Icons.Outlined.Remove, "Minimise") { state.isMinimized = true }
                WindowButton(if (maximized) Icons.Outlined.FilterNone else Icons.Outlined.CropSquare, if (maximized) "Restore" else "Maximise") {
                    state.placement = if (maximized) WindowPlacement.Floating else WindowPlacement.Maximized
                }
                WindowButton(Icons.Outlined.Close, "Close", danger = true, onClick = onClose)
            }
        }
    }
}

@Composable
private fun WindowButton(icon: ImageVector, label: String, danger: Boolean = false, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val bg = when {
        hovered && danger -> Color(0xFFE81123)
        hovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    Box(
        Modifier
            .width(46.dp)
            .fillMaxHeight()
            .background(bg)
            .hoverable(source)
            .atlasClickable(onClick = onClick, interactionSource = source, scaleOnPress = false),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp), tint = if (hovered && danger) Color.White else MaterialTheme.colorScheme.onSurface)
    }
}

// a window without the system frame has no edges to grab, these thin strips put them back
@Composable
fun BoxScope.ResizeEdges(window: Window, state: WindowState) {
    if (state.placement != WindowPlacement.Floating) return
    val edge = 5.dp
    @Composable
    fun strip(modifier: Modifier, cursor: Int, dx: Int, dy: Int) {
        Box(
            modifier
                .pointerHoverIcon(PointerIcon(Cursor(cursor)))
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        val b = window.bounds
                        val min = window.minimumSize
                        var x = b.x
                        var y = b.y
                        var w = b.width
                        var h = b.height
                        val ddx = drag.x.toInt()
                        val ddy = drag.y.toInt()
                        if (dx > 0) w = (w + ddx).coerceAtLeast(min.width)
                        if (dx < 0) {
                            val nw = (w - ddx).coerceAtLeast(min.width)
                            x += w - nw
                            w = nw
                        }
                        if (dy > 0) h = (h + ddy).coerceAtLeast(min.height)
                        if (dy < 0) {
                            val nh = (h - ddy).coerceAtLeast(min.height)
                            y += h - nh
                            h = nh
                        }
                        window.setBounds(x, y, w, h)
                    }
                },
        )
    }
    strip(Modifier.align(Alignment.CenterEnd).width(edge).fillMaxHeight(), Cursor.E_RESIZE_CURSOR, 1, 0)
    strip(Modifier.align(Alignment.CenterStart).width(edge).fillMaxHeight(), Cursor.W_RESIZE_CURSOR, -1, 0)
    strip(Modifier.align(Alignment.BottomCenter).height(edge).fillMaxWidth(), Cursor.S_RESIZE_CURSOR, 0, 1)
    strip(Modifier.align(Alignment.TopCenter).height(edge / 2).fillMaxWidth(), Cursor.N_RESIZE_CURSOR, 0, -1)
    strip(Modifier.align(Alignment.BottomEnd).size(12.dp), Cursor.SE_RESIZE_CURSOR, 1, 1)
    strip(Modifier.align(Alignment.BottomStart).size(12.dp), Cursor.SW_RESIZE_CURSOR, -1, 1)
}

// a reminder in the corner of the screen in Luminescent's style: themed, rounded, with a button to act on it
@Composable
fun CornerPopupCard(popup: CornerPopup, onDismiss: () -> Unit) {
    LaunchedEffect(popup) {
        delay(45_000)
        onDismiss()
    }
    val accent = popup.color?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxSize(),
    ) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(accent))
            Column(Modifier.padding(14.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Atlas", style = MaterialTheme.typography.labelSmall, color = accent, modifier = Modifier.weight(1f))
                    Icon(
                        Icons.Outlined.Close, contentDescription = "Dismiss",
                        modifier = Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).atlasClickable(onClick = onDismiss, scaleOnPress = false),
                    )
                }
                Text(popup.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(popup.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val action = popup.action
                    val onAction = popup.onAction
                    if (action != null && onAction != null) {
                        com.forsakenblank.atlas.ui.common.Button(onClick = {
                            onAction()
                            onDismiss()
                        }) { Text(action) }
                    }
                    com.forsakenblank.atlas.ui.common.TextButton(onClick = onDismiss) { Text("Later") }
                }
            }
        }
    }
}
