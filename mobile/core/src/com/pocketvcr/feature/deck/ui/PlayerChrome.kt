package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.DeckFeedback
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.platform.app.BackgroundGrace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

internal val OsdHold = 4.seconds
internal val ControlsHold = 3.seconds

/** What shows on the television and over the fullscreen picture, and for how long, and what the deck does when the screen stops. */
internal class PlayerChrome(
  private val scope: CoroutineScope,
  private val appScope: CoroutineScope,
  private val deck: Deck,
  private val feedback: DeckFeedback,
  private val settings: SettingsRepository,
  private val state: StateFlow<PlayerModel.State>,
  private val update: ((PlayerModel.State) -> PlayerModel.State) -> Unit,
  private val held: () -> Boolean,
) {
  private var osdTimer: Job? = null
  private var controlsTimer: Job? = null
  private var backgroundTimer: Job? = null
  private var zoomTimer: Job? = null

  /** The DISPLAY key: the on-screen display stays up, or hides again after a few seconds. */
  fun toggleDisplay() {
    val on = !state.value.osdAlways
    appScope.launch { settings.update { it.copy(osdAlwaysOn = on) } }
    flashOsd()
  }

  /** The date stamp key: the date is written on the picture or not, and the display comes up to show which. */
  fun setDateStamp(on: Boolean) {
    appScope.launch { settings.update { it.copy(dateStamp = on) } }
    flashOsd()
  }

  /**
   * The ZOOM key: the picture fills the tube or is fitted in it again, and the on-screen display
   * says which for a moment. It is the television's, so it is kept for the next tape. A dead key
   * changes nothing, and fullscreen has no tube to fill.
   */
  fun toggleZoom() {
    val current = state.value
    if (current.fullscreen || current.zoomKey == ZoomKey.Dead) return
    val on = !current.zoom
    update { it.copy(zoom = on, zoomShown = true) }
    appScope.launch { settings.update { it.copy(zoom = on) } }
    zoomTimer?.cancel()
    zoomTimer =
      scope.launch {
        delay(ZoomHold)
        update { it.copy(zoomShown = false) }
      }
  }

  /** A tap on the television brings the on-screen display up for its usual time. */
  fun flashOsd() {
    showOsd(deck.state.value.transport)
  }

  /** A tap on the picture in fullscreen brings the controls and the display back. */
  fun touch() {
    showControls()
    flashOsd()
  }

  fun fullscreen(on: Boolean) {
    update {
      it.copy(
        fullscreen = on,
        pictureControls = it.pictureControls && !on,
        remote = it.remote && !on,
        zoomShown = it.zoomShown && !on,
      )
    }
    showControls()
  }

  /** The fullscreen controls come back on any input and leave when there has been none. */
  fun showControls() {
    controlsTimer?.cancel()
    update { it.copy(controlsVisible = true) }
    if (!state.value.fullscreen) return
    controlsTimer =
      scope.launch {
        delay(ControlsHold)
        if (!held()) update { it.copy(controlsVisible = false) }
      }
  }

  /**
   * The screen stopped. If it has not started again shortly, the app is in the background and the
   * deck stands by, so it comes back paused and not stopped, and not playing after a wind.
   * Turning the display also stops the screen, for a moment, and that must not pause the tape.
   */
  fun background() {
    backgroundTimer?.cancel()
    backgroundTimer =
      scope.launch {
        delay(BackgroundGrace)
        deck.standByThenQuiet(feedback)
      }
  }

  /** The text shows on every change of mode and clears, except while the counter races or a search runs. */
  fun showOsd(transport: Transport) {
    osdTimer?.cancel()
    update { it.copy(osdVisible = transport != Transport.Empty) }
    if (transport == Transport.Empty || transport.winding || transport.searching) return
    osdTimer =
      scope.launch {
        delay(OsdHold)
        update { it.copy(osdVisible = false) }
      }
  }

  /** The screen is in sight again, so the deck stops standing by and a tape that loads from now plays. */
  fun foreground() {
    backgroundTimer?.cancel()
    deck.endStandBy()
    feedback.resume()
  }
}
