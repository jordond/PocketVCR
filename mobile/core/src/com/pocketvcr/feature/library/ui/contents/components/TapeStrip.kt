package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.designsystem.kit.text.Text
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
import com.pocketvcr.ui.copy.clock
import com.pocketvcr.ui.copy.date
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.copy.toTapeDate
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

// The blocks stay as dropped while the stored order catches up.
private val Settling = 1.seconds

// The share of the edge zone's width the strip scrolls by in one frame, when a held block is at its far side.
private const val EdgeScrollShare = 0.25f

/**
 * Shows the tape as a strip: a ruler, one block for each video as wide as it is long, and the playhead. A tap picks
 * a block. A hold lifts it, and [drag] carries it for the screen to draw over everything and drop.
 */
@Composable
internal fun TapeStrip(
  rows: List<ContentsEntry>,
  videos: Int,
  pictures: Map<PartId, ImageBitmap>,
  picked: PartId?,
  playhead: Duration,
  drag: StripDrag,
  zone: TimeZone,
  onPick: (PartId) -> Unit,
  onPlayhead: (Duration) -> Unit,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
  scroll: ScrollState = rememberScrollState(),
) {
  val reordering = drag.reordering
  val shown = reordering.held ?: rows
  val current by rememberUpdatedState(rows)
  val places by rememberUpdatedState(videos)
  val report by rememberUpdatedState(dispatcher)
  val density = LocalDensity.current
  val scale = stripTextScale()
  val gap = Theme.spacing.xxs
  val sizes = Theme.sizes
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
    val layout =
      remember(shown, maxWidth, density, scale) {
        with(density) {
          val lengths = shown.filter { it.plays }.map { it.length }
          val fixed =
            shown
              .filter {
                !it.plays
              }.sumOf { (it.fixedWidth(sizes.stripBlockPreparing, sizes.stripBlockNarrow) * scale).toPx().toDouble() }
          val room =
            maxWidth.toPx() - sizes.playheadKnob.width.toPx() - fixed.toFloat() -
              gap.toPx() * (shown.size - 1).coerceAtLeast(0)
          val least = (sizes.stripBlockMin * scale).toPx()
          val perSecond = stripScale(lengths, room, least)
          val played = stripWidths(lengths, least, perSecond).iterator()
          val widths =
            shown.map {
              if (it.plays) {
                played.next()
              } else {
                (
                  it.fixedWidth(
                    sizes.stripBlockPreparing,
                    sizes.stripBlockNarrow,
                  ) * scale
                ).toPx()
              }
            }
          StripLayout(
            places = stripPlaces(widths, shown.map { it.start }, shown.map { it.length }, gap.toPx()),
            perSecond = perSecond,
          )
        }
      }
    val total = shown.filter { it.plays }.fold(Duration.ZERO) { sum, entry -> sum + entry.length }
    val extent = with(density) { layout.places.extent.toDp() }

    EdgeScroll(drag, scroll)

    Column(
      // The playhead's knob overhangs the first and last blocks by half its width.
      modifier =
        Modifier.horizontalScroll(scroll).padding(horizontal = sizes.playheadKnob.width / 2).width(extent),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
      Ruler(layout, total, onPlayhead)
      Box {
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
                lifted = reordering.lifted == entry.id,
                zone = zone,
                onPick = onPick,
                dispatcher = dispatcher,
                modifier =
                  Modifier
                    .onPlaced { reordering.measured(entry.id, it.size.width + with(density) { gap.roundToPx() }) }
                    .zIndex(if (picked == entry.id) 1f else 0f)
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
        if (total > Duration.ZERO) {
          Playhead(
            x = layout.places.xAt(playhead.coerceIn(Duration.ZERO, total)),
            onMoved = { onPlayhead(layout.places.timeAt(it)) },
            modifier = Modifier.matchParentSize(),
          )
        }
      }
    }
  }
}

private class StripLayout(
  val places: List<StripPlace>,
  val perSecond: Float,
)

