package com.pocketvcr.feature.player.ui

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.DeckFeedback
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.platform.app.BackgroundGrace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

internal val OsdHold = 4.seconds
internal val ControlsHold = 3.seconds

private val Log = Logger.withTag("PlayerChrome")

internal class PlayerChrome(
  private val scope: CoroutineScope,
  private val appScope: CoroutineScope,
  private val deck: Deck,
  private val feedback: DeckFeedback,
  private val settings: SettingsRepository,
  private val state: StateFlow<PlayerModel.State>,
  private val updateChrome: ((PlayerChromeState) -> PlayerChromeState) -> Unit,
  private val updateOsd: ((PlayerOsdState) -> PlayerOsdState) -> Unit,
  private val held: () -> Boolean,
) {
  private var osdTimer: Job? = null
  private var controlsTimer: Job? = null
  private var backgroundTimer: Job? = null
  private var zoomTimer: Job? = null

  fun toggleDisplay() {
    val on = !state.value.osd.always
    keep { it.copy(osdAlwaysOn = on) }
    flashOsd()
  }

  fun setDateStamp(on: Boolean) {
    keep { it.copy(dateStamp = on) }
    flashOsd()
  }

  /**
   * ZOOM is the television's, so it is kept for the next tape. A dead key changes nothing, and fullscreen has no tube
   * to fill.
   */
  fun toggleZoom() {
    val current = state.value
    if (current.chrome.fullscreen || current.zoomKey == PlayerZoomKey.Dead) return
    val on = !current.chrome.zoom
    updateChrome { it.copy(zoom = on, zoomShown = true) }
    keep { it.copy(zoom = on) }
    zoomTimer?.cancel()
    zoomTimer =
      scope.launch {
        delay(ZoomHold)
        updateChrome { it.copy(zoomShown = false) }
      }
  }

  fun flashOsd() {
    showOsd(deck.state.value.transport)
  }

  fun touch() {
    showControls()
    flashOsd()
  }

  fun fullscreen(on: Boolean) {
    updateChrome {
      it.copy(
        fullscreen = on,
        pictureControls = it.pictureControls && !on,
        remote = it.remote && !on,
        zoomShown = it.zoomShown && !on,
      )
    }
    showControls()
  }

  fun showControls() {
    controlsTimer?.cancel()
    updateChrome { it.copy(controlsVisible = true) }
    if (!state.value.chrome.fullscreen) return
    controlsTimer =
      scope.launch {
        delay(ControlsHold)
        if (!held()) updateChrome { it.copy(controlsVisible = false) }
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

  /**
   * Shows the text on every change of mode and clears it, except while the counter races or a search runs.
   */
  fun showOsd(transport: Transport) {
    osdTimer?.cancel()
    updateOsd { it.copy(visible = transport != Transport.Empty) }
    if (transport == Transport.Empty || transport.winding || transport.searching) return
    osdTimer =
      scope.launch {
        delay(OsdHold)
        updateOsd { it.copy(visible = false) }
      }
  }

  private fun keep(change: (AppSettings) -> AppSettings) {
    appScope.launchReporting(Log, "Could not keep a player setting") { settings.update(change) }
  }

  fun foreground() {
    backgroundTimer?.cancel()
    deck.endStandBy()
    feedback.resume()
  }
}
