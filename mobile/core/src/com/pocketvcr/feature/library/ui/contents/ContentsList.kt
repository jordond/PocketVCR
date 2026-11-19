package com.pocketvcr.feature.library.ui.contents

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.zIndex
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.ui.components.contents.ContentsEntry
import com.pocketvcr.ui.components.contents.moved
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds

/** How long the rows stay as they were dropped while the stored order catches up. */
private val Settling = 1.seconds

/**
 * A row that is held and dragged by its handle. Rows pass each other as it goes, with
 * their numbers and tape times worked out again, and the new place is only reported on drop.
 */
@Stable
internal class Reordering {
  /** The rows as they are shown while one is held, and until the stored order has caught up with a drop. */
  var held by mutableStateOf<List<ContentsEntry>?>(null)
    private set

  var lifted by mutableStateOf<PartId?>(null)
    private set

  /** How far the lifted row is from the place it holds in the list, in pixels. */
  var pull by mutableFloatStateOf(0f)
    private set

  private val heights = mutableMapOf<PartId, Int>()
  private var places = 0
  private var from = -1

  fun measured(
    id: PartId,
    height: Int,
  ) {
    heights[id] = height
  }

  /** [places] is how many of the rows are on the tape's order, and so can be passed. */
  fun lift(
    id: PartId,
    rows: List<ContentsEntry>,
    places: Int,
  ) {
    val shown = held ?: rows
    this.places = places
    from = shown.indexOfFirst { it.id == id }
    held = shown
    lifted = id
    pull = 0f
  }

  fun drag(by: Float) {
    val id = lifted ?: return
    var order = held ?: return
    pull += by
    var at = order.indexOfFirst { it.id == id }
    while (true) {
      val next = at + if (pull > 0f) 1 else -1
      val over = next.takeIf { it in 0 until minOf(places, order.size) }?.let { heights[order[it].id] } ?: break
      if (abs(pull) <= over / 2f) break
      order = order.moved(at, next)
      pull -= if (next > at) over else -over
      at = next
    }
    held = order
  }

  /** The place the row was dropped at, or null when it did not leave its own. */
  fun drop(): Int? {
    val id = lifted ?: return null
    val to = held?.indexOfFirst { it.id == id } ?: return null
    lifted = null
    pull = 0f
    return to.takeIf { it != from }
  }

  fun cancel() {
    lifted = null
    pull = 0f
    held = null
  }

  fun settled() {
    if (lifted == null) held = null
  }
}

/** The rows of a tape in the card, with a handle on each video that plays. */
@Composable
internal fun ColumnScope.ContentsRows(
  rows: List<ContentsEntry>,
  videos: Int,
  pictures: Map<PartId, ImageBitmap>,
  zone: TimeZone,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  val reduced = LocalReducedMotion.current
  val reordering = remember { Reordering() }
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

/** Moves a row over [Motion.Base] to the place it has been put in, from the one it was in. */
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

/** A column of [ContentsRows] on its own, for a preview or a gallery. */
@Composable
internal fun ContentsRowsColumn(
  rows: List<ContentsEntry>,
  videos: Int,
  pictures: Map<PartId, ImageBitmap>,
  zone: TimeZone,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier) { ContentsRows(rows, videos, pictures, zone, dispatcher) }
}
