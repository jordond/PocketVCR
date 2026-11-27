package com.pocketvcr.feature.deck.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.domain.deck.Settle
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.feature.deck.ui.PlayerAction
import com.pocketvcr.feature.deck.ui.RemoteIndex
import com.pocketvcr.feature.deck.ui.Slide
import com.pocketvcr.feature.deck.ui.SlideAxis
import com.pocketvcr.feature.deck.ui.TapeIdent
import com.pocketvcr.feature.deck.ui.ZoomKey
import com.pocketvcr.feature.deck.ui.indexWord
import com.pocketvcr.feature.deck.ui.osd
import com.pocketvcr.feature.deck.ui.searchRateLabel
import com.pocketvcr.feature.deck.ui.trackingGraph
import com.pocketvcr.feature.deck.ui.windLabel
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_fullscreen
import com.pocketvcr.resources.action_zoom
import com.pocketvcr.resources.action_zoom_dead
import com.pocketvcr.resources.action_zoom_on
import com.pocketvcr.resources.osd_auto_tracking
import com.pocketvcr.resources.osd_format_betamax
import com.pocketvcr.resources.osd_format_broadcast
import com.pocketvcr.resources.osd_format_cctv
import com.pocketvcr.resources.osd_format_hi8
import com.pocketvcr.resources.osd_no_signal
import com.pocketvcr.resources.osd_tracking
import com.pocketvcr.resources.osd_zoom
import com.pocketvcr.resources.osd_zoom_off
import com.pocketvcr.resources.player_display
import com.pocketvcr.ui.components.BlueScreen
import com.pocketvcr.ui.components.CounterStyle
import com.pocketvcr.ui.components.LocalHardwareSet
import com.pocketvcr.ui.components.NoiseBarOverlay
import com.pocketvcr.ui.components.NoiseBars
import com.pocketvcr.ui.components.OsdOverlay
import com.pocketvcr.ui.components.RemoteControls
import com.pocketvcr.ui.components.Television
import com.pocketvcr.ui.components.TelevisionStance
import com.pocketvcr.ui.components.TubeLoadingBar
import com.pocketvcr.ui.components.osd
import com.pocketvcr.ui.components.toTimecode
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration

private const val LoadingBarWidth = 0.64f
private const val AutoTrackingFlashes = 3

/**
 * What the television's tube shows of the picture. It changes with the deck's mode and not with the
 * counter or the remote's keys, which are in [Osd] and [RemoteControls], so a tick or a press
 * leaves the picture alone.
 */
@Immutable
internal data class Tube(
  val transport: Transport,
  /** The tube is switched on. It is off with no tape in, and until the television has landed in the takeover. */
  val on: Boolean,
  val loaded: Boolean,
  val failed: Boolean,
  /** The deck has shown a frame, so a stopped tape has one to show. */
  val frameShown: Boolean,
  val settle: Settle?,
  val settleLength: Duration,
  val settleStartedAt: ComparableTimeMark?,
  val noise: NoiseBars?,
  /** How a finger can slide the cropped picture, or null when it cannot. */
  val slide: Slide? = null,
  /** What the ZOOM key on the picture reads. */
  val zoom: ZoomKey = ZoomKey.Off,
  /** The rewind logo at the head of the tape. */
  val ident: TapeIdent = TapeIdent.None,
  /** When the logo's clock started, or null while it waits at its start (the takeover covers the set). */
  val identStartedAt: ComparableTimeMark? = null,
) {
  /**
   * A stopped tape shows its frame once there is one, so there is no black flash at the start. The
   * blue screen is for an empty or loading deck and for full-speed winding.
   */
  val showsPicture: Boolean
    get() =
      !failed &&
        when (transport) {
          Transport.Playing, Transport.Paused, Transport.Cue, Transport.Review -> true
          Transport.Stopped -> frameShown
          Transport.Empty, Transport.Loading, Transport.FastForward, Transport.Rewind, Transport.Ejecting -> false
        }

  val lockingIn: Boolean
    get() = settle == Settle.LockIn && transport == Transport.Playing && showsPicture

  val bouncing: Boolean
    get() = settle == Settle.Search && showsPicture

  val headSwitching: Boolean
    get() = transport == Transport.Playing && showsPicture
}

