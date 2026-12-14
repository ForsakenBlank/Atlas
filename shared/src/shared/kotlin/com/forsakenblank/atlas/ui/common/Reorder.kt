package com.forsakenblank.atlas.ui.common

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
