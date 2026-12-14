package com.forsakenblank.atlas.ui.common

import androidx.compose.ui.Alignment

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.layout.heightIn

import androidx.compose.foundation.layout.fillMaxWidth

import androidx.compose.foundation.layout.Row

import androidx.compose.ui.input.key.type

import androidx.compose.ui.input.key.key

import androidx.compose.ui.input.key.onPreviewKeyEvent

import androidx.compose.ui.focus.focusRequester

import androidx.compose.foundation.focusable

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.forsakenblank.atlas.platform.resizeCursor
import androidx.compose.ui.input.pointer.pointerHoverIcon

// a column whose rows are dragged by a handle to a new place. the new order is handed over when the drag ends.
// rows are spaced `gap` apart, the space counts when working out where a row lands
@Composable
fun <T> ReorderableColumn(
    items: List<T>,
    key: (T) -> Any,
    onMove: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    gap: Dp = 8.dp,
    row: @Composable (item: T, handle: Modifier, dragging: Boolean) -> Unit,
) {
    val order = remember(items.map(key)) { items.toMutableStateList() }
    val heights = remember { mutableStateMapOf<Any, Int>() }
    var dragging by remember { mutableStateOf<Any?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val latestMove by rememberUpdatedState(onMove)
    val gapPx = with(androidx.compose.ui.platform.LocalDensity.current) { gap.toPx() }

    fun drag(by: Float) {
        val index = order.indexOfFirst { key(it) == dragging }
        if (index < 0) return
        offset += by
        // past half of the next row, the two swap places
        val next = order.getOrNull(index + 1)
        val before = order.getOrNull(index - 1)
        if (next != null && offset > (heights[key(next)] ?: 0) / 2f) {
            val moved = (heights[key(next)] ?: 0) + gapPx
            order.add(index + 1, order.removeAt(index))
            offset -= moved
        } else if (before != null && offset < -(heights[key(before)] ?: 0) / 2f) {
            val moved = (heights[key(before)] ?: 0) + gapPx
            order.add(index - 1, order.removeAt(index))
            offset += moved
        }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
        order.forEach { item ->
            val k = key(item)
            val isDragging = dragging == k
            val handle = Modifier
                .pointerHoverIcon(resizeCursor(horizontal = false))
                .pointerInput(k) {
                    detectDragGestures(
                        onDragStart = {
                            dragging = k
                            offset = 0f
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            drag(amount.y)
                        },
                        onDragEnd = {
                            dragging = null
                            offset = 0f
                            latestMove(order.toList())
                        },
                        onDragCancel = {
                            dragging = null
                            offset = 0f
                        },
                    )
                }
            Box(
                Modifier
                    .onSizeChanged { heights[k] = it.height }
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer { translationY = if (isDragging) offset else 0f }
                    .then(if (isDragging) Modifier.shadow(8.dp, androidx.compose.material3.MaterialTheme.shapes.medium) else Modifier),
            ) {
                row(item, handle, isDragging)
            }
        }
    }
}

// the grip a row is dragged by
@Composable
fun DragHandle(handle: Modifier) {
    Icon(Icons.Outlined.DragIndicator, contentDescription = "Drag to move", modifier = handle)
}

// drag rows into a new order, saved when Done is pressed
@Composable
fun <T> ReorderDialog(title: String, items: List<T>, key: (T) -> Any, label: (T) -> String, onDismiss: () -> Unit, onSave: (List<T>) -> Unit) {
    var order by remember(items.map(key)) { mutableStateOf(items) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { androidx.compose.material3.Text(title) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                ReorderableColumn(order, key = key, onMove = { order = it }, gap = 6.dp) { item, handle, _ ->
                    androidx.compose.material3.Surface(
                        color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = androidx.compose.material3.MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            DragHandle(handle)
                            androidx.compose.material3.Text(label(item), modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(order) }) { androidx.compose.material3.Text("Done") } },
        dismissButton = { TextButton(onClick = onDismiss) { androidx.compose.material3.Text("Cancel") } },
    )
}

// the Delete key takes away whatever is selected. the box takes focus while something is selected
@Composable
fun Modifier.deleteKey(active: Boolean, onDelete: () -> Unit): Modifier {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(active) { if (active) runCatching { focus.requestFocus() } }
    return this
        .focusRequester(focus)
        .focusable()
        .onPreviewKeyEvent { e ->
            if (active && e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                e.key == androidx.compose.ui.input.key.Key.Delete
            ) {
                onDelete()
                true
            } else {
                false
            }
        }
}
