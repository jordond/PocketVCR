package com.pocketvcr.feature.deck.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import com.pocketvcr.ui.theme.Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Carries one part of the player from where it was to where a new layout puts it. The part
 * is laid out in its new place at once, and is drawn on its way there: from the bounds it had, at
 * the size it had, to its own. It is done while drawing because the part is a node that moves
 * between layouts, and `animateBounds` reads the place of a node that has just left its parent.
 *
 * It travels only when [layout] has changed since it was last placed, so scrolling and the
 * takeover, which move it within one layout, are left alone.
 */
@Stable
internal class PartTravel(
  private val layout: () -> Any?,
  private val still: () -> Boolean,
  private val scope: CoroutineScope,
) {
  private var placedIn: Any? = null
  private var bounds: Rect? = null
  private var journey: Job? = null
  private var from by mutableStateOf<Rect?>(null)
  private var to by mutableStateOf(Rect.Zero)
  private var progress by mutableFloatStateOf(1f)

  fun placed(now: Rect) {
    val before = bounds
    val arrivedFrom = placedIn
    val current = layout()
    bounds = now
    placedIn = current
    to = now
    if (arrivedFrom == null || arrivedFrom == current || before == null || before == now || still()) return
    from = before
    progress = 0f
    journey?.cancel()
    journey =
      scope.launch {
        animate(0f, 1f, animationSpec = tween(Motion.Slow, easing = Motion.EaseOut)) { value, _ -> progress = value }
        from = null
      }
  }

  /**
   * Draws the part as far from its place, and at the share of its size, that it is at now. The
   * share is of its width alone, so a part whose shape changes with the layout, as the deck's does,
   * is never drawn stretched.
   */
  fun GraphicsLayerScope.onTheWay() {
    val start = from ?: return
    val end = to
    if (end.width <= 0f) return
    val left = 1f - progress
    val scale = 1f + (start.width / end.width - 1f) * left
    transformOrigin = TransformOrigin(0f, 0f)
    translationX = (start.left - end.left) * left
    translationY = (start.top - end.top) * left
    scaleX = scale
    scaleY = scale
  }
}

internal fun Modifier.travels(travel: PartTravel): Modifier =
  onPlaced { travel.placed(Rect(it.positionInRoot(), it.size.toSize())) }
    .graphicsLayer { with(travel) { onTheWay() } }
