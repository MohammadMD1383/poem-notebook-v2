package ir.mmd.androidDev.poemNotebook.ui.utils

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Long press to pick up a list item, drag to move it. Works with item keys rather than indexes, so the
 * list can hold other items (headers, cards) too: [canMove] says which keys may trade places.
 */
class DragDropState(
    private val listState: LazyListState,
    private val scope: CoroutineScope,
    private val canPick: (Any) -> Boolean,
    private val canMove: (from: Any, to: Any) -> Boolean,
    private val onMove: (from: Any, to: Any) -> Unit,
    private val onDrop: (key: Any, moved: Boolean) -> Unit
) {
    var draggedKey by mutableStateOf<Any?>(null)
        private set
    private var startOffset = 0
    private var dragged by mutableFloatStateOf(0f)
    private var fingerY = 0f
    private var moved = false
    private var autoScroll: Job? = null

    private fun visible(key: Any): LazyListItemInfo? =
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    fun offsetFor(key: Any): Float {
        if (key != draggedKey) return 0f
        return startOffset + dragged - (visible(key)?.offset ?: return 0f)
    }

    fun start(y: Float): Boolean {
        // Item offsets start below the content padding, pointer positions at the edge of the list
        val inList = y + listState.layoutInfo.viewportStartOffset
        val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { inList.toInt() in it.offset..(it.offset + it.size) }
        if (item == null || !canPick(item.key)) return false
        draggedKey = item.key
        startOffset = item.offset
        dragged = 0f
        fingerY = inList
        moved = false
        autoScroll = scope.launch {
            while (true) {
                scrollAtEdges()
                delay(16)
            }
        }
        return true
    }

    fun drag(deltaY: Float) {
        if (draggedKey == null) return
        dragged += deltaY
        fingerY += deltaY
        swapIfNeeded()
    }

    fun end() {
        autoScroll?.cancel()
        val key = draggedKey ?: return
        draggedKey = null
        dragged = 0f
        onDrop(key, moved)
    }

    private fun swapIfNeeded() {
        val key = draggedKey ?: return
        val item = visible(key) ?: return
        val center = startOffset + dragged + item.size / 2f
        val target = listState.layoutInfo.visibleItemsInfo.firstOrNull {
            it.key != key && center > it.offset && center < it.offset + it.size
        } ?: return
        if (!canMove(key, target.key)) return
        val index = listState.firstVisibleItemIndex
        val offset = listState.firstVisibleItemScrollOffset
        onMove(key, target.key)
        moved = true
        // Without this the list would follow the first visible item when that is the one being moved
        listState.requestScrollToItem(index, offset)
    }

    private suspend fun scrollAtEdges() {
        val info = listState.layoutInfo
        val zone = 160f
        val fromTop = fingerY - info.viewportStartOffset
        val fromBottom = info.viewportEndOffset - fingerY
        val speed = when {
            fromTop < zone -> -(1 - fromTop.coerceAtLeast(0f) / zone) * 24f
            fromBottom < zone -> (1 - fromBottom.coerceAtLeast(0f) / zone) * 24f
            else -> return
        }
        if (listState.scrollBy(speed) != 0f) swapIfNeeded()
    }
}

@Composable
fun rememberDragDropState(
    listState: LazyListState,
    canPick: (Any) -> Boolean,
    canMove: (from: Any, to: Any) -> Boolean,
    onMove: (from: Any, to: Any) -> Unit,
    onDrop: (key: Any, moved: Boolean) -> Unit
): DragDropState {
    val scope = rememberCoroutineScope()
    val pick by rememberUpdatedState(canPick)
    val allow by rememberUpdatedState(canMove)
    val move by rememberUpdatedState(onMove)
    val drop by rememberUpdatedState(onDrop)
    return remember(listState, scope) {
        DragDropState(listState, scope, { pick(it) }, { a, b -> allow(a, b) }, { a, b -> move(a, b) }, { k, m -> drop(k, m) })
    }
}

@Composable
fun Modifier.dragToReorder(state: DragDropState): Modifier {
    val haptics = LocalHapticFeedback.current
    return pointerInput(state) {
        detectDragGesturesAfterLongPress(
            onDragStart = { if (state.start(it.y)) haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
            onDrag = { change, amount ->
                change.consume()
                state.drag(amount.y)
            },
            onDragEnd = { state.end() },
            onDragCancel = { state.end() }
        )
    }
}
