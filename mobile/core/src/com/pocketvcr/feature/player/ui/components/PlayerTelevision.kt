package com.pocketvcr.feature.player.ui.components

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.deck.ServoSettle
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.player.ui.PictureSlide
import com.pocketvcr.feature.player.ui.PlayerAction
import com.pocketvcr.feature.player.ui.PlayerZoomKey
import com.pocketvcr.feature.player.ui.SlideAxis
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_fullscreen
import com.pocketvcr.resources.action_zoom
import com.pocketvcr.resources.action_zoom_dead
import com.pocketvcr.resources.action_zoom_on
import com.pocketvcr.ui.hardware.television.Television
import com.pocketvcr.ui.hardware.television.TelevisionStance
import com.pocketvcr.ui.hardware.television.TubeLoadingBar
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

private const val LoadingBarWidth = 0.64f

@Composable
internal fun PlayerTelevision(
  tube: PlayerTube,
  osd: PlayerOsd,
  arrival: PlayerArrival,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
  measured: MeasuredStance = MeasuredStance.Wide,
) {
  // ZOOM fills the tube as it stands, so the Model is told once the set is at rest in a stance that is known.
  var rested by remember { mutableStateOf<TelevisionStance?>(null) }
  LaunchedEffect(rested, measured, dispatcher) {
    if (measured.known && rested == measured.stance) {
      dispatcher(PlayerAction.Stand(tall = rested == TelevisionStance.Tall))
    }
  }
  // How far the television has to rise to be out of sight: from the top of the window to its foot.
  val foot = remember { mutableFloatStateOf(0f) }
  Television(
    playing = tube.transport == Transport.Playing,
    modifier =
      modifier
        .onGloballyPositioned { foot.floatValue = it.positionInRoot().y + it.size.height }
        .graphicsLayer { translationY = -arrival.televisionRaise() * foot.floatValue },
    on = tube.on,
    stance = measured.stance,
    tips = measured.tips,
    onStood = { rested = it },
    overlay = {
      if (tube.loaded) {
        Row(
          modifier =
            Modifier
              .align(Alignment.BottomEnd)
              .padding(Theme.spacing.sm)
              .graphicsLayer { alpha = arrival.chromeAlpha() },
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ZoomButton(tube.zoom, dispatcher.rememberRelay(PlayerAction.Zoom))
          IconButton(
            icon = Icons.Fullscreen,
            contentDescription = stringResource(Res.string.action_fullscreen),
            onClick = dispatcher.rememberRelay(PlayerAction.Fullscreen(true)),
          )
        }
      }
    },
  ) {
    TubePicture(tube, picture)
    TubeOsd(tube, osd)
    TubeIdent(tube.ident, tube.identStartedAt, dispatcher, Modifier.matchParentSize())
    TubeLoadingBar(arrival.loadingBar, Modifier.align(Alignment.Center).fillMaxWidth(LoadingBarWidth))
    Box(
      Modifier
        .matchParentSize()
        .pointerInput(dispatcher) { detectTapGestures { dispatcher(PlayerAction.FlashDisplay) } }
        .slidesPicture(tube.slide.takeIf { tube.showsPicture }, dispatcher),
    )
  }
}

/**
 * The picture is fitted in this box at its own shape, so the drag is measured against the picture and the picture keeps
 * up with the finger.
 */
internal fun Modifier.slidesPicture(
  slide: PictureSlide?,
  dispatcher: Dispatcher<PlayerAction>,
): Modifier {
  if (slide == null) return this
  return pointerInput(slide, dispatcher) {
    val width = minOf(size.width.toFloat(), size.height * slide.aspect)
    val length = if (slide.axis == SlideAxis.Horizontal) width else width / slide.aspect
    if (length <= 0f) return@pointerInput
    val ended = { dispatcher(PlayerAction.SlideEnded) }
    val moved = { change: PointerInputChange, by: Float ->
      change.consume()
      dispatcher(PlayerAction.SlidePicture(by / length))
    }
    when (slide.axis) {
      SlideAxis.Horizontal -> {
        detectHorizontalDragGestures(
          onDragEnd = ended,
          onDragCancel = ended,
          onHorizontalDrag = moved,
        )
      }
      SlideAxis.Vertical -> {
        detectVerticalDragGestures(onDragEnd = ended, onDragCancel = ended, onVerticalDrag = moved)
      }
    }
  }
}

