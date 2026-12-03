package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.toSize
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.ContentsSample
import com.pocketvcr.feature.library.ui.contents.TapeContentsAction
import com.pocketvcr.feature.library.ui.contentsState
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_action_earlier_description
import com.pocketvcr.resources.contents_action_later_description
import com.pocketvcr.resources.contents_action_take_off
import com.pocketvcr.resources.contents_action_trim
import com.pocketvcr.resources.contents_joined
import com.pocketvcr.resources.contents_order_mark
import com.pocketvcr.resources.contents_progress
import com.pocketvcr.resources.contents_strip
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.contents.RowKind
import com.pocketvcr.ui.contents.strip.StripBlock
import com.pocketvcr.ui.contents.strip.StripRuler
import com.pocketvcr.ui.contents.strip.StripSlot
import com.pocketvcr.ui.contents.strip.TapeStripState
import com.pocketvcr.ui.contents.strip.drawPickedRing
import com.pocketvcr.ui.contents.strip.extent
import com.pocketvcr.ui.contents.strip.rememberStripLayout
import com.pocketvcr.ui.contents.strip.rememberTapeStripState
import com.pocketvcr.ui.contents.strip.tapePath
import com.pocketvcr.ui.contents.strip.word
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

// The blocks stay as dropped while the stored order catches up.
private val Settling = 1.seconds

// The share of the edge zone's width the strip scrolls by in one frame, when a held block is at its far side.
private const val EdgeScrollShare = 0.25f

/**
 * Shows the tape as a strip that slides under a head fixed at its middle: a ruler and one block for each video, as
 * wide as it is long. Sliding the strip moves the playhead, which [state] holds. A tap picks a block. A hold lifts it,
 * and [drag] carries it for the screen to draw over everything and drop.
 */
@Composable
internal fun TapeStrip(
  rows: List<ContentsEntry>,
  videos: Int,
  pictures: Map<PartId, ImageBitmap>,
  picked: PartId?,
  state: TapeStripState,
  drag: StripDrag,
  zone: TimeZone,
  onPick: (PartId) -> Unit,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  val scroll = state.scroll
  val scope = rememberCoroutineScope()
  val reduced = LocalReducedMotion.current
  val reordering = drag.reordering
  val shown = reordering.held ?: rows
  val current by rememberUpdatedState(rows)
  val places by rememberUpdatedState(videos)
  val report by rememberUpdatedState(dispatcher)
  val density = LocalDensity.current
  val gap = Theme.spacing.xxs
  val description = stringResource(Res.string.contents_strip)

  LaunchedEffect(rows) {
    if (reordering.held?.map { it.id } == rows.map { it.id }) reordering.settled()
  }
  LaunchedEffect(reordering.held, reordering.lifted) {
    if (reordering.held != null && reordering.lifted == null) {
      delay(Settling)
      reordering.settled()
    }
  }

  BoxWithConstraints(
    modifier.fillMaxWidth().onGloballyPositioned { drag.viewport = it }.semantics { contentDescription = description },
  ) {
    val layout = rememberStripLayout(shown, maxWidth)
    val total = shown.filter { it.plays }.fold(Duration.ZERO) { sum, entry -> sum + entry.length }
    val extent = with(density) { layout.places.extent.toDp() }
    val wide = with(density) { maxWidth.toPx() }
    val half = maxWidth / 2
    val seek: (Duration) -> Unit = { time -> scope.launch { state.seek(time, animate = !reduced) } }

    // A new layout keeps the time under the head. While a block is held the blocks move and the tape stays put.
    LaunchedEffect(layout, wide) {
      val before = state.places
      val time = state.playhead
      state.places = layout.places
      state.viewport = wide
      if (before.isNotEmpty() && reordering.lifted == null && reordering.held == null) state.seek(time, animate = false)
    }

    EdgeScroll(drag, scroll)

    Column(
      // The head is at the middle, so the tape's start and its end can both reach it.
      modifier = Modifier.horizontalScroll(scroll).padding(horizontal = half).width(extent),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
      StripRuler(layout, total, seek)
      Box(Modifier.tapePath(reach = half)) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
          shown.forEachIndexed { index, entry ->
            key(entry.id) {
              val width = with(density) { layout.places[index].width.toDp() }
              Block(
                entry = entry,
                index = index,
                videos = videos,
                picture = pictures[entry.id],
                width = width,
                picked = picked == entry.id,
                dimmed = picked != null && picked != entry.id,
                lifted = reordering.lifted == entry.id,
                zone = zone,
                onPick = onPick,
                dispatcher = dispatcher,
                modifier =
                  Modifier
                    .onPlaced { reordering.measured(entry.id, it.size.width + with(density) { gap.roundToPx() }) }
                    .slidesWhenMoved(held = reordering.lifted == entry.id)
                    .then(
                      if (entry.canMove(videos)) {
                        Modifier.liftsOnHold(
                          entry = entry,
                          drag = drag,
                          onLift = { reordering.lift(entry.id, current, places) },
                          onLetGo = { over ->
                            if (over) {
                              reordering.cancel()
                              report(TapeContentsAction.TakeOff(entry.id))
                            } else {
                              reordering.drop()?.let { report(TapeContentsAction.Move(entry.id, it)) }
                            }
                          },
                        )
                      } else {
                        Modifier
                      },
                    ),
              )
            }
          }
        }
      }
    }
    if (total > Duration.ZERO) Head(Modifier.matchParentSize())
  }
}

