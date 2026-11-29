package com.pocketvcr.core.domain.deck.transport

import com.pocketvcr.core.model.deck.DeckDirection
import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.model.deck.DeckState
import com.pocketvcr.core.model.deck.DeckTimings
import com.pocketvcr.core.model.deck.ServoSettle
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.platform.media.TapePlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal class DeckSearch(
  private val player: TapePlayer,
  private val state: MutableStateFlow<DeckState>,
  private val settle: DeckSettle,
  private val timings: DeckTimings,
  private val become: (Transport) -> Unit,
  private val emit: (DeckEvent) -> Unit,
) {
  suspend fun enter(direction: DeckDirection) {
    val rate = direction.sign * timings.searchRate
    player.beginShuttle(rate)
    state.update {
      it.copy(
        transport = if (direction == DeckDirection.Forward) Transport.Cue else Transport.Review,
        searchRate = rate,
      )
    }
    emit(DeckEvent.SearchStarted(direction))
    settle.hold(ServoSettle.Search, timings.searchSettle)
  }

  fun hold(held: Boolean) {
    val direction = if (state.value.transport == Transport.Cue) DeckDirection.Forward else DeckDirection.Backward
    val rate = direction.sign * if (held) timings.heldSearchRate else timings.searchRate
    player.beginShuttle(rate)
    state.update { it.copy(searchRate = rate) }
  }

  suspend fun leave() {
    player.play()
    become(Transport.Playing)
    emit(DeckEvent.SearchEnded)
    settle.hold(ServoSettle.Search, timings.searchSettle)
  }
}

internal val DeckDirection.sign: Float
  get() = if (this == DeckDirection.Forward) 1f else -1f
