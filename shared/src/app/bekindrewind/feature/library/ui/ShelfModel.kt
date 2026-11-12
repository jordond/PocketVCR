package app.bekindrewind.feature.library.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.TapeRepository
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.core.platform.media.VideoProber
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/** The shelf (screens.md section 3): the tapes that are stored, and where a new one starts. */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class ShelfModel(
  private val repository: TapeRepository,
  private val prober: VideoProber,
) : UiStateViewModel<ShelfModel.State, ShelfModel.Event>(State()) {
  private var loading: Job? = null

  init {
    viewModelScope.launch { repository.sweep() }
    load()
  }

  fun retry() = load()

  /**
   * Puts [video] on the shelf and plays it. A video that cannot be read is not kept, and is still
   * handed to the player, which is where the failure is explained.
   */
  fun add(video: VideoRef) {
    viewModelScope.launch {
      val outcome = prober.probe(video)
      if (outcome is ProbeOutcome.Playable) repository.add(video, outcome.info.duration)
      emit(Event.Play(video))
    }
  }

  fun play(id: TapeId) {
    val tape = tape(id) ?: return
    closeActions()
    emit(Event.Play(tape.video))
  }

  fun openActions(id: TapeId) {
    updateState { it.copy(actionsFor = tape(id)) }
  }

  fun closeActions() {
    updateState { it.copy(actionsFor = null) }
  }

  /** Takes effect at once. The screen offers to undo it, which is [restore]. */
  fun remove(id: TapeId) {
    val tape = tape(id) ?: return
    closeActions()
    viewModelScope.launch {
      repository.remove(id)
      emit(Event.Removed(tape))
    }
  }

  fun restore(tape: Tape) {
    viewModelScope.launch { repository.restore(tape) }
  }

  /** The offer to undo a removal closed, so [tape] cannot come back. */
  fun discard(tape: Tape) {
    viewModelScope.launch { repository.discard(tape) }
  }

  private fun tape(id: TapeId): Tape? = state.value.tapes.firstOrNull { it.id == id }

  private fun load() {
    loading?.cancel()
    updateState { it.copy(phase = Phase.Loading, slow = false) }
    loading =
      viewModelScope.launch {
        launch {
          delay(SpinnerDelay)
          updateState { it.copy(slow = true) }
        }
        repository.tapes
          .catch { updateState { it.copy(phase = Phase.Failed) } }
          .collect { tapes ->
            updateState { state ->
              state.copy(
                phase = Phase.Loaded,
                tapes = tapes,
                actionsFor = state.actionsFor?.let { open -> tapes.firstOrNull { it.id == open.id } },
              )
            }
          }
      }
  }

  internal enum class Phase { Loading, Loaded, Failed }

  @Immutable
  internal data class State(
    val phase: Phase = Phase.Loading,
    /** Loading has gone on long enough to say so. */
    val slow: Boolean = false,
    val tapes: List<Tape> = emptyList(),
    val actionsFor: Tape? = null,
  ) {
    val spinner: Boolean
      get() = phase == Phase.Loading && slow
  }

  internal sealed interface Event {
    data class Play(
      val video: VideoRef,
    ) : Event

    data class Removed(
      val tape: Tape,
    ) : Event
  }

  companion object {
    val SpinnerDelay = 300.milliseconds
  }
}