/**
 * Scrolls the strip while a held block is near either end of it, and tells the reordering how far the blocks moved
 * under the block.
 */
@Composable
private fun EdgeScroll(
  drag: StripDrag,
  scroll: ScrollState,
) {
  val edge = with(LocalDensity.current) { Theme.sizes.touchTarget.toPx() }
  LaunchedEffect(drag.lifted != null) {
    if (drag.lifted == null) return@LaunchedEffect
    while (true) {
      withFrameNanos { }
      val viewport = drag.viewport?.takeIf { it.isAttached } ?: continue
      val left = viewport.positionInWindow().x
      val right = left + viewport.size.width
      val at = drag.pointer.x
      val push =
        when {
          at < left + edge -> (at - left - edge).coerceAtLeast(-edge)
          at > right - edge -> (at - right + edge).coerceAtMost(edge)
          else -> 0f
        }
      if (push != 0f) {
        val moved = scroll.scrollBy(push * EdgeScrollShare)
        if (moved != 0f) drag.reordering.drag(moved)
      }
    }
  }
}

@Composable
private fun Block(
  entry: ContentsEntry,
  index: Int,
  videos: Int,
  picture: ImageBitmap?,
  width: Dp,
  picked: Boolean,
  dimmed: Boolean,
  lifted: Boolean,
  zone: TimeZone,
  onPick: (PartId) -> Unit,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  val colors = Theme.colors
  val ring = Theme.sizes.pickedRing
  val line = Theme.borders.thin
  val label = entry.blockLabel(zone)
  val earlier = stringResource(Res.string.contents_action_earlier_description)
  val later = stringResource(Res.string.contents_action_later_description)
  val trim = stringResource(Res.string.contents_action_trim)
  val takeOff = stringResource(Res.string.contents_action_take_off)
  val actions =
    listOfNotNull(
      CustomAccessibilityAction(earlier) {
        dispatcher(TapeContentsAction.Move(entry.id, index - 1))
        true
      }.takeIf { entry.canMove(videos) && index > 0 },
      CustomAccessibilityAction(later) {
        dispatcher(TapeContentsAction.Move(entry.id, index + 1))
        true
      }.takeIf { entry.canMove(videos) && index < videos - 1 },
      CustomAccessibilityAction(trim) {
        dispatcher(TapeContentsAction.Trim(entry.id))
        true
      }.takeIf { entry.canTrim },
      CustomAccessibilityAction(takeOff) {
        dispatcher(TapeContentsAction.TakeOff(entry.id))
        true
      }.takeIf { videos > 1 && entry.kind != RowKind.Failed },
    )
  Box(
    modifier
      // The ring is drawn inside the block's own edge, so it covers nothing above the strip.
      .drawWithContent {
        drawContent()
        if (lifted) return@drawWithContent
        if (dimmed) drawRect(colors.scrim)
        if (picked) drawPickedRing(colors.highlight, colors.outline, ring.toPx(), line.toPx())
      }.clickable(role = Role.Button) { onPick(entry.id) }
      .semantics {
        contentDescription = label
        selected = picked
        customActions = actions
      },
  ) {
    if (lifted) {
      StripSlot(entry.number, width)
    } else {
      StripBlock(entry, picture, width)
    }
  }
}

@Composable
private fun ContentsEntry.blockLabel(zone: TimeZone): String {
  val what =
    when {
      number != null -> stringResource(Res.string.contents_order_mark, number)
      kind == RowKind.Preparing -> stringResource(Res.string.contents_progress)
      else -> stringResource(kind.word)
    }
  val dated = recordedAt?.let { stringResource(Res.string.contents_joined, what, it.toTapeDate(zone).date()) } ?: what
  return if (plays) stringResource(Res.string.contents_joined, dated, length.tapeLength()) else dated
}

/**
 * Lifts the block after a hold and reports where it was let go: true over the screen's drop target.
 */
