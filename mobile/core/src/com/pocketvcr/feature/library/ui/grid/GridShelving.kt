package com.pocketvcr.feature.library.ui.grid

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.tape.add.ShelveVideo
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.State
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

private val Log = Logger.withTag("GridShelving")

internal class GridShelving(
  private val shelveVideo: ShelveVideo,
  private val scope: CoroutineScope,
  private val state: StateFlow<State>,
  private val updateState: ((State) -> State) -> Unit,
  private val emit: (Event) -> Unit,
) {
  /**
   * Makes [video] into a tape named with [label]. With [reuse] a video that is a tape already plays
   * that tape instead. [State.adding] and [State.opening] are cleared however it ended.
   */
  fun shelve(
    video: VideoRef,
    reuse: TapeReuse = TapeReuse.Reuse,
    label: NewLabel? = null,
  ) {
    // A video that could not be made into a tape is said as one that cannot be read, which also takes the taping back.
    scope.launchReporting(Log, "Could not make a tape of a video", onFailure = { emit(Event.Unreadable) }) {
      val event =
        try {
          shelveVideo(video, reuse, label).event
        } finally {
          updateState { it.copy(adding = false, opening = null) }
        }
      emit(event)
    }
  }
}