/** What the on-screen display writes over the picture. */
@Immutable
internal data class Osd(
  /** The counter. Read while composing the counter alone, so a count leaves the rest of the television as it is. */
  val readout: () -> String,
  val tapeSpeed: TapeSpeed,
  /** The kind of tape, which writes its own word under the transport's. */
  val format: TapeFormat,
  val visible: Boolean,
  /** The DISPLAY key is on. */
  val displayAlways: Boolean,
  /** The tape speed shows alone in the corner for a moment. */
  val speedShown: Boolean,
  val searchRate: Float?,
  /** The video an index wind winds to, counting from 0, or null outside one. It takes the transport word's place. */
  val indexing: Int? = null,
  val tracking: Float,
  /** Tracking is being changed, so the display shows where it is. */
  val trackingShown: Boolean,
  /** The date the tape was made, as a camera stamps it on its picture, or null where it is not known. */
  val stamp: String? = null,
  /** The frame the tape is on within its second, for a deck that counts in frames. Read while composing the counter alone. */
  val frame: () -> Int = { 0 },
  /** The ZOOM key was pressed, so the display says what it did in the transport word's place. */
  val zoomShown: Boolean = false,
  /** What [zoomShown] says: the picture fills the tube, or is fitted in it again. */
  val zoomOn: Boolean = false,
)

/**
 * The noise a 2-head deck lays over its picture: the bars that roll off as play locks in, a scramble
 * while the servo re-locks leaving search, the bars of picture search, and the one bar of pause.
 */
internal fun pictureNoise(
  transport: Transport,
  searchRate: Float?,
  settle: Settle?,
): NoiseBars? =
  when {
    !(transport.showsPicture || transport == Transport.Stopped) -> null
    settle == Settle.LockIn -> NoiseBars.LockIn
    settle != null -> NoiseBars.Scramble
    transport.searching -> searchRate?.let(NoiseBars::search)
    transport == Transport.Paused -> NoiseBars.Pause
    else -> null
  }

/**
 * How the television and what is around it arrive as the takeover's last step clears. Each
 * is read while drawing, so the arrival does not recompose the player.
 */
@Immutable
internal class Arrival(
  /** How far above its place the television is, in shares of the distance that hides it. */
  val televisionRaise: () -> Float = { 0f },
  /** How far the title and the buttons have faded in, from 0 to 1. */
  val chromeAlpha: () -> Float = { 1f },
  /** How full the loading bar on the screen is, or null where there is none. */
  val loadingBar: () -> Float? = { null },
) {
  companion object {
    val Settled = Arrival()
  }
}

/**
 * How the player's television is to stand. The [stance] is chosen from the room the layout has, so
 * it is not [known] until that room has been measured, and the Model is not told a stance that is
 * not. Where [tips] is false the set takes the stance at once: the first stance it is given is the
 * one it is in, and it only tips over for a change the user sees happen.
 */
@Immutable
internal data class Standing(
  val stance: TelevisionStance,
  val known: Boolean = true,
  val tips: Boolean = true,
) {
  companion object {
    val Wide = Standing(TelevisionStance.Wide)
  }
}

/** The remote's keys, set to [look] and reporting to [dispatcher]. */
@Composable
internal fun rememberRemoteControls(
  look: VhsLook,
  enabled: Boolean,
  index: RemoteIndex,
  dispatcher: Dispatcher<PlayerAction>,
  dateStamp: Boolean = true,
  displayAlways: Boolean = false,
  zoom: ZoomKey = ZoomKey.Off,
): RemoteControls =
  remember(look.tracking, look.wear, look.tapeSpeed, enabled, index, dispatcher, dateStamp, displayAlways, zoom) {
    RemoteControls(
      tracking = look.tracking,
      wear = look.wear,
      tapeSpeed = look.tapeSpeed,
      onTracking = { dispatcher(PlayerAction.SetTracking(it)) },
      onWear = { dispatcher(PlayerAction.SetWear(it)) },
      onTapeSpeed = { dispatcher(PlayerAction.SetTapeSpeed(it)) },
      onReset = { dispatcher(PlayerAction.ResetLook) },
      onIndexBack = { dispatcher(PlayerAction.Index(forward = false)) },
      onIndexForward = { dispatcher(PlayerAction.Index(forward = true)) },
      indexNumber = index.number,
      indexLive = index.live,
      enabled = enabled,
      dateStamp = dateStamp,
      onDateStamp = { dispatcher(PlayerAction.SetDateStamp(it)) },
      displayAlways = displayAlways,
      onDisplay = { dispatcher(PlayerAction.Display) },
      zoom = zoom == ZoomKey.On,
      zoomLive = zoom != ZoomKey.Dead,
      onZoom = { dispatcher(PlayerAction.Zoom) },
      onPutAway = { dispatcher(PlayerAction.Remote(false)) },
    )
  }

