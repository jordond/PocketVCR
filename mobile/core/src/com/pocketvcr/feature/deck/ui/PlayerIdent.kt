package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.Transport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

/**
 * The rewind logo at the head of a tape, for [PlayerModel]. It keeps the time, so the
 * television only draws it: a screen that is built again, a change of layout or fullscreen neither
 * restarts the logo nor leaves the tape held.
 *
 * [begin] shows the logo while the deck holds the tape at its start. The logo's clock starts once
 * the takeover has gone ([PlayerModel.State.identStartedAt]), and after [IdentLength] the tape plays
 * under the cut, which lasts [CutLength]. The tape plays only if the deck is still stopped at its
 * start and the player is still [live]. Anything that moves the deck ends the logo with nothing
 * played, as [end] does.
 */
internal class PlayerIdent(
  private val scope: CoroutineScope,
  private val deck: Deck,
  private val state: StateFlow<PlayerModel.State>,
  private val update: ((PlayerModel.State) -> PlayerModel.State) -> Unit,
  private val timeSource: TimeSource.WithComparableMarks,
  private val live: () -> Boolean,
) {
  private var running: Job? = null

  init {
    scope.launch {
      deck.state.collect { if (it.transport != Transport.Stopped) end() }
    }
  }

  /** Shows the logo, and plays the tape once it has played. */
  fun begin() {
    running?.cancel()
    update { it.copy(ident = TapeIdent.Logo, identStartedAt = null) }
    running =
      scope.launch {
        state.first { it.takeover == null }
        update { it.copy(identStartedAt = timeSource.markNow()) }
        delay(IdentLength)
        play()
      }
  }

  /** Plays the tape now, as when motion is reduced and the logo is not drawn. */
  fun skip() {
    if (state.value.ident != TapeIdent.Logo) return
    running?.cancel()
    play()
  }

  /** Ends the logo and plays nothing, as for a key, fullscreen or leaving. The cut, once under way, runs out. */
  fun end() {
    if (state.value.ident != TapeIdent.Logo) return
    running?.cancel()
    running = null
    update { it.copy(ident = TapeIdent.None, identStartedAt = null) }
  }

  private fun play() {
    val atStart = deck.state.value.transport == Transport.Stopped
    if (!atStart || !live() || state.value.failed) {
      end()
      return
    }
    update {
      it.copy(ident = TapeIdent.Cut, identStartedAt = it.identStartedAt ?: timeSource.markNow() - IdentLength)
    }
    deck.play()
    running =
      scope.launch {
        delay(CutLength)
        update { it.copy(ident = TapeIdent.None, identStartedAt = null) }
      }
  }
}