@Composable
private fun ZoomButton(
  zoom: PlayerZoomKey,
  onClick: () -> Unit,
) {
  val on = zoom == PlayerZoomKey.On
  IconButton(
    icon = if (on) Icons.ZoomFill else Icons.ZoomFit,
    contentDescription =
      stringResource(
        when (zoom) {
          PlayerZoomKey.Off -> Res.string.action_zoom
          PlayerZoomKey.On -> Res.string.action_zoom_on
          PlayerZoomKey.Dead -> Res.string.action_zoom_dead
        },
      ),
    onClick = onClick,
    enabled = zoom != PlayerZoomKey.Dead,
    fill = Theme.colors.primary.takeIf { on },
    tint = Theme.colors.onPrimary.takeIf { on },
  )
}

private class PreviewTelevision(
  val tube: PlayerTube,
  val osd: PlayerOsd,
)

private fun previewTube(
  transport: Transport,
  failed: Boolean = false,
  osdVisible: Boolean = true,
  displayAlways: Boolean = false,
  searchRate: Float? = null,
  settle: ServoSettle? = null,
  trackingShown: Boolean = false,
  zoom: PlayerZoomKey = PlayerZoomKey.Off,
  zoomShown: Boolean = false,
) = PreviewTelevision(
  tube =
    PlayerTube(
      transport = transport,
      on = transport != Transport.Empty || failed,
      loaded = transport.loaded,
      failed = failed,
      frameShown = true,
      settle = settle,
      settleLength = Duration.ZERO,
      settleStartedAt = null,
      noise = pictureNoise(transport, searchRate, settle),
      zoom = zoom,
    ),
  osd =
    PlayerOsd(
      readout = { "0:12:34" },
      tapeSpeed = TapeSpeed.SP,
      format = TapeFormat.Vhs,
      visible = osdVisible,
      displayAlways = displayAlways,
      speedShown = false,
      searchRate = searchRate,
      tracking = 0.25f,
      trackingShown = trackingShown,
      zoomShown = zoomShown,
      zoomOn = zoom == PlayerZoomKey.On,
    ),
)

@Composable
private fun PreviewPlayerTelevision(
  television: PreviewTelevision,
  modifier: Modifier,
) {
  PlayerTelevision(
    tube = television.tube,
    osd = television.osd,
    arrival = PlayerArrival.Settled,
    picture = { PreviewPlayerPicture(it) },
    dispatcher = {},
    modifier = modifier,
  )
}

private class TubeProvider : PreviewParameterProvider<PreviewTelevision> {
  override val values =
    sequenceOf(
      previewTube(Transport.Playing, displayAlways = true),
      previewTube(Transport.Paused),
      previewTube(Transport.Cue, searchRate = 5f),
      previewTube(Transport.Playing, trackingShown = true),
      previewTube(Transport.Playing, zoom = PlayerZoomKey.On, zoomShown = true),
      previewTube(Transport.Playing, osdVisible = false, zoom = PlayerZoomKey.Off, zoomShown = true),
      previewTube(Transport.Paused, zoom = PlayerZoomKey.Dead),
      previewTube(Transport.Rewind),
      previewTube(Transport.Stopped, failed = true),
      previewTube(Transport.Empty),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun PlayerTelevisionPreview(
  @PreviewParameter(TubeProvider::class) television: PreviewTelevision,
) {
  PreviewTheme {
    PreviewPlayerTelevision(television = television, modifier = Modifier.padding(Theme.spacing.md))
  }
}

@Preview(widthDp = PreviewSizes.LandscapeWidth, heightDp = PreviewSizes.LandscapeHeight)
@Composable
private fun PlayerTelevisionLandscapePreview(
  @PreviewParameter(TubeProvider::class) television: PreviewTelevision,
) {
  PreviewTheme {
    PreviewPlayerTelevision(television = television, modifier = Modifier.padding(Theme.spacing.md))
  }
}

@LargeTextPreview
@Composable
private fun PlayerTelevisionLargeTextPreview() {
  PreviewTheme {
    PreviewPlayerTelevision(
      television = previewTube(Transport.Playing, displayAlways = true),
      modifier = Modifier.padding(Theme.spacing.md),
    )
  }
}