@Composable
private fun Modifier.liftsOnHold(
  entry: ContentsEntry,
  drag: StripDrag,
  onLift: () -> Unit,
  onLetGo: (over: Boolean) -> Unit,
): Modifier {
  val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
  val held by rememberUpdatedState(entry)
  val lift by rememberUpdatedState(onLift)
  val letGo by rememberUpdatedState(onLetGo)
  return onGloballyPositioned { placed[0] = it }.pointerInput(entry.id) {
    detectDragGesturesAfterLongPress(
      onDragStart = { at ->
        val here = placed[0]?.takeIf { it.isAttached } ?: return@detectDragGesturesAfterLongPress
        drag.lift(held, origin = here.positionInWindow(), grab = at, size = here.size.toSize())
        lift()
      },
      onDragEnd = {
        val over = drag.over
        drag.letGo()
        letGo(over)
      },
      onDragCancel = {
        drag.letGo()
        drag.reordering.cancel()
      },
      onDrag = { change, amount ->
        change.consume()
        drag.move(amount)
        drag.reordering.drag(amount.x)
      },
    )
  }
}

@Composable
private fun Modifier.slidesWhenMoved(held: Boolean): Modifier {
  val reduced = LocalReducedMotion.current
  val offset = remember { Animatable(0f) }
  val left = remember { floatArrayOf(Float.NaN) }
  val scope = rememberCoroutineScope()
  return onPlaced { placed ->
    val now = placed.positionInParent().x
    val before = left[0]
    left[0] = now
    if (!before.isNaN() && before != now && !held && !reduced) {
      scope.launch {
        offset.snapTo(offset.value + before - now)
        offset.animateTo(0f, tween(Motion.Base, easing = Motion.EaseOut))
      }
    }
  }.graphicsLayer { translationX = offset.value }
}

/**
 * Draws the head at the middle of the strip: a tab above the ruler and a line down through the blocks. It takes no
 * touch, so the tape under it can still be slid and tapped.
 */
@Composable
private fun Head(modifier: Modifier = Modifier) {
  val colors = Theme.colors
  val tab = Theme.sizes.headTab
  val line = Theme.borders.bold
  val edge = Theme.borders.thin
  val corner = Theme.spacing.xxs
  Box(
    modifier.clearAndSetSemantics { }.drawBehind {
      val middle = size.width / 2
      val top = tab.height.toPx()
      drawRect(
        colors.outline,
        Offset(middle - line.toPx() / 2 - edge.toPx() / 2, top),
        Size(line.toPx() + edge.toPx(), size.height - top),
      )
      drawRect(colors.primary, Offset(middle - line.toPx() / 2, top), Size(line.toPx(), size.height - top))
      val left = middle - tab.width.toPx() / 2
      val round = CornerRadius(corner.toPx())
      drawRoundRect(colors.highlight, Offset(left, 0f), Size(tab.width.toPx(), top), round)
      drawRoundRect(
        colors.outline,
        Offset(left + edge.toPx() / 2, edge.toPx() / 2),
        Size(tab.width.toPx() - edge.toPx(), top - edge.toPx()),
        round,
        style = Stroke(edge.toPx()),
      )
    },
  )
}

// Every block state, a tape of twelve, and one with a video picked.
private class TapeStripProvider : PreviewParameterProvider<ContentsSample> {
  override val values =
    sequenceOf(
      ContentsSample.Several,
      ContentsSample.One,
      ContentsSample.Trimmed,
      ContentsSample.Preparing,
      ContentsSample.Uncopied,
      ContentsSample.Stopped,
      ContentsSample.Gone,
      ContentsSample.Failed,
      ContentsSample.AllGone,
      ContentsSample.Full,
    )
}

@Composable
private fun PreviewStrip(
  sample: ContentsSample,
  picked: Int? = null,
) {
  val state = contentsState(sample)
  TapeStrip(
    rows = state.rows,
    videos = state.videos,
    pictures = emptyMap(),
    picked = picked?.let { state.rows[it].id },
    state = rememberTapeStripState(),
    drag = remember { StripDrag() },
    zone = TimeZone.UTC,
    onPick = {},
    dispatcher = {},
    modifier = Modifier.padding(Theme.spacing.lg),
  )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TapeStripPreview(
  @PreviewParameter(TapeStripProvider::class) sample: ContentsSample,
) {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewStrip(sample) }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TapeStripPickedPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewStrip(ContentsSample.Several, picked = 1) }
}

@LargeTextPreview
@Composable
private fun TapeStripLargeTextPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewStrip(ContentsSample.Preparing, picked = 0) }
}
