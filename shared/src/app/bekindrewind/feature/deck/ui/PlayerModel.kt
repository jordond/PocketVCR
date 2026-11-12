package app.bekindrewind.feature.deck.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckSessionFactory
import app.bekindrewind.core.domain.deck.DeckSettings
import app.bekindrewind.core.domain.deck.DeckState
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.core.platform.media.TapePlayer
import app.bekindrewind.core.platform.media.VideoProber
import app.bekindrewind.ui.components.TransportButton
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Plays one video on the deck. It owns the deck session, so the player outlives recomposition and
 * a configuration change, and it only ever drives the deck: the player is handed to the screen
 * for its picture and nothing else.
 */
internal class PlayerModel(
  private val video: VideoRef,
  private val prober: VideoProber,
  sessions: DeckSessionFactory,
  private val settings: () -> DeckSettings = { DeckSettings() },
  private val look: VhsLook = VhsLook(),
) : UiStateViewModel<PlayerModel.State, PlayerModel.Event>(State(tapeSpeed = look.tapeSpeed)) {
  private val session = sessions.open(viewModelScope)
  private val deck = session.deck
  private var osdTimer: Job? = null
  private var hold: SearchHold? = null
  private var leaveSearchOnceItBegins = false
  private var leaving = false
  private var closed = false

  val picture: TapePlayer
    get() = session.picture

  init {
    deck.state.mergeState { state, deck ->
      state.copy(
        transport = deck.transport,
        counter = deck.counter.inWholeSeconds.seconds,
        pending = deck.pending,
        rewindReminder = deck.restsAtTheEnd && !settings().autoRewind,
      )
    }
    viewModelScope.launch {
      deck.state
        .map { it.transport }
        .distinctUntilChanged()
        .collect(::onTransport)
    }
    viewModelScope.launch {
      deck.events.collect { event ->
        if (event is DeckEvent.Failed) updateState { it.copy(failed = true) }
      }
    }
    load()
  }

  fun press(button: TransportButton) {
    when (button) {
      TransportButton.Play -> deck.play()
      TransportButton.Pause -> deck.pause()
      TransportButton.Stop -> deck.stop()
      TransportButton.FastForward -> deck.fastForward()
      TransportButton.Rewind -> deck.rewind()
    }
  }

  /**
   * A held rewind or fast forward searches at the faster speed. A hold that began the search ends
   * it when let go, and a hold on a search that was already running drops back to its speed.
   */
  fun hold(
    button: TransportButton,
    held: Boolean,
  ) {
    if (held) {
      val searching = deck.state.value.transport == button.search
      hold = SearchHold(beganSearch = !searching)
      leaveSearchOnceItBegins = false
      if (searching) deck.holdSearch(true) else press(button)
      return
    }
    val ended = hold ?: return
    hold = null
    val now = deck.state.value
    when {
      !now.transport.searching -> leaveSearchOnceItBegins = ended.beganSearch && now.pending.shuttles
      ended.beganSearch -> deck.releaseSearch()
      else -> deck.holdSearch(false)
    }
  }

  fun retry() {
    updateState { it.copy(failed = false) }
    if (deck.state.value.transport == Transport.Empty) load() else deck.play()
  }

  /** The app left the foreground. The deck comes back paused and not stopped. */
  fun background() {
    val transport = deck.state.value.transport
    if (transport == Transport.Playing || transport.searching) deck.pause()
  }

  fun eject() {
    if (leaving) return
    leaving = true
    viewModelScope.launch {
      deck.eject()
      close()
      emit(Event.Ejected)
    }
  }

  override fun onCleared() {
    close()
  }

  private fun load() {
    viewModelScope.launch {
      val playable = prober.probe(video) is ProbeOutcome.Playable
      val error = if (playable) deck.insert(video, look) else null
      if (!playable || error != null) updateState { it.copy(failed = true) }
    }
  }

  private fun onTransport(transport: Transport) {
    if (transport.searching) {
      when {
        hold != null -> deck.holdSearch(true)
        leaveSearchOnceItBegins -> deck.releaseSearch()
      }
    }
    leaveSearchOnceItBegins = false
    showOsd(transport)
  }

  /** The text shows on every change of mode and clears, except while the counter races. */
  private fun showOsd(transport: Transport) {
    osdTimer?.cancel()
    updateState { it.copy(osdVisible = transport != Transport.Empty) }
    if (transport == Transport.Empty || transport.winding) return
    osdTimer =
      viewModelScope.launch {
        delay(OsdHold)
        updateState { it.copy(osdVisible = false) }
      }
  }

  private fun close() {
    if (closed) return
    closed = true
    session.close()
  }

  private class SearchHold(
    val beganSearch: Boolean,
  )

  @Immutable
  internal data class State(
    val transport: Transport = Transport.Empty,
    /** In whole seconds, so the screen is redrawn once a second and not on every tick. */
    val counter: Duration = Duration.ZERO,
    val tapeSpeed: TapeSpeed = TapeSpeed.SP,
    val osdVisible: Boolean = false,
    val pending: DeckButton? = null,
    val failed: Boolean = false,
    val rewindReminder: Boolean = false,
  )

  internal sealed interface Event {
    data object Ejected : Event
  }

  companion object {
    val OsdHold = 4.seconds
  }
}

private val TransportButton.search: Transport?
  get() =
    when (this) {
      TransportButton.FastForward -> Transport.Cue
      TransportButton.Rewind -> Transport.Review
      TransportButton.Play, TransportButton.Pause, TransportButton.Stop -> null
    }

private val DeckButton?.shuttles: Boolean
  get() = this == DeckButton.FastForward || this == DeckButton.Rewind

private val DeckState.restsAtTheEnd: Boolean
  get() = transport == Transport.Stopped && duration > Duration.ZERO && counter >= duration
