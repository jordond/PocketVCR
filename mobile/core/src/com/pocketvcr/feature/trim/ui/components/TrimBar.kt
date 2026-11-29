package com.pocketvcr.feature.trim.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.colors
import com.pocketvcr.feature.trim.ui.CloseUpFrame
import com.pocketvcr.feature.trim.ui.TrimAction
import com.pocketvcr.feature.trim.ui.TrimDraft
import com.pocketvcr.feature.trim.ui.TrimTab
import com.pocketvcr.feature.trim.ui.TrimWay
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.trim_place_description
import com.pocketvcr.resources.trim_tab_end_description
import com.pocketvcr.resources.trim_tab_in
import com.pocketvcr.resources.trim_tab_out
import com.pocketvcr.resources.trim_tab_start_description
import com.pocketvcr.ui.TestTags
import com.pocketvcr.ui.copy.clock
import dev.stateholder.dispatcher.Dispatcher
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.DurationUnit

/**
 * A tab is an adjustable control for a screen reader, and the picture's place is described but not announced as it
 * moves. With reduced motion the zoom changes at once. The stretch is read while drawing.
 */
@Composable
internal fun TrimBar(
  draft: TrimDraft,
  place: Duration,
  zoomed: Boolean,
  windowStart: Duration,
  frames: List<CloseUpFrame>,
  enabled: Boolean,
  dispatcher: Dispatcher<TrimAction>,
  heldTab: TrimTab? = null,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = LocalReducedMotion.current
  val zoom =
    animateFloatAsState(
      targetValue = if (zoomed) 1f else 0f,
      animationSpec = if (reducedMotion) snap() else tween(Motion.Slow, easing = Motion.EaseOut),
      label = "TrimZoom",
    )
  val tabSize = Theme.sizes.trimTab
  val trackTop = Theme.spacing.sm + Theme.borders.thin
  val tabTop = trackTop + Theme.sizes.trimTrack + Theme.spacing.xxs
  var dragging by remember { mutableStateOf(heldTab) }
  // A gesture that is cancelled by the screen going (a turn of the phone) must not leave a scrub on.
  DisposableEffect(Unit) { onDispose { dispatcher(TrimAction.EndScrub) } }

  BoxWithConstraints(modifier.fillMaxWidth().height(Theme.sizes.trimBar)) {
    val trackWidth = maxWidth - tabSize.width * 2
    val density = LocalDensity.current
    val trackPx = with(density) { trackWidth.toPx() }
    val tabPx = with(density) { tabSize.width.toPx() }
    val headPx = with(density) { Theme.spacing.md.toPx() }
    val shown = rememberUpdatedState(draft)
    val scale = { TrimScale.of(shown.value.length, windowStart, zoom.value) }
    val latestScale = rememberUpdatedState(scale)
    val settled = TrimScale.of(draft.length, windowStart, if (zoomed) 1f else 0f)

    TrimTrack(
      draft = draft,
      scale = scale,
      zoom = { zoom.value },
      windowStart = windowStart,
      frames = frames,
      modifier =
        Modifier
          .offset(x = tabSize.width, y = trackTop)
          .size(trackWidth, Theme.sizes.trimTrack)
          .pointerInput(enabled, trackPx) {
            if (enabled) {
              detectTapGestures { at -> dispatcher(TrimAction.SeekTo(latestScale.value().time(at.x / trackPx))) }
            }
          }.pointerInput(enabled, trackPx) {
            if (enabled) {
              detectHorizontalDragGestures(
                onDragStart = { at ->
                  dispatcher(TrimAction.BeginScrub)
                  dispatcher(TrimAction.ScrubTo(latestScale.value().time(at.x / trackPx)))
                },
                onDragEnd = { dispatcher(TrimAction.EndScrub) },
                onDragCancel = { dispatcher(TrimAction.EndScrub) },
                onHorizontalDrag = { change, _ ->
                  change.consume()
                  dispatcher(TrimAction.ScrubTo(latestScale.value().time(change.position.x / trackPx)))
                },
              )
            }
          },
    )

    Marker(
      description = stringResource(Res.string.trim_place_description, place.clock()),
      modifier =
        Modifier.offset {
          IntOffset((tabPx + trackPx * scale().along(place) - headPx / 2).roundToInt(), 0)
        },
    )

    if (enabled) {
      val sides = TrimTab.entries.associateWith { parkedSide(settled.fraction(draft.at(it))) }
      val crowded = sides[TrimTab.Start] != null && sides[TrimTab.Start] == sides[TrimTab.End]
      TrimTab.entries.forEach { tab ->
        val time = draft.at(tab)
        TabHandle(
          tab = tab,
          time = time,
          parked = sides[tab],
          crowded = crowded,
          length = draft.length,
          top = tabTop,
          held = dragging == tab,
          edge = { (tabPx + trackPx * scale().along(shown.value.at(tab))).roundToInt() },
          startDrag = { TabDrag(shown.value, tab, scale(), trackPx) },
          trackPx = trackPx,
          onHold = { held -> dragging = if (held) tab else null },
          dispatcher = dispatcher,
        )
      }
    }
  }
}

