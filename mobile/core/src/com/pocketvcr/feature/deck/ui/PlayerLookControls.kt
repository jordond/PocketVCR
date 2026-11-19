package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.TapeSound
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.store.Pack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds

internal val TrackingHold = 2.seconds
internal val SpeedHold = 2.seconds
private const val TrackingCentre = 0.05f

/** What the picture controls change in the tape's look, and what each change shows on the display. */
internal class PlayerLookControls(
  private val scope: CoroutineScope,
  private val deck: Deck,
  private val settings: SettingsRepository,
  private val looks: LookSaver,
  private val state: StateFlow<PlayerModel.State>,
  private val update: ((PlayerModel.State) -> PlayerModel.State) -> Unit,
  private val pictureControls: (Boolean) -> Unit,
  private val membership: MembershipRepository,
  private val askGate: (Gate) -> Unit,
  private val openPack: (Pack) -> Unit,
) {
  private var trackingTimer: Job? = null
  private var speedTimer: Job? = null
  private var pricing: Job? = null

  /** The prices on the formats that are sold, asked for once, when the controls first open. */
  fun loadPrices() {
    if (pricing != null || !membership.storeOpen) return
    update { it.copy(prices = membership.knownPrices) }
    pricing =
      scope.launch {
        val prices = membership.prices()
        update { it.copy(prices = prices) }
      }
  }

  fun setWear(wear: Float) {
    changeLook { it.copy(wear = wear.coerceIn(0f, 1f)) }
  }

  /** The new speed shows alone in the corner of the picture for a moment, without the rest of the display. */
  fun setTapeSpeed(speed: TapeSpeed) {
    if (changeLook { it.copy(tapeSpeed = speed) }) flashSpeed()
  }

  /**
   * The control settles on centre when it is let go close to it, because centre is the one clean
   * place. While it moves, the on-screen display shows where it is.
   */
  fun setTracking(tracking: Float) {
    val held = tracking.coerceIn(-1f, 1f)
    changeLook { it.copy(tracking = if (abs(held) < TrackingCentre) VhsLook.CenteredTracking else held) }
    trackingTimer?.cancel()
    update { it.copy(trackingShown = true) }
    trackingTimer =
      scope.launch {
        delay(TrackingHold)
        update { it.copy(trackingShown = false) }
      }
  }

  /** The gate's sheet takes the place of the picture controls, since the two are never up together. */
  fun setShape(shape: PictureShape) {
    if (shape in state.value.lockedShapes) {
      pictureControls(false)
      askGate(Gate.Shape)
      return
    }
    changeLook { it.copy(shape = shape) }
  }

  /** A format that is not owned is not put on the tape: its pack's page is where it is seen. */
  fun setFormat(format: TapeFormat) {
    val choice = state.value.formats.firstOrNull { it.value == format } ?: return
    if (choice.usable) {
      changeLook { it.copy(format = format) }
    } else {
      pictureControls(false)
      openPack(format.pack)
    }
  }

  fun setSound(sound: TapeSound) {
    changeLook { it.copy(sound = sound) }
  }

  fun setTvGlass(on: Boolean) {
    changeLook { it.copy(tvGlass = on) }
  }

  /**
   * Back to the look settings give a new tape. The seed stays, so the tape keeps its own noise,
   * and so does the format, which is the kind of tape and not a setting of it.
   */
  fun reset() {
    val speed = state.value.look.tapeSpeed
    changeLook {
      settings.settings.value
        .defaultLook(seed = it.seed)
        .copy(format = it.format)
    }
    if (state.value.look.tapeSpeed != speed) flashSpeed()
  }

  private fun flashSpeed() {
    speedTimer?.cancel()
    update { it.copy(speedShown = true) }
    speedTimer =
      scope.launch {
        delay(SpeedHold)
        update { it.copy(speedShown = false) }
      }
  }

  private fun changeLook(change: (VhsLook) -> VhsLook): Boolean {
    val look = change(state.value.look)
    if (look == state.value.look) return false
    update { it.copy(look = look) }
    deck.setLook(look)
    looks.change(look)
    return true
  }
}
