package com.pocketvcr.feature.counter.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.add.ShelveVideo
import com.pocketvcr.core.domain.tape.sleeve.TapeLabels
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.launch

/**
 * Web keeps no shelf: the deck holds the one tape there is.
 */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class CounterModel(
  private val shelveVideo: ShelveVideo,
  private val labels: TapeLabels,
) : UiStateViewModel<CounterModel.State, CounterModel.Event>(State()) {
  fun picked(videos: List<VideoRef>) {
    // The picker is held to one video.
    val video = videos.firstOrNull() ?: return
    if (state.value.adding) return
    updateState { it.copy(adding = true) }
    viewModelScope.launch {
      val event =
        when (val outcome = shelveVideo(video)) {
          is AddTapeOutcome.Added -> Event.Made(outcome.tape, labels.picture(outcome.tape))
          is AddTapeOutcome.Existing -> Event.Play(outcome.tape.id)
          // A guest's shelf is never full on web, which keeps one tape. Nothing is sold to make room.
          AddTapeOutcome.Unreadable, AddTapeOutcome.ShelfFull -> Event.Unreadable
        }
      updateState { it.copy(adding = false) }
      emit(event)
    }
  }

  @Immutable
  internal data class State(
    val adding: Boolean = false,
  )

  internal sealed interface Event {
    data class Made(
      val tape: Tape,
      val picture: ImageBitmap?,
    ) : Event

    data class Play(
      val tape: TapeId,
    ) : Event

    data object Unreadable : Event
  }
}
