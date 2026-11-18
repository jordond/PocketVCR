package com.pocketvcr.feature.deck.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.store.PackChoice
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.platform.display.HideSystemBarsEffect
import com.pocketvcr.core.platform.display.LockOrientationEffect
import com.pocketvcr.core.platform.display.PaleSystemBarIconsEffect
import com.pocketvcr.core.platform.display.ScreenOrientation
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.PictureScale
import com.pocketvcr.core.platform.media.TapePicture
import com.pocketvcr.feature.deck.ui.components.Arrival
import com.pocketvcr.feature.deck.ui.components.FullscreenPlayer
import com.pocketvcr.feature.deck.ui.components.LandscapePlayer
import com.pocketvcr.feature.deck.ui.components.Osd
import com.pocketvcr.feature.deck.ui.components.Panel
import com.pocketvcr.feature.deck.ui.components.PictureControlsSheet
import com.pocketvcr.feature.deck.ui.components.PortraitPlayer
import com.pocketvcr.feature.deck.ui.components.RemotePanel
import com.pocketvcr.feature.deck.ui.components.Tube
import com.pocketvcr.feature.deck.ui.components.WaitPanel
import com.pocketvcr.feature.deck.ui.components.pictureNoise
import com.pocketvcr.feature.deck.ui.components.rememberDeckKeys
import com.pocketvcr.feature.deck.ui.components.rememberDeckMechanism
import com.pocketvcr.feature.deck.ui.components.rememberRemoteControls
import com.pocketvcr.feature.deck.ui.components.restingDeckMechanism
import com.pocketvcr.feature.library.ui.contents.ContentsEntry
import com.pocketvcr.feature.library.ui.contents.ContentsSheet
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_eject
import com.pocketvcr.resources.deck_readout_empty
import com.pocketvcr.resources.deck_status
import com.pocketvcr.resources.player_error_no_space
import com.pocketvcr.resources.player_error_retry
import com.pocketvcr.resources.player_error_title
import com.pocketvcr.resources.player_untitled
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.date
import com.pocketvcr.ui.components.osd
import com.pocketvcr.ui.components.takeover.Mechanism
import com.pocketvcr.ui.components.takeover.TakeoverStage
import com.pocketvcr.ui.components.takeover.TakeoverTape
import com.pocketvcr.ui.components.takeover.TapeTakeover
import com.pocketvcr.ui.components.toCounter
import com.pocketvcr.ui.components.toTapeDate
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.ktx.rememberPhaseProgress
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalGate
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.locals.WindowClass
import com.pocketvcr.ui.locals.WindowPosture
import com.pocketvcr.ui.navigation.TrimOrigin
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.color
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private class PreviewPlayerScreen(
  val transport: Transport,
  val status: String?,
  val takeover: TakeoverStage? = null,
  val wait: PlayerWait? = null,
  val failure: MediaError? = null,
  val fullscreen: Boolean = false,
  val pictureControls: Boolean = false,
) {
  val loaded = transport.loaded
  val readout = if (loaded) "0:12:34" else "-:--:--"

  val tube =
    Tube(
      transport = transport,
      on = transport != Transport.Empty || failure != null,
      loaded = loaded,
      failed = failure != null,
      frameShown = true,
      settle = null,
      settleLength = Duration.ZERO,
      settleStartedAt = null,
      noise = pictureNoise(transport, searchRate = null, settle = null),
    )

  val osd =
    Osd(
      readout = readout,
      tapeSpeed = TapeSpeed.SP,
      format = TapeFormat.Vhs,
      visible = true,
      displayAlways = false,
      speedShown = false,
      searchRate = null,
      indexing = null,
      tracking = 0f,
      trackingShown = false,
    )

  val panel =
    Panel(
      name = "Summer at the lake, 1994",
      sleeve = Sleeve.Teal,
      deckReadout = readout,
      deckStatus = status,
      transport = transport,
      pending = null,
      loaded = loaded,
      exportFraction = null,
      mechanism = restingDeckMechanism(loaded),
      played = { 0.35f },
      runtime = 42.minutes,
      onDeckBounds = {},
    )
}

