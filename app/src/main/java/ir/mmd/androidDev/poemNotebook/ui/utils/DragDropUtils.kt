package ir.mmd.androidDev.poemNotebook.ui.utils

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun rememberDragDropState(
	lazyListState: LazyListState,
	onMove: (Int, Int) -> Unit
): DragDropState {
	val coroutineScope = rememberCoroutineScope()
	return remember(lazyListState, coroutineScope) {
		DragDropState(lazyListState = lazyListState, coroutineScope = coroutineScope, onMove = onMove)
	}
}

class DragDropState(
	val lazyListState: LazyListState,
	private val coroutineScope: CoroutineScope,
	private val onMove: (Int, Int) -> Unit
) {
	var draggedIndex by mutableStateOf<Int?>(null)
	var dragStartItemOffset by mutableStateOf(0)
	var draggedSize by mutableStateOf(0)
	var accumulatedDragY by mutableStateOf(0f)
	var fingerY by mutableStateOf(0f)
	private var autoScrollJob: Job? = null

	fun dragOffsetFor(index: Int): Float {
		if (index != draggedIndex) return 0f
		val draggedInfo = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
		val desiredViewportTop = dragStartItemOffset + accumulatedDragY
		return if (draggedInfo != null) {
			desiredViewportTop - draggedInfo.offset
		} else {
			accumulatedDragY
		}
	}

	fun onDragStart(offset: Offset) {
		val visibleItems = lazyListState.layoutInfo.visibleItemsInfo
		val item = visibleItems.firstOrNull {
			val itemStart = it.offset
			val itemEnd = it.offset + it.size
			offset.y.toInt() in itemStart..itemEnd
		}
		if (item != null) {
			draggedIndex = item.index
			dragStartItemOffset = item.offset
			draggedSize = item.size
			accumulatedDragY = 0f
			fingerY = offset.y
			startAutoScrollJob()
		}
	}

	fun onDrag(dragAmount: Offset) {
		accumulatedDragY += dragAmount.y
		fingerY += dragAmount.y
		checkSwaps()
	}

	private fun checkSwaps() {
		val draggedIndex = draggedIndex ?: return
		val draggedInfo = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == draggedIndex } ?: return
		val desiredViewportTop = dragStartItemOffset + accumulatedDragY
		val draggedCenter = desiredViewportTop + draggedInfo.size / 2

		val visibleItems = lazyListState.layoutInfo.visibleItemsInfo
		val targetItem = visibleItems.firstOrNull { item ->
			if (item.index == draggedIndex) return@firstOrNull false
			draggedCenter in item.offset.toFloat()..(item.offset + item.size).toFloat()
		}

		if (targetItem != null) {
			val from = draggedIndex
			val to = targetItem.index
			val scrollIndex = lazyListState.firstVisibleItemIndex
			val scrollOffset = lazyListState.firstVisibleItemScrollOffset
			onMove(from, to)
			this.draggedIndex = to
			lazyListState.requestScrollToItem(scrollIndex, scrollOffset)
		}
	}

	private fun startAutoScrollJob() {
		autoScrollJob?.cancel()
		autoScrollJob = coroutineScope.launch {
			while (draggedIndex != null) {
				val layoutInfo = lazyListState.layoutInfo
				val viewportStart = layoutInfo.viewportStartOffset
				val viewportEnd = layoutInfo.viewportEndOffset
				val threshold = 60f // pixels from edge

				var scrollAmount = 0f
				if (fingerY - viewportStart < threshold && lazyListState.canScrollBackward) {
					val distance = (fingerY - viewportStart).coerceAtLeast(0f)
					val factor = 1f - (distance / threshold)
					scrollAmount = -25f * factor
				} else if (viewportEnd - fingerY < threshold && lazyListState.canScrollForward) {
					val distance = (viewportEnd - fingerY).coerceAtLeast(0f)
					val factor = 1f - (distance / threshold)
					scrollAmount = 25f * factor
				}

				if (scrollAmount != 0f) {
					lazyListState.scrollBy(scrollAmount)
					checkSwaps()
				}
				delay(16)
			}
		}
	}

	fun onDragEnd() {
		autoScrollJob?.cancel()
		autoScrollJob = null
		draggedIndex = null
		accumulatedDragY = 0f
		fingerY = 0f
		dragStartItemOffset = 0
		draggedSize = 0
	}
}
