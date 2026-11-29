package com.pocketvcr.core.domain.deck.transport

import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.model.deck.DeckPhase
import com.pocketvcr.core.model.deck.DeckState
import com.pocketvcr.core.model.deck.DeckTimings
import com.pocketvcr.core.model.deck.MechanismStep
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.marks
import com.pocketvcr.core.platform.media.TapePlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration

internal class DeckMechanism(
  private val player: TapePlayer,
  private val scope: CoroutineScope,
  private val state: MutableStateFlow<DeckState>,
  private val timings: DeckTimings,
  private val winder: DeckWinder,
  private val become: (Transport, DeckPhase?) -> Unit,
  private val emit: (DeckEvent) -> Unit,
) {
  /**
   * Leaves the tape stopped at its mark. True once it is threaded.
   */
  suspend fun insert(command: DeckCommand.Insert): Boolean {
    if (state.value.transport != Transport.Empty) {
      command.done.complete(MediaError.Busy)
      return false
    }
    become(Transport.Loading, DeckPhase(MechanismStep.Seating, timings.loadSeat))
    emit(DeckEvent.Inserted)
    val loading = scope.async { player.load(command.parts, command.frame, command.look) }
    delay(timings.loadLand)
    emit(DeckEvent.Landed)
    delay(timings.loadSeat - timings.loadLand)
    if (!loading.isCompleted || loading.await() == null) {
      enter(DeckPhase(MechanismStep.Threading, timings.loadThread))
      emit(DeckEvent.Seated)
      delay(timings.loadThread)
    }
    loading.await()?.let { error ->
      state.value = DeckState()
      emit(DeckEvent.Failed(error))
      command.done.complete(error)
      return false
    }
    val duration = player.state.value.duration ?: Duration.ZERO
    val marks =
      command.parts
        .map { it.part }
        .marks()
        .within(duration)
    val start = marks.getOrElse(command.startAt) { Duration.ZERO }
    if (start > Duration.ZERO) player.seekTo(start)
    state.value =
      DeckState(
        transport = Transport.Stopped,
        counter = start,
        duration = duration,
        marks = marks,
        pending = state.value.pending,
      )
    emit(DeckEvent.Threaded)
    command.done.complete(null)
    return true
  }

  /**
   * Rewinds first, on a deck that has let go of the tape.
   */
  suspend fun eject(command: DeckCommand.Eject) {
    if (state.value.transport != Transport.Empty) {
      winder.rewindForEject()
      become(Transport.Ejecting, DeckPhase(MechanismStep.Unthreading, timings.ejectUnthread))
      emit(DeckEvent.EjectStarted)
      delay(timings.ejectUnthread)
      enter(DeckPhase(MechanismStep.Unseating, timings.ejectUnseat))
      delay(timings.ejectUnseat)
      player.unload()
      state.value = DeckState()
      emit(DeckEvent.Ejected)
    }
    command.done.complete(Unit)
    command.alsoDone.forEach { it.complete(Unit) }
  }

  private fun enter(phase: DeckPhase) = state.update { it.copy(phase = phase) }
}
