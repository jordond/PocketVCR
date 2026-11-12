package app.bekindrewind.feature.library.ui.label

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.Sleeve
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.TapeRepository
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Names a tape, or puts it back on its date (screens.md section 8, D42). */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class LabelMakerModel(
  private val repository: TapeRepository,
) : UiStateViewModel<LabelMakerModel.State, LabelMakerModel.Event>(State()) {
  private var opened = false

  /** Starts on the tape [id]. Only the first call has an effect. */
  fun open(id: TapeId) {
    if (opened) return
    opened = true
    viewModelScope.launch {
      repository.tape(id).collect { tape ->
        when {
          tape == null -> {
            emit(Event.Close)
          }
          state.value.tape == null -> {
            updateState {
              it.copy(
                tape = tape,
                name = tape.name.orEmpty(),
                sleeve = tape.sleeve,
              )
            }
          }
        }
      }
    }
  }

  fun setName(name: String) {
    if (state.value.tape == null) return
    updateState { it.copy(name = name.take(MaxNameLength)) }
  }

  fun setSleeve(sleeve: Sleeve) {
    if (state.value.tape == null) return
    updateState { it.copy(sleeve = sleeve) }
  }

  fun save() {
    if (state.value.changed) {
      store(
        state.value.name
          .trim()
          .ifEmpty { null },
      )
    }
  }

  fun useTheDate() = store(null)

  private fun store(name: String?) {
    val tape = state.value.tape ?: return
    val sleeve = state.value.sleeve
    if (state.value.saving) return
    updateState { it.copy(saving = true) }
    viewModelScope.launch {
      try {
        repository.rename(tape.id, name)
        repository.setSleeve(tape.id, sleeve)
        emit(Event.Saved)
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        emit(Event.Failed)
      } finally {
        updateState { it.copy(saving = false) }
      }
    }
  }

  @Immutable
  internal data class State(
    /** The tape as it was when the screen opened. Null until it has been read. */
    val tape: Tape? = null,
    val name: String = "",
    val sleeve: Sleeve = Sleeve.Magenta,
    val saving: Boolean = false,
  ) {
    val loaded: Boolean
      get() = tape != null

    val changed: Boolean
      get() = tape != null && (name.trim() != tape.name.orEmpty() || sleeve != tape.sleeve)
  }

  internal sealed interface Event {
    data object Saved : Event

    data object Failed : Event

    data object Close : Event
  }

  companion object {
    const val MaxNameLength = 40
  }
}
