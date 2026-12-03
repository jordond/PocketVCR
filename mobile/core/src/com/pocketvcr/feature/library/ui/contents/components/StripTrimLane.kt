package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.ContentsSample
import com.pocketvcr.feature.library.ui.contents.TapeContentsAction
import com.pocketvcr.feature.library.ui.contents.TrimLane
import com.pocketvcr.feature.library.ui.contentsState
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_trim_lane
import com.pocketvcr.resources.trim_tab_end_description
import com.pocketvcr.resources.trim_tab_start_description
import com.pocketvcr.ui.contents.ContentsEntry
import com.pocketvcr.ui.contents.strip.NumberMark
import com.pocketvcr.ui.contents.strip.StripBlock
import com.pocketvcr.ui.contents.strip.stripTextScale
import com.pocketvcr.ui.copy.clock
import com.pocketvcr.ui.trim.TrimDraft
import com.pocketvcr.ui.trim.TrimTab
import dev.stateholder.dispatcher.Dispatcher
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

// What one step of a screen reader's adjust moves an end by, as on the trim screen.
private val Step = 1.seconds

/**
 * Draws [entry]'s block as a trim lane: the whole video across most of the width, the cut ends under the scrim, and a
 * handle at each end of the part kept. The videos [before] and [after] it peek in at the sides. The lane does not
 * scroll, and a handle's drag moves that end by the time its distance is of the video.
 */
@Composable
internal fun StripTrimLane(
  entry: ContentsEntry,
  lane: TrimLane,
  before: ContentsEntry?,
  after: ContentsEntry?,
  pictures: Map<PartId, ImageBitmap>,
  dispatcher: Dispatcher<TapeContentsAction>,
  modifier: Modifier = Modifier,
) {
  val sizes = Theme.sizes
  val scale = stripTextScale()
  val gap = Theme.spacing.xxs
  val ring = sizes.pickedRing
  val handle = sizes.trimHandle * scale
  val height = sizes.stripBlock * scale
  val neighbour = sizes.stripBlockNarrow * scale
  val description = stringResource(Res.string.contents_trim_lane, entry.number ?: 1)
  // The ring and the shadow are drawn outside the lane, and the sides are cut where the neighbours leave.
  val around = ring + Theme.elevation.md
  Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
    BoxWithConstraints(Modifier.fillMaxWidth().clipToBounds().padding(vertical = around)) {
      val left = if (before != null) sizes.trimPeek + gap else ring
      val right = if (after != null) sizes.trimPeek + gap else around
      val width = maxWidth - left - right
      // A handle sits outside the part it ends, so the two never cover each other and the track is the room between.
      val track = width - handle * 2
      val draft = lane.draft
      val from = handle + track * draft.share(draft.from)
      val to = handle + track * draft.share(draft.to)
      if (before != null) {
        StripBlock(
          before,
          pictures[before.id],
          neighbour,
          Modifier.offset(x = sizes.trimPeek - neighbour).clearAndSetSemantics { },
        )
      }
      if (after != null) {
        StripBlock(
          after,
          pictures[after.id],
          neighbour,
          Modifier.offset(x = left + width + gap).clearAndSetSemantics { },
        )
      }
      Box(Modifier.offset(x = left).size(width, height).ringed()) {
        StripBlock(entry, pictures[entry.id], width, elevation = Theme.elevation.none, bare = true)
        CutEnds(from, to, width)
        entry.color?.let { color ->
          NumberMark(
            entry.number ?: 1,
            color,
            Modifier.offset(x = from + gap, y = sizes.stripBand + gap),
          )
        }
        Handle(TrimTab.Start, draft, track, Modifier.offset(x = from - handle), dispatcher)
        Handle(TrimTab.End, draft, track, Modifier.offset(x = to), dispatcher)
      }
      Ends(draft, left + from - handle, left + to + handle, Modifier.padding(top = height + gap * 2))
    }
  }
}

private fun TrimDraft.share(at: Duration): Float = if (length > Duration.ZERO) (at / length).toFloat() else 0f

@Composable
private fun Modifier.ringed(): Modifier {
  val colors = Theme.colors
  val ring = Theme.sizes.pickedRing
  val shadow = Theme.elevation.md
  return drawBehind {
    val out = ring.toPx()
    val corner = CornerRadius(out * 2)
    val around = Size(size.width + out * 2, size.height + out * 2)
    drawRoundRect(colors.shadow, Offset(-out + shadow.toPx(), -out + shadow.toPx()), around, corner)
    drawRoundRect(colors.highlight, Offset(-out, -out), around, corner)
  }
}