private fun ContentsEntry.fixedWidth(
  preparing: Dp,
  narrow: Dp,
): Dp = if (kind == RowKind.Preparing) preparing else narrow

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
private fun Ruler(
  layout: StripLayout,
  total: Duration,
  onPlayhead: (Duration) -> Unit,
) {
  val gap = with(LocalDensity.current) { (Theme.sizes.stripRulerGap * stripTextScale()).toPx() }
  val marks =
    remember(layout, total, gap) {
      layout.places.rulerMarks(total, rulerStep(layout.perSecond, gap), gap)
    }
  val move by rememberUpdatedState(onPlayhead)
  Box(
    Modifier
      .fillMaxWidth()
      .pointerInput(layout) { detectTapGestures { move(layout.places.timeAt(it.x)) } }
      .clearAndSetSemantics { },
  ) {
    // Holds the row's height when the tape has no video that plays, so the blocks do not jump up.
    Text(" ", style = Theme.typography.caption)
    if (total > Duration.ZERO) {
      marks.forEach { (time, x) ->
        Text(
          time.clock(),
          modifier = Modifier.offset { IntOffset(x.roundToInt(), 0) },
          style = Theme.typography.caption,
          maxLines = 1,
        )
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
  lifted: Boolean,
  zone: TimeZone,
  onPick: (PartId) -> Unit,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  val colors = Theme.colors
  val ring = Theme.sizes.pickedRing
  val shadow = Theme.elevation.md
  val rise by animateDpAsState(
    targetValue = if (picked && !lifted) Theme.sizes.stripLift else Theme.elevation.none,
    animationSpec = if (LocalReducedMotion.current) snap() else tween(Motion.Fast, easing = Motion.EaseOut),
    label = "BlockRise",
  )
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
      .graphicsLayer { translationY = -rise.toPx() }
      .then(
        if (picked && !lifted) {
          Modifier.drawBehind {
            val out = ring.toPx()
            val corner = CornerRadius(out * 2)
            val around = Size(size.width + out * 2, size.height + out * 2)
            drawRoundRect(colors.shadow, Offset(-out + shadow.toPx(), -out + shadow.toPx()), around, corner)
            drawRoundRect(colors.highlight, Offset(-out, -out), around, corner)
          }
        } else {
          Modifier
        },
      ).clickable(role = Role.Button) { onPick(entry.id) }
      .semantics {
        contentDescription = label
        selected = picked
        customActions = actions
      },
  ) {
    if (lifted) {
      StripSlot(entry.number, width)
    } else {
      StripBlock(entry, picture, width, elevation = if (picked) Theme.elevation.none else Theme.elevation.sm)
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
 * Draws the playhead at [x] over the blocks. Its knob, above them, drags it. The line takes no touch, so the block
 * under it can still be tapped.
 */
@Composable
private fun Playhead(
  x: Float,
  onMoved: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = Theme.colors
  val knob = Theme.sizes.playheadKnob
  val reach = Theme.sizes.touchTarget
  val line = Theme.borders.bold
  val edge = Theme.borders.thin / 2
  val over = Theme.spacing.xxs + Theme.borders.thin
  val moved by rememberUpdatedState(onMoved)
  val at by rememberUpdatedState(x)
  var dragged by remember { mutableFloatStateOf(0f) }
  Box(modifier.clearAndSetSemantics { }) {
    Box(
      Modifier.matchParentSize().drawBehind {
        val tall = size.height + over.toPx() * 2
        val left = at - line.toPx() / 2
        drawRect(colors.outline, Offset(left - edge.toPx(), -over.toPx()), Size(line.toPx() + edge.toPx() * 2, tall))
        drawRect(colors.primary, Offset(left, -over.toPx()), Size(line.toPx(), tall))
      },
    )
    Box(
      modifier =
        Modifier
          .offset { IntOffset((x - reach.toPx() / 2).roundToInt(), (knob.height - over - reach).roundToPx()) }
          .size(reach)
          .pointerInput(Unit) {
            detectHorizontalDragGestures(
              onDragStart = { dragged = at },
              onHorizontalDrag = { change, amount ->
                change.consume()
                dragged += amount
                moved(dragged)
              },
            )
          },
      contentAlignment = Alignment.BottomCenter,
    ) {
      Box(
        Modifier
          .size(knob)
          .background(colors.highlight, Theme.shapes.xs)
          .border(Theme.borders.thin, colors.outline, Theme.shapes.xs),
      )
    }
  }
}

// Every block state, a strip that scrolls, and one with a video picked.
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
    playhead = state.rows.firstOrNull { it.number == 2 }?.start ?: Duration.ZERO,
    drag = remember { StripDrag() },
    zone = TimeZone.UTC,
    onPick = {},
    onPlayhead = {},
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
