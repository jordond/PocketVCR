package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.domain.store.loadPrices
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackChoice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds

internal val TrackingHold = 2.seconds
internal val SpeedHold = 2.seconds
private const val TrackingCentre = 0.05f

internal class PlayerLookControls(
  private val scope: CoroutineScope,
  private val deck: Deck,
  private val settings: SettingsRepository,
  private val looks: LookSaver,
  private val state: StateFlow<PlayerModel.State>,
  private val updateLook: ((VhsLook) -> VhsLook) -> Unit,
  private val updateOsd: ((PlayerOsdState) -> PlayerOsdState) -> Unit,
  private val updateStore: ((PlayerStoreState) -> PlayerStoreState) -> Unit,
  private val pictureControls: (Boolean) -> Unit,
  private val membership: MembershipRepository,
  private val analytics: PlayerAnalytics,
  private val openPack: (Pack) -> Unit,
  private val gates: GateRequests,
) {
  private var trackingTimer: Job? = null
  private var speedTimer: Job? = null
  private var pricing: Job? = null

  fun loadPrices() {
    if (pricing != null || !membership.storeOpen) return
    pricing =
      membership
        .loadPrices()
        .onEach { prices -> updateStore { it.copy(prices = prices.shown) } }
        .launchIn(scope)
  }

  fun setWear(wear: Float) {
    analytics.wearMoved()
    changeLook { it.copy(wear = wear.coerceIn(0f, 1f)) }
  }

  fun setTapeSpeed(speed: TapeSpeed) {
    analytics.speedMoved()
    if (changeLook { it.copy(tapeSpeed = speed) }) flashSpeed()
  }

  /**
   * Settles on centre when let go close to it, because centre is the one clean place.
   */
  fun setTracking(tracking: Float) {
    analytics.trackingMoved()
    val held = tracking.coerceIn(-1f, 1f)
    changeLook { it.copy(tracking = if (abs(held) < TrackingCentre) VhsLook.CenteredTracking else held) }
    trackingTimer?.cancel()
    updateOsd { it.copy(trackingShown = true) }
    trackingTimer =
      scope.launch {
        delay(TrackingHold)
        updateOsd { it.copy(trackingShown = false) }
      }
  }

  fun setShape(shape: PictureShape) {
    analytics.shapeMoved()
    changeLook { it.copy(shape = shape) }
  }

  fun setFormat(format: TapeFormat) {
    analytics.formatMoved()
    val choice = state.value.formats.firstOrNull { it.value == format } ?: return
    if (choice.usable) changeLook { it.copy(format = format) } else leaveFor(choice, format.pack)
  }

  /**
   * Changes the deck for every tape, as the settings do. A deck that is not owned opens its pack's page, or the
   * members' gate for a members' deck.
   */
  fun setDeck(deck: DeckStyle) {
    val choice = state.value.decks.firstOrNull { it.value == deck } ?: return
    analytics.deckChanged(deck, owned = choice.usable)
    if (choice.usable) {
      scope.launch { settings.update { it.copy(deckStyle = deck) } }
    } else {
      leaveFor(choice, deck.pack)
    }
  }

  private fun leaveFor(
    choice: PackChoice<*>,
    pack: Pack,
  ) {
    pictureControls(false)
    if (choice.membersOnly) gates.request(Gate.MembersPack) else openPack(pack)
  }

  fun setTvGlass(on: Boolean) {
    analytics.glassMoved()
    changeLook { it.copy(tvGlass = on) }
  }

  fun setTapeHiss(on: Boolean) {
    analytics.hissMoved()
    changeLook { it.copy(tapeHiss = on) }
  }

  /**
   * Back to the look settings give a new tape. The seed stays, so the tape keeps its own noise,
   * and so does the format, which is the kind of tape and not a setting of it.
   */
  fun reset() {
    analytics.lookReset()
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
    updateOsd { it.copy(speedShown = true) }
    speedTimer =
      scope.launch {
        delay(SpeedHold)
        updateOsd { it.copy(speedShown = false) }
      }
  }

  private fun changeLook(change: (VhsLook) -> VhsLook): Boolean {
    val look = change(state.value.look)
    if (look == state.value.look) return false
    updateLook { look }
    deck.setLook(look)
    looks.change(look)
    return true
  }
}