@Composable
internal fun PlayerTelevision(
  tube: Tube,
  osd: Osd,
  arrival: Arrival,
  picture: @Composable (Modifier) -> Unit,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
  standing: Standing = Standing.Wide,
) {
  // ZOOM fills the tube as it stands, so the Model is told once the set is at rest in a stance that is known.
  var rested by remember { mutableStateOf<TelevisionStance?>(null) }
  LaunchedEffect(rested, standing, dispatcher) {
    if (standing.known && rested == standing.stance) {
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
    stance = standing.stance,
    tips = standing.tips,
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
 * A drag along the way the cropped picture has video left over moves the crop under it. The
 * picture is fitted in this box at its own shape, so the drag is measured against the picture and
 * the picture keeps up with the finger.
 */
internal fun Modifier.slidesPicture(
  slide: Slide?,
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

/**
 * The ZOOM key on the picture: the tube with a picture that does not fill it, and filled in the
 * primary colour while the picture does. With nothing to fill the tube with it takes no press.
 */
@Composable
private fun ZoomButton(
  zoom: ZoomKey,
  onClick: () -> Unit,
) {
  val on = zoom == ZoomKey.On
  IconButton(
    icon = if (on) Icons.ZoomFill else Icons.ZoomFit,
    contentDescription =
      stringResource(
        when (zoom) {
          ZoomKey.Off -> Res.string.action_zoom
          ZoomKey.On -> Res.string.action_zoom_on
          ZoomKey.Dead -> Res.string.action_zoom_dead
        },
      ),
    onClick = onClick,
    enabled = zoom != ZoomKey.Dead,
    fill = Theme.colors.primary.takeIf { on },
    tint = Theme.colors.onPrimary.takeIf { on },
  )
}

/** The DISPLAY key of the fullscreen player, where the remote is not, lit while the on-screen display is held up. */
@Composable
internal fun DisplayKey(
  on: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Button(
    text = Res.string.player_display,
    onClick = onClick,
    modifier = modifier.semantics { selected = on },
    variant = if (on) ButtonVariant.Highlight else ButtonVariant.Primary,
    size = ButtonSize.Small,
  )
}

/**
 * The live picture stays in place from the moment the tape is threaded, and the blue screen is
 * drawn over it when the deck has no picture to give. Taking the picture out instead would rebuild
 * the platform surface on every stop and play.
 */
@Composable
internal fun BoxScope.TubePicture(
  tube: Tube,
  picture: @Composable (Modifier) -> Unit,
) {
  val progress = rememberSettleProgress(tube.settleStartedAt, tube.settleLength, tube.settle != null)
  Box(Modifier.matchParentSize().pictureShake(tube.bouncing, tube.lockingIn, progress)) {
    if (tube.loaded) picture(Modifier.matchParentSize())
    if (!tube.showsPicture) {
      BlueScreen(Modifier.matchParentSize())
    } else {
      if (tube.noise != null) NoiseBarOverlay(tube.noise, Modifier.matchParentSize())
      PictureGlitch(tube.headSwitching, tube.lockingIn, progress, Modifier.matchParentSize())
    }
  }
}

/** The on-screen display, laid over [TubePicture]. It is apart from it so the counter does not recompose the picture. */
@Composable
internal fun BoxScope.TubeOsd(
  tube: Tube,
  osd: Osd,
) {
  val mode = tube.transport.osd
  val whole = osd.visible && mode != null
  val zoom = (if (osd.zoomOn) Res.string.osd_zoom else Res.string.osd_zoom_off).takeIf { osd.zoomShown }
  when {
    tube.failed -> {
      OsdOverlay(Modifier.matchParentSize(), topLeft = stringResource(Res.string.osd_no_signal))
    }
    // The key pressed last is the one the display answers, and with the display down ZOOM is written alone.
    zoom != null && !whole -> {
      OsdOverlay(Modifier.matchParentSize(), topLeft = stringResource(zoom))
    }
    osd.trackingShown && zoom == null && tube.showsPicture -> {
      OsdOverlay(
        modifier = Modifier.matchParentSize(),
        topLeft = stringResource(Res.string.osd_tracking),
        belowTopLeft = trackingGraph(osd.tracking),
      )
    }
    whole && mode != null -> {
      val rate = osd.searchRate?.takeIf { tube.transport.searching }?.let(::searchRateLabel)
      val index = indexWord(tube.transport, osd.indexing)
      val word = index ?: rate
      val set = LocalHardwareSet.current
      OsdOverlay(
        modifier = Modifier.matchParentSize(),
        topLeft =
          when {
            zoom != null -> stringResource(zoom)
            word != null -> stringResource(word.first, word.second)
            else -> stringResource(mode)
          },
        belowTopLeft = secondLine(tube, osd.format.osd?.let { stringResource(it) }),
        topRight = stringResource(osd.tapeSpeed.osd),
        bottomLeft = if (set.deck.counter == CounterStyle.Timecode) timecode(osd) else osd.readout(),
        centre = tube.transport.windLabel?.let { stringResource(it) },
        battery = set.television.viewfinder,
        // A camera stamps the picture, so there is no date on the blue screen.
        stamp = osd.stamp.takeIf { set.television.viewfinder && tube.showsPicture },
      )
    }
    osd.speedShown -> {
      OsdOverlay(Modifier.matchParentSize(), topRight = stringResource(osd.tapeSpeed.osd))
    }
  }
}

/**
 * The line under the mode: the [format]'s own word, except while play locks in, when a deck writes
 * that it is finding the tape's tracks and the word flashes. A camera has no such word.
 */
@Composable
private fun secondLine(
  tube: Tube,
  format: String?,
): String? {
  if (!tube.lockingIn || LocalHardwareSet.current.television.viewfinder) return format
  val progress = rememberSettleProgress(tube.settleStartedAt, tube.settleLength, active = true)
  val lit by remember(progress) { derivedStateOf { autoTrackingLit(progress()) } }
  return stringResource(Res.string.osd_auto_tracking).takeIf { lit }
}

/** Whether the flashing word is lit, [progress] of the way through the lock-in. It begins lit. */
internal fun autoTrackingLit(progress: Float): Boolean = (progress * AutoTrackingFlashes * 2).toInt() % 2 == 0

/** The counter with the frame the tape is on, as the Edit Bay's deck counts. */
@Composable
private fun timecode(osd: Osd): String {
  val frame by remember(osd.frame) { derivedStateOf(osd.frame) }
  return osd.readout().toTimecode(frame)
}

private class PreviewTelevision(
  val tube: Tube,
  val osd: Osd,
)

private fun previewTube(
  transport: Transport,
  failed: Boolean = false,
  osdVisible: Boolean = true,
  displayAlways: Boolean = false,
  searchRate: Float? = null,
  settle: Settle? = null,
  trackingShown: Boolean = false,
  zoom: ZoomKey = ZoomKey.Off,
  zoomShown: Boolean = false,
) = PreviewTelevision(
  tube =
    Tube(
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
    Osd(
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
      zoomOn = zoom == ZoomKey.On,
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
    arrival = Arrival.Settled,
    picture = { PreviewPicture(it) },
    dispatcher = {},
    modifier = modifier,
  )
}

@Composable
private fun PreviewPicture(modifier: Modifier) {
  Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF2E6F95), Color(0xFFE0A458), Color(0xFF8C2F39)))))
}

