package com.aura.player.ui.common

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex

/**
 * Drag-and-drop reordering for a LazyColumn. The screen keeps a local copy of the list that [onMove]
 * reorders live while dragging; [onDrop] then saves the final move (start index -> end index) once.
 * Items must use stable keys.
 */
@Stable
class DragReorderState(
    private val listState: LazyListState,
    private val onMove: (from: Int, to: Int) -> Unit,
    private val onDrop: (start: Int, end: Int) -> Unit,
) {
    var draggingIndex by mutableStateOf<Int?>(null)
        private set
    var offsetY by mutableFloatStateOf(0f)
        private set
    private var startIndex = -1

    fun start(index: Int) {
        draggingIndex = index
        startIndex = index
        offsetY = 0f
    }

    fun drag(dy: Float) {
        val current = draggingIndex ?: return
        offsetY += dy
        val items = listState.layoutInfo.visibleItemsInfo
        val me = items.firstOrNull { it.index == current } ?: return
        val center = me.offset + me.size / 2f + offsetY
        val target = items.firstOrNull { it.index != current && center >= it.offset && center <= it.offset + it.size } ?: return
        onMove(current, target.index)
        // Keep the dragged row under the finger after it jumps into the new slot.
        offsetY += (me.offset - target.offset).toFloat()
        draggingIndex = target.index
    }

    fun end() {
        val d = draggingIndex
        if (d != null && startIndex >= 0 && d != startIndex) onDrop(startIndex, d)
        draggingIndex = null
        offsetY = 0f
        startIndex = -1
    }

    /** Visual lift for the row being dragged. */
    fun rowModifier(index: Int): Modifier =
        if (draggingIndex == index) Modifier.zIndex(1f).graphicsLayer { translationY = offsetY } else Modifier

    /** Attach to the drag handle of a row. */
    fun handleModifier(index: Int): Modifier = Modifier.pointerInput(Unit) {
        detectDragGestures(
            onDragStart = { start(index) },
            onDrag = { change, amount -> change.consume(); drag(amount.y) },
            onDragEnd = { end() },
            onDragCancel = { end() },
        )
    }
}

@Composable
fun rememberDragReorder(
    listState: LazyListState,
    onMove: (Int, Int) -> Unit,
    onDrop: (Int, Int) -> Unit,
): DragReorderState {
    val move by rememberUpdatedState(onMove)
    val drop by rememberUpdatedState(onDrop)
    return remember(listState) { DragReorderState(listState, { f, t -> move(f, t) }, { s, e -> drop(s, e) }) }
}