@Composable
private fun Marker(
  description: String,
  modifier: Modifier = Modifier,
) {
  val colour = Theme.colors.highlight
  val rim = Ground.Night.colors.shadow
  val lineWidth = Theme.borders.bold
  val headSize = Theme.spacing.md
  val rimWidth = Theme.borders.thin
  val headCentre = Theme.spacing.xs
  Box(
    modifier
      .size(headSize, Theme.sizes.trimBar)
      .semantics { contentDescription = description }
      .drawBehind {
        val centre = size.width / 2
        val line = lineWidth.toPx()
        val head = headSize.toPx() / 2
        drawRect(colour, Offset(centre - line / 2, rimWidth.toPx()), Size(line, size.height / 2))
        drawCircle(rim, head, Offset(centre, headCentre.toPx()))
        drawCircle(colour, head - rimWidth.toPx(), Offset(centre, headCentre.toPx()))
      },
  )
}

/**
 * Tabs are told apart by shape and letter, not by colour. A drag is added up in time by [TabDrag] from the tab's own
 * time, clamped to the window shown and only then snapped, so a slow drag on a long bar still moves it.
 */
@Composable
private fun TabHandle(
  tab: TrimTab,
  time: Duration,
  parked: ParkedSide?,
  crowded: Boolean,
  length: Duration,
  top: Dp,
  held: Boolean,
  edge: () -> Int,
  startDrag: () -> TabDrag,
  trackPx: Float,
  onHold: (Boolean) -> Unit,
  dispatcher: Dispatcher<TrimAction>,
) {
  val size = Theme.sizes.trimTab
  val width = if (parked != null) size.width + Theme.spacing.md else size.width
  val widthPx = with(LocalDensity.current) { width.toPx() }
  // Two tabs parked on one side would meet at the edge as one shape: the inner one stands off by a gap.
  val apartPx = with(LocalDensity.current) { if (crowded && parked.isInner(tab)) Theme.spacing.xs.toPx() else 0f }
  val topPx = with(LocalDensity.current) { top.toPx() }
  val round = size.height / 2
  val shape =
    when (tab) {
      TrimTab.Start -> RoundedCornerShape(topStart = round, bottomStart = round)
      TrimTab.End -> RoundedCornerShape(topEnd = round, bottomEnd = round)
    }
  val face = if (held) Theme.colors.highlight else Theme.colors.content
  val ink = if (held) Theme.colors.onHighlight else Theme.colors.ground
  val stem = Theme.colors.content
  val stemHeight = Theme.sizes.trimTrack + Theme.spacing.xxs
  val stemWidth = Theme.borders.bold
  val shown = time.clock()
  val description =
    stringResource(
      if (tab == TrimTab.Start) Res.string.trim_tab_start_description else Res.string.trim_tab_end_description,
      shown,
    )
  val range = 0f..length.toDouble(DurationUnit.SECONDS).toFloat()
  val current = time.toDouble(DurationUnit.SECONDS).toFloat()
  val latestDrag = rememberUpdatedState(startDrag)
  val latestHold = rememberUpdatedState(onHold)
  val source = remember { MutableInteractionSource() }
  val focused by source.collectIsFocusedAsState()

  Box(
    Modifier
      .offset {
        val x = if (tab == TrimTab.Start) edge() - widthPx - apartPx else edge() + apartPx
        IntOffset(x.roundToInt(), topPx.roundToInt())
      }.size(width, size.height)
      .testTag(if (tab == TrimTab.Start) TestTags.TrimTabStart else TestTags.TrimTabEnd)
      .drawBehind {
        val x = if (tab == TrimTab.Start) this.size.width - stemWidth.toPx() else 0f
        drawRect(stem, Offset(x, -stemHeight.toPx()), Size(stemWidth.toPx(), stemHeight.toPx()))
      }.background(face, shape)
      .then(if (focused) Modifier.border(Theme.borders.regular, Theme.colors.focusRing, shape) else Modifier)
      .focusable(interactionSource = source)
      .onKeyEvent { event -> nudgedBy(event)?.let { way -> dispatcher(TrimAction.NudgeTab(tab, way)) } != null }
      .semantics {
        contentDescription = description
        progressBarRangeInfo = ProgressBarRangeInfo(current, range)
        setProgress { target ->
          dispatcher(TrimAction.NudgeTab(tab, if (target > current) TrimWay.On else TrimWay.Back))
          true
        }
      }.pointerInput(tab, trackPx) {
        var drag: TabDrag? = null
        detectHorizontalDragGestures(
          onDragStart = {
            latestHold.value(true)
            dispatcher(TrimAction.BeginScrub)
            drag = latestDrag.value()
          },
          onDragEnd = {
            drag = null
            latestHold.value(false)
            dispatcher(TrimAction.EndScrub)
          },
          onDragCancel = {
            drag = null
            latestHold.value(false)
            dispatcher(TrimAction.EndScrub)
          },
          onHorizontalDrag = { change, amount ->
            change.consume()
            drag?.move(amount)?.let { dispatcher(TrimAction.MoveTab(tab, it.at, it.stop)) }
          },
        )
      },
    contentAlignment = Alignment.Center,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      // The arrow points the way the part's end is, whichever tab it is on.
      if (parked == ParkedSide.Before) ParkedArrow(pointsLeft = true, ink)
      Text(
        text = stringResource(if (tab == TrimTab.Start) Res.string.trim_tab_in else Res.string.trim_tab_out),
        color = ink,
        style = Theme.typography.tag,
        maxLines = 1,
      )
      if (parked == ParkedSide.After) ParkedArrow(pointsLeft = false, ink)
    }
    if (held) {
      Tag(
        text = shown,
        modifier = Modifier.align(Alignment.TopCenter).offset(y = -(top + Theme.spacing.xs)),
      )
    }
  }
}

