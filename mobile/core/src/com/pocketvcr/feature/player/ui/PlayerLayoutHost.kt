package com.pocketvcr.feature.player.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import com.pocketvcr.designsystem.kit.overlay.PanelAnchor
import com.pocketvcr.designsystem.window.WindowClass
import com.pocketvcr.feature.player.ui.components.DeckPanel
import com.pocketvcr.feature.player.ui.components.FullscreenPlayer
import com.pocketvcr.feature.player.ui.components.LandscapePlayer
import com.pocketvcr.feature.player.ui.components.MeasuredStance
import com.pocketvcr.feature.player.ui.components.MediumPlayer
import com.pocketvcr.feature.player.ui.components.PlayerArrival
import com.pocketvcr.feature.player.ui.components.PlayerOsd
import com.pocketvcr.feature.player.ui.components.PlayerPieces
import com.pocketvcr.feature.player.ui.components.PlayerTube
import com.pocketvcr.feature.player.ui.components.PortraitPlayer
import com.pocketvcr.feature.player.ui.components.RemotePanel
import com.pocketvcr.feature.player.ui.components.TabletopPlayer
import com.pocketvcr.feature.player.ui.components.WaitPanel
import com.pocketvcr.feature.player.ui.components.rememberDeckKeys
import com.pocketvcr.ui.copy.osd
import com.pocketvcr.ui.hardware.LocalStacked
import com.pocketvcr.ui.hardware.television.TelevisionStance
import com.pocketvcr.ui.hardware.television.televisionMeasure
import com.pocketvcr.ui.sleeve.color
import com.pocketvcr.ui.takeover.TakeoverTape
import com.pocketvcr.ui.takeover.TapeTakeover
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay

@Composable
internal fun PlayerLayoutHost(
  tube: PlayerTube,
  osd: PlayerOsd,
  panel: DeckPanel,
  remote: RemotePanel,
  arrival: PlayerArrival,
  takeover: PlayerTakeover?,
  wait: PlayerWait?,
  pictureAspect: Float,
  shapedAspect: Float,
  televisionLanded: Boolean,
  fullscreen: Boolean,
  controlsVisible: Boolean,
  window: WindowClass,
  pieces: PlayerPieces,
  controls: PanelAnchor,
  dispatcher: Dispatcher<PlayerAction>,
  modifier: Modifier = Modifier,
) {
  // The player holds the focus until a control takes it, so the keys of a hardware keyboard reach it.
  // A focused control sees a key first, so Space on a focused button presses that button.
  val focus = remember { FocusRequester() }
  LaunchedEffect(focus) { focus.requestFocus() }
  BoxWithConstraints(
    modifier
      .fillMaxSize()
      .focusRequester(focus)
      .focusTarget()
      .onKeyEvent { event ->
        val action =
          playerShortcut(event.key, tube.loaded, fullscreen, remote.open).takeIf { event.type == KeyEventType.KeyDown }
        if (action != null) dispatcher(action)
        action != null
      },
  ) {
    val layout = playerLayout(fullscreen, window, widerThanTall = maxWidth > maxHeight)
    pieces.layout = layout
    // The room is measured by the layout the television is in, so a stance is known a frame after the layout is.
    var room by remember { mutableStateOf(DpSize.Zero) }
    val onRoom = remember { { now: DpSize -> room = now } }
    val stacked = layout == PlayerLayout.Portrait || layout == PlayerLayout.Medium
    val known = !stacked || room != DpSize.Zero
    // The set is in the first stance that is known, and tips over for each change after it.
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(known) { if (known) settled = true }
    val measured =
      MeasuredStance(
        stance =
          if (televisionLanded) stanceFor(shapedAspect, layout, room, televisionMeasure()) else TelevisionStance.Wide,
        known = known,
        tips = settled,
      )
    // The picture over a fold has no television, and is cropped as a set lying wide crops it.
    LaunchedEffect(layout, dispatcher) {
      if (layout == PlayerLayout.Tabletop) dispatcher(PlayerAction.Stand(tall = false))
    }
    when (layout) {
      PlayerLayout.Fullscreen -> {
        FullscreenPlayer(tube, osd, panel, pictureAspect, controlsVisible, pieces.picture, dispatcher)
      }
      PlayerLayout.Tabletop -> {
        TabletopPlayer(
          tube = tube,
          osd = osd,
          panel = panel,
          remote = remote,
          arrival = arrival,
          pictureAspect = pictureAspect,
          fold = window.fold ?: Rect.Zero,
          pieces = pieces,
          controls = controls,
          dispatcher = dispatcher,
        )
      }
      PlayerLayout.TwoPane -> {
        LandscapePlayer(panel, remote, arrival, pieces, controls, wide = true, dispatcher = dispatcher)
      }
      PlayerLayout.Medium -> {
        MediumPlayer(panel, remote, arrival, measured, onRoom, pieces, controls, dispatcher)
      }
      PlayerLayout.Landscape -> {
        LandscapePlayer(panel, remote, arrival, pieces, controls, wide = false, dispatcher = dispatcher)
      }
      PlayerLayout.Portrait -> {
        PortraitPlayer(panel, remote, arrival, measured, onRoom, pieces, controls, dispatcher)
      }
    }
    if (takeover != null) {
      // The takeover's deck is a copy of the player's, so it is joined where the player's is.
      CompositionLocalProvider(LocalStacked provides (layout == PlayerLayout.Portrait)) {
        TapeTakeover(
          stage = takeover.stage,
          progress = takeover.progress,
          tape = TakeoverTape(panel.name, panel.sleeve.color),
          origin = takeover.origin,
          deckBounds = takeover.deckBounds,
          reducedMotion = takeover.reducedMotion,
          onSkip = dispatcher.rememberRelay(PlayerAction.SkipTakeover),
          wound = takeover.wound,
          deckStatus = panel.deckStatus,
          deckKeys = rememberDeckKeys(panel, dispatcher),
        )
      }
    }
    if (wait != null) WaitPanel(wait, dispatcher, Modifier.align(Alignment.BottomCenter))
  }
}
