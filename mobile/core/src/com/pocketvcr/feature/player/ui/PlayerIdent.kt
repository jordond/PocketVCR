package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.model.deck.Transport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

/**
 * Keeps the logo's time, so a rebuilt screen, a change of layout or fullscreen neither restarts the logo nor leaves the
 * tape held. The tape plays only if the deck is still stopped at its start and the player is still [live].
 */
internal class PlayerIdent(
  private val scope: CoroutineScope,
  private val deck: Deck,
  private val state: StateFlow<PlayerModel.State>,
  private val updateLoad: ((PlayerLoadState) -> PlayerLoadState) -> Unit,
  private val timeSource: TimeSource.WithComparableMarks,
  private val live: () -> Boolean,
) {
  private var running: Job? = null

  init {
    scope.launch {
      deck.state.collect { if (it.transport != Transport.Stopped) end() }
    }
  }

  fun begin() {
    running?.cancel()
    updateLoad { it.copy(ident = TapeIdent.Logo, identStartedAt = null) }
    running =
      scope.launch {
        state.first { it.load.takeover == null }
        updateLoad { it.copy(identStartedAt = timeSource.markNow()) }
        delay(IdentLength)
        play()
      }
  }

  fun skip() {
    if (state.value.load.ident != TapeIdent.Logo) return
    running?.cancel()
    play()
  }

  /**
   * Ends the logo and plays nothing, as for a key, fullscreen or leaving. The cut, once under way, runs out.
   */
  fun end() {
    if (state.value.load.ident != TapeIdent.Logo) return
    running?.cancel()
    running = null
    updateLoad { it.copy(ident = TapeIdent.None, identStartedAt = null) }
  }

  private fun play() {
    val atStart = deck.state.value.transport == Transport.Stopped
    if (!atStart || !live() || state.value.load.failed) {
      end()
      return
    }
    updateLoad {
      it.copy(ident = TapeIdent.Cut, identStartedAt = it.identStartedAt ?: timeSource.markNow() - IdentLength)
    }
    deck.play()
    running =
      scope.launch {
        delay(CutLength)
        updateLoad { it.copy(ident = TapeIdent.None, identStartedAt = null) }
      }
  }
}