private fun nudgedBy(event: KeyEvent): TrimWay? {
  if (event.type != KeyEventType.KeyDown) return null
  return when (event.key) {
    Key.DirectionUp, Key.DirectionRight -> TrimWay.On
    Key.DirectionDown, Key.DirectionLeft -> TrimWay.Back
    else -> null
  }
}

internal enum class ParkedSide { Before, After }

internal fun parkedSide(fraction: Float): ParkedSide? =
  when {
    fraction < 0f -> ParkedSide.Before
    fraction > 1f -> ParkedSide.After
    else -> null
  }

internal fun ParkedSide?.isInner(tab: TrimTab): Boolean =
  (this == ParkedSide.Before && tab == TrimTab.End) || (this == ParkedSide.After && tab == TrimTab.Start)

@Composable
private fun ParkedArrow(
  pointsLeft: Boolean,
  color: Color,
) {
  Box(
    Modifier.size(Theme.spacing.xs).drawBehind {
      val path =
        Path().apply {
          if (pointsLeft) {
            moveTo(size.width, 0f)
            lineTo(0f, size.height / 2)
            lineTo(size.width, size.height)
          } else {
            moveTo(0f, 0f)
            lineTo(size.width, size.height / 2)
            lineTo(0f, size.height)
          }
          close()
        }
      drawPath(path, color)
    },
  )
}