private class TubeProvider : PreviewParameterProvider<PreviewTelevision> {
  override val values =
    sequenceOf(
      previewTube(Transport.Playing, displayAlways = true),
      previewTube(Transport.Paused),
      previewTube(Transport.Cue, searchRate = 5f),
      previewTube(Transport.Playing, trackingShown = true),
      previewTube(Transport.Playing, zoom = ZoomKey.On, zoomShown = true),
      previewTube(Transport.Playing, osdVisible = false, zoom = ZoomKey.Off, zoomShown = true),
      previewTube(Transport.Paused, zoom = ZoomKey.Dead),
      previewTube(Transport.Rewind),
      previewTube(Transport.Stopped, failed = true),
      previewTube(Transport.Empty),
    )
}

@Preview
@Composable
private fun PlayerTelevisionPreview(
  @PreviewParameter(TubeProvider::class) television: PreviewTelevision,
) {
  Theme {
    PreviewPlayerTelevision(
      television = television,
      modifier = Modifier.background(Theme.colors.ground).padding(Theme.spacing.md),
    )
  }
}

@Preview(widthDp = 640)
@Composable
private fun PlayerTelevisionLandscapePreview(
  @PreviewParameter(TubeProvider::class) television: PreviewTelevision,
) {
  Theme {
    PreviewPlayerTelevision(
      television = television,
      modifier = Modifier.background(Theme.colors.ground).padding(Theme.spacing.md).height(320.dp),
    )
  }
}

/** The word a format writes on the picture. The house format writes none: the deck's own display is its text. */
private val TapeFormat.osd: StringResource?
  get() =
    when (this) {
      TapeFormat.Vhs -> null
      TapeFormat.Betamax -> Res.string.osd_format_betamax
      TapeFormat.Hi8 -> Res.string.osd_format_hi8
      TapeFormat.Cctv -> Res.string.osd_format_cctv
      TapeFormat.Broadcast -> Res.string.osd_format_broadcast
    }
