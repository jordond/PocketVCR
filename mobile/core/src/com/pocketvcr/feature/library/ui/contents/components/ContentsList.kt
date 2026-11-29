package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.zIndex
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.contents.TapeContentsAction
import com.pocketvcr.ui.contents.ContentsEntry
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.seconds

// The rows stay as dropped while the stored order catches up.
private val Settling = 1.seconds

@Composable
internal fun ColumnScope.ContentsRows(
  rows: List<ContentsEntry>,
  videos: Int,
  pictures: Map<PartId, ImageBitmap>,
  zone: TimeZone,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  val reduced = LocalReducedMotion.current
  val reordering = remember { ContentsReordering() }
  val shown = reordering.held ?: rows
  val current by rememberUpdatedState(rows)
  val places by rememberUpdatedState(videos)
  val report by rememberUpdatedState(dispatcher)

  LaunchedEffect(rows) {
    if (reordering.held?.map { it.id } == rows.map { it.id }) reordering.settled()
  }
  LaunchedEffect(reordering.held, reordering.lifted) {
    if (reordering.held != null && reordering.lifted == null) {
      delay(Settling)
      reordering.settled()
    }
  }

  shown.forEachIndexed { index, entry ->
    key(entry.id) {
      if (index > 0) Separator(thickness = Theme.borders.thin)
      val lifted = reordering.lifted == entry.id
      val handle =
        Modifier.pointerInput(entry.id) {
          detectDragGestures(
            onDragStart = { reordering.lift(entry.id, current, places) },
            onDragEnd = { reordering.drop()?.let { report(TapeContentsAction.Move(entry.id, it)) } },
            onDragCancel = reordering::cancel,
            onDrag = { change, amount ->
              change.consume()
              reordering.drag(amount.y)
            },
          )
        }
      ContentsRow(
        entry = entry,
        index = index,
        videos = videos,
        picture = pictures[entry.id],
        zone = zone,
        dispatcher = dispatcher,
        modifier =
          Modifier
            .onSizeChanged { reordering.measured(entry.id, it.height) }
            .zIndex(if (lifted) 1f else 0f)
            .slidesWhenMoved(held = lifted, reduced = reduced)
            .graphicsLayer { if (lifted) translationY = reordering.pull },
        lifted = lifted,
        handle = handle,
      )
    }
  }
}

@Composable
private fun Modifier.slidesWhenMoved(
  held: Boolean,
  reduced: Boolean,
): Modifier {
  val offset = remember { Animatable(0f) }
  val top = remember { floatArrayOf(Float.NaN) }
  val scope = rememberCoroutineScope()
  return onPlaced { placed ->
    val now = placed.positionInParent().y
    val before = top[0]
    top[0] = now
    if (!before.isNaN() && before != now && !held && !reduced) {
      scope.launch {
        offset.snapTo(offset.value + before - now)
        offset.animateTo(0f, tween(Motion.Base, easing = Motion.EaseOut))
      }
    }
  }.graphicsLayer { translationY = offset.value }
}
