package com.forsakenblank.atlas.ui.calendar

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import com.forsakenblank.atlas.ui.common.isPc
import java.time.LocalDate

// the week view's days and what is being dragged between them
class DayDrop {
    internal val days = mutableStateMapOf<LocalDate, Rect>()
    var dragging by mutableStateOf<String?>(null)
        internal set
    internal var moved by mutableStateOf(0f)
    internal var start by mutableStateOf(Offset.Zero)

    // the day whose stretch of the list the pointer is over
    val target: LocalDate?
        get() {
            if (dragging == null) return null
            val y = start.y + moved
            return days.entries.filter { it.value.top <= y }.maxByOrNull { it.value.top }?.key
        }
}

// marks where a day starts in the list, so a drop below it lands on that day
fun Modifier.dayArea(drop: DayDrop?, day: LocalDate): Modifier =
    if (drop == null) this else onGloballyPositioned { drop.days[day] = it.boundsInWindow() }

// a row that can be dragged to another day. on the pc a plain drag, on the phone hold first so scrolling still works
@Composable
fun Modifier.dragToDay(drop: DayDrop?, key: String, onDrop: (LocalDate) -> Unit): Modifier {
    if (drop == null) return this
    val pc = isPc()
    val origin = androidx.compose.runtime.remember { arrayOf(Offset.Zero) }
    val handlers: suspend androidx.compose.ui.input.pointer.PointerInputScope.() -> Unit = {
        val onStart = { at: Offset ->
            drop.dragging = key
            drop.moved = 0f
            drop.start = origin[0] + at
        }
        val onEnd = {
            val day = drop.target
            drop.dragging = null
            drop.moved = 0f
            if (day != null) onDrop(day)
        }
        val onCancel = {
            drop.dragging = null
            drop.moved = 0f
        }
        if (pc) {
            detectDragGestures(onDragStart = onStart, onDragEnd = onEnd, onDragCancel = onCancel) { change, amount ->
                change.consume()
                drop.moved += amount.y
            }
        } else {
            detectDragGesturesAfterLongPress(onDragStart = onStart, onDragEnd = onEnd, onDragCancel = onCancel) { change, amount ->
                change.consume()
                drop.moved += amount.y
            }
        }
    }
    val dragging = drop.dragging == key
    return this
        .onGloballyPositioned { origin[0] = it.boundsInWindow().topLeft }
        .zIndex(if (dragging) 2f else 0f)
        .graphicsLayer {
            translationY = if (dragging) drop.moved else 0f
            alpha = if (dragging) 0.85f else 1f
        }
        .pointerInput(key) { handlers() }
}
