package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.domain.deck.DeckState
import com.pocketvcr.core.domain.deck.DeckTimings
import com.pocketvcr.core.domain.deck.Direction
import com.pocketvcr.core.domain.deck.Settle
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.platform.media.TapePlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Picture search: going into it, changing its speed, and leaving it for play. */
internal class DeckSearch(
  private val player: TapePlayer,
  private val state: MutableStateFlow<DeckState>,
  private val settle: DeckSettle,
  private val timings: DeckTimings,
  private val become: (Transport) -> Unit,
  private val emit: (DeckEvent) -> Unit,
) {
  suspend fun enter(direction: Direction) {
    val rate = direction.sign * timings.searchRate
    player.beginShuttle(rate)
    state.update {
      it.copy(
        transport = if (direction == Direction.Forward) Transport.Cue else Transport.Review,
        searchRate = rate,
      )
    }
    emit(DeckEvent.SearchStarted(direction))
    settle.hold(Settle.Search, timings.searchSettle)
  }

  fun hold(held: Boolean) {
    val direction = if (state.value.transport == Transport.Cue) Direction.Forward else Direction.Backward
    val rate = direction.sign * if (held) timings.heldSearchRate else timings.searchRate
    player.beginShuttle(rate)
    state.update { it.copy(searchRate = rate) }
  }

  suspend fun leave() {
    player.play()
    become(Transport.Playing)
    emit(DeckEvent.SearchEnded)
    settle.hold(Settle.Search, timings.searchSettle)
  }
}
