package com.pocketvcr.feature.counter.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.ShelveVideo
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLabels
import com.pocketvcr.core.domain.tape.VideoRef
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.launch

/**
 * The counter: one button that picks a video. The video is made into a tape as the shelf
 * makes one, and the screen tapes it into the deck and plays it. Nothing is kept on
 * a shelf: on web the deck holds the one tape there is.
 */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class CounterModel(
  private val shelveVideo: ShelveVideo,
  private val labels: TapeLabels,
) : UiStateViewModel<CounterModel.State, CounterModel.Event>(State()) {
  /**
   * Makes the first of [videos] into a tape. The picker is held to one, so there are no others; a
   * video that is already the tape plays at once, and one that cannot be read is said.
   */
  fun picked(videos: List<VideoRef>) {
    val video = videos.firstOrNull() ?: return
    if (state.value.adding) return
    updateState { it.copy(adding = true) }
    viewModelScope.launch {
      val event =
        when (val outcome = shelveVideo(video)) {
          is AddTapeOutcome.Added -> Event.Made(outcome.tape, labels.picture(outcome.tape))
          is AddTapeOutcome.Existing -> Event.Play(outcome.tape.id)
          // A guest's shelf is never full on web, which keeps one tape; nothing is sold to make room.
          AddTapeOutcome.Unreadable, AddTapeOutcome.ShelfFull -> Event.Unreadable
        }
      updateState { it.copy(adding = false) }
      emit(event)
    }
  }

  @Immutable
  internal data class State(
    /** A picked video is being made into a tape, so the button waits. */
    val adding: Boolean = false,
  )

  internal sealed interface Event {
    /** A tape was made for the picked video, to be taped into the deck with its label's [picture]. */
    data class Made(
      val tape: Tape,
      val picture: ImageBitmap?,
    ) : Event

    /** The picked video is already the tape. */
    data class Play(
      val tape: TapeId,
    ) : Event

    data object Unreadable : Event
  }
}