private class PlayerScreenProvider : PreviewParameterProvider<PreviewPlayerScreen> {
  override val values =
    sequenceOf(
      PreviewPlayerScreen(Transport.Playing, status = "PLAY  SP"),
      PreviewPlayerScreen(Transport.Paused, status = "PAUSE  SP", pictureControls = true),
      PreviewPlayerScreen(Transport.Playing, status = "PLAY  SP", fullscreen = true),
      PreviewPlayerScreen(Transport.Empty, status = null),
      PreviewPlayerScreen(
        transport = Transport.Loading,
        status = null,
        takeover = TakeoverStage.Seating,
        wait = PlayerWait(PlayerWait.Reason.Copying, fraction = 0.6f),
      ),
      PreviewPlayerScreen(Transport.Loading, status = null, takeover = TakeoverStage.Seating),
      PreviewPlayerScreen(Transport.Stopped, status = "STOP  SP", failure = MediaError.NoSpace),
    )
}

@Composable
private fun PreviewScreen(
  screen: PreviewPlayerScreen,
  window: WindowClass = WindowClass(),
) {
  Theme(window = window) {
    PlayerScreen(
      tube = screen.tube,
      osd = screen.osd,
      panel = screen.panel,
      look = VhsLook(),
      lockedShapes = emptySet(),
      formats = listOf(PackChoice(TapeFormat.Vhs, usable = true)),
      remote = false,
      remoteIndex = RemoteIndex(number = 1, live = true),
      arrival = Arrival.Settled,
      takeover =
        screen.takeover?.let {
          PlayerTakeover(
            stage = it,
            progress = { 0.5f },
            origin = null,
            reducedMotion = false,
            deckBounds = { null },
            wound = null,
          )
        },
      wait = screen.wait,
      failed = screen.failure != null,
      failure = screen.failure,
      pictureAspect = 4f / 3f,
      fullscreen = screen.fullscreen,
      controlsVisible = true,
      pictureControls = screen.pictureControls,
      list =
        PlayerList(
          visible = false,
          entries = emptyList(),
          pictures = emptyMap(),
          running = Duration.ZERO,
          playing = null,
        ),
      picture = { modifier ->
        Box(
          modifier.background(Brush.linearGradient(listOf(Color(0xFF2E6F95), Color(0xFFE0A458), Color(0xFF8C2F39)))),
        )
      },
      dispatcher = {},
    )
  }
}

@Preview
@Composable
private fun PlayerScreenPreview(
  @PreviewParameter(PlayerScreenProvider::class) screen: PreviewPlayerScreen,
) {
  PreviewScreen(screen)
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun PlayerScreenLandscapePreview(
  @PreviewParameter(PlayerScreenProvider::class) screen: PreviewPlayerScreen,
) {
  PreviewScreen(screen)
}

@Preview(widthDp = 820, heightDp = 1180)
@Composable
private fun PlayerScreenMediumPreview(
  @PreviewParameter(PlayerScreenProvider::class) screen: PreviewPlayerScreen,
) {
  PreviewScreen(screen, WindowClass.of(widthDp = 820f, heightDp = 1180f))
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
private fun PlayerScreenExpandedPreview(
  @PreviewParameter(PlayerScreenProvider::class) screen: PreviewPlayerScreen,
) {
  PreviewScreen(screen, WindowClass.of(widthDp = 1280f, heightDp = 800f))
}

@Preview(widthDp = 841, heightDp = 701)
@Composable
private fun PlayerScreenTabletopPreview(
  @PreviewParameter(PlayerScreenProvider::class) screen: PreviewPlayerScreen,
) {
  val fold = with(LocalDensity.current) { Rect(0f, 342.dp.toPx(), 841.dp.toPx(), 359.dp.toPx()) }
  PreviewScreen(screen, WindowClass.of(widthDp = 841f, heightDp = 701f, posture = WindowPosture.Tabletop, fold = fold))
}
