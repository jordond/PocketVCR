package com.pocketvcr.feature.library.ui.grid.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.library.DeviceVideoId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Sets where the grid's content starts and ends inside it, in pixels: its content padding, which the top
 * bar and the selection bar sit over.
 */
internal data class SweepBounds(
  val start: Float,
  val top: Float,
  val bottom: Float,
  val edge: Float,
  val step: Float,
)

/**
 * Picks the video under a held finger, then each video the finger slides onto, in that order. Once the hold
 * lands, the gesture is the sweep's alone: the cell under it gets no tap and the grid does not scroll. Near
 * the top or bottom of the content the grid scrolls on its own, once the finger has moved, so a sweep can
 * run past what is on screen.
 *
 * Only items whose content type is [cellType] count, and their key is the video's id. A hold anywhere else
 * is left to the grid.
 */
internal fun Modifier.sweepPicks(
  grid: LazyGridState,
  scope: CoroutineScope,
  cellType: Any,
  bounds: SweepBounds,
  onSweep: (DeviceVideoId) -> Unit,
): Modifier =
  pointerInput(grid, cellType, bounds) {
    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false)
      val held = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
      val first = grid.videoAt(held.position, cellType, bounds) ?: return@awaitEachGesture
      held.consume()
      onSweep(first)
      var last: DeviceVideoId = first
      var finger = held.position
      var scroller: Job? = null
      try {
        while (true) {
          val event = awaitPointerEvent(PointerEventPass.Initial)
          val change = event.changes.firstOrNull { it.id == held.id } ?: break
          change.consume()
          if (!change.pressed) break
          if (change.position == finger) continue
          finger = change.position
          grid.videoAt(finger, cellType, bounds)?.takeIf { it != last }?.let {
            last = it
            onSweep(it)
          }
          if (scroller == null) {
            scroller =
              scope.launch {
                var previous = withFrameNanos { it }
                while (isActive) {
                  val now = withFrameNanos { it }
                  val speed = edgeSpeed(finger.y, size.height.toFloat(), bounds)
                  if (speed != 0f) {
                    grid.scrollBy(speed * (now - previous) / FrameNanos)
                    grid.videoAt(finger, cellType, bounds)?.takeIf { it != last }?.let {
                      last = it
                      onSweep(it)
                    }
                  }
                  previous = now
                }
              }
          }
        }
      } finally {
        scroller?.cancel()
      }
    }
  }

// Item offsets leave out the content padding, which the grid adds when it places them.
private fun LazyGridState.videoAt(
  point: Offset,
  cellType: Any,
  bounds: SweepBounds,
): DeviceVideoId? {
  val inside = point - Offset(bounds.start, bounds.top)
  val item =
    layoutInfo.visibleItemsInfo.firstOrNull {
      it.contentType == cellType && inside.isIn(it.offset, it.size)
    } ?: return null
  return (item.key as? String)?.let(::DeviceVideoId)
}

private fun Offset.isIn(
  at: IntOffset,
  size: IntSize,
): Boolean = x >= at.x && x < at.x + size.width && y >= at.y && y < at.y + size.height

// Up to the bounds' step a frame, faster the closer the finger is to the content's top or bottom.
private fun edgeSpeed(
  y: Float,
  height: Float,
  bounds: SweepBounds,
): Float {
  val top = bounds.top + bounds.edge
  val bottom = height - bounds.bottom - bounds.edge
  return when {
    y < top -> -bounds.step * ((top - y) / bounds.edge).coerceAtMost(1f)
    y > bottom -> bounds.step * ((y - bottom) / bounds.edge).coerceAtMost(1f)
    else -> 0f
  }
}

private const val FrameNanos = 16_666_667f