/**
 * Dims the picture before [from] and after [to], under the block's colour band.
 */
@Composable
private fun CutEnds(
  from: Dp,
  to: Dp,
  width: Dp,
) {
  val scrim = Theme.colors.scrim
  val top = Theme.sizes.stripBand
  Box(
    Modifier.size(width, Theme.sizes.stripBlock * stripTextScale()).drawBehind {
      val y = top.toPx()
      val tall = size.height - y
      drawRect(scrim, Offset(0f, y), Size(from.toPx().coerceAtLeast(0f), tall))
      drawRect(scrim, Offset(to.toPx(), y), Size((size.width - to.toPx()).coerceAtLeast(0f), tall))
    },
  )
}

/**
 * Moves its end by the time the drag's distance is of the video, counted from where the end was when it was taken.
 * [track] is the width the whole video takes.
 */
@Composable
private fun Handle(
  tab: TrimTab,
  draft: TrimDraft,
  track: Dp,
  modifier: Modifier,
  dispatcher: Dispatcher<TapeContentsAction>,
) {
  val colors = Theme.colors
  val sizes = Theme.sizes
  val scale = stripTextScale()
  val line = Theme.borders.regular
  val at = if (tab == TrimTab.Start) draft.from else draft.to
  val latest by rememberUpdatedState(at)
  val length by rememberUpdatedState(draft.length)
  val trackPx = with(LocalDensity.current) { track.toPx() }
  val words = if (tab == TrimTab.Start) Res.string.trim_tab_start_description else Res.string.trim_tab_end_description
  val description = stringResource(words, draft.at(tab).clock())
  val reach = draft.reach(tab)
  val current = (draft.at(tab) / Step).toFloat()
  val range = (reach.start / Step).toFloat()..(reach.endInclusive / Step).toFloat()
  Box(
    modifier
      .size(sizes.trimHandle * scale, sizes.stripBlock * scale)
      .background(colors.highlight)
      .border(line, colors.outline)
      .semantics {
        contentDescription = description
        progressBarRangeInfo = ProgressBarRangeInfo(current, range)
        setProgress { target ->
          dispatcher(TapeContentsAction.TrimMove(tab, latest + if (target > current) Step else -Step))
          true
        }
      }.pointerInput(tab, trackPx) {
        var taken = Duration.ZERO
        var moved = 0f
        detectHorizontalDragGestures(
          onDragStart = {
            taken = latest
            moved = 0f
          },
        ) { change, amount ->
          change.consume()
          moved += amount
          if (trackPx > 0f) dispatcher(TapeContentsAction.TrimMove(tab, taken + length * (moved / trackPx).toDouble()))
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    Box(Modifier.size(line, sizes.trimGrip).background(colors.outline))
  }
}

/**
 * Writes the time each end is at under its handle: the start's from the handle's left, the end's up to its right.
 */
@Composable
private fun Ends(
  draft: TrimDraft,
  start: Dp,
  end: Dp,
  modifier: Modifier,
) {
  Box(modifier.fillMaxWidth().clearAndSetSemantics { }) {
    Text(draft.from.clock(), modifier = Modifier.offset(x = start), style = Theme.typography.label, maxLines = 1)
    Text(
      draft.to.clock(),
      modifier =
        Modifier.layout { measurable, constraints ->
          val text = measurable.measure(constraints)
          layout(text.width, text.height) { text.place(IntOffset((end.toPx() - text.width).roundToInt(), 0)) }
        },
      style = Theme.typography.label,
      maxLines = 1,
    )
  }
}

@Composable
private fun PreviewLane(
  index: Int,
  from: Duration,
  to: Duration?,
) {
  val state = contentsState(ContentsSample.Several)
  val entry = state.rows[index]
  val draft = TrimDraft.of(from, to, entry.sourceLength)
  StripTrimLane(
    entry = entry,
    lane = TrimLane(entry.id, draft, baseline = draft),
    before = state.rows.getOrNull(index - 1),
    after = state.rows.getOrNull(index + 1),
    pictures = emptyMap(),
    dispatcher = {},
    modifier = Modifier.padding(Theme.spacing.lg),
  )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun StripTrimLanePreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewLane(index = 1, from = 3.seconds, to = 13.seconds) }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun StripTrimLaneFirstPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewLane(index = 0, from = Duration.ZERO, to = null) }
}

@LargeTextPreview
@Composable
private fun StripTrimLaneLargeTextPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) { PreviewLane(index = 1, from = 3.seconds, to = 13.seconds) }
}
