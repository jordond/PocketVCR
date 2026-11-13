package app.bekindrewind.core.platform.media

import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Keeps copies in memory. Making one finishes at once, replays [script] when a test sets it, or
 * follows [live] when a test sets that to step a copy by hand and close it.
 */
class FakeTapeCopies : TapeCopies {
  val stored = mutableMapOf<TapeId, VideoRef>()
  val made = mutableListOf<TapeId>()
  val deleted = mutableListOf<TapeId>()
  var spared: Set<TapeId>? = null
  var script: List<ExportProgress>? = null
  var live: Channel<ExportProgress>? = null

  /** How many copies are being made now. */
  var making = 0
    private set

  fun copyOf(tape: TapeId): VideoRef = VideoRef.File("copy-${tape.value}.mp4")

  override suspend fun find(tape: TapeId): VideoRef? = stored[tape]

  override fun make(
    tape: TapeId,
    video: VideoRef,
    info: VideoInfo,
  ): Flow<ExportProgress> =
    flow {
      made += tape
      making++
      try {
        val steps = live?.receiveAsFlow() ?: (script ?: listOf(ExportProgress.Finished(copyOf(tape)))).asFlow()
        steps.collect { progress ->
          if (progress is ExportProgress.Finished) stored[tape] = progress.output
          emit(progress)
        }
      } finally {
        making--
      }
    }

  override suspend fun delete(tape: TapeId) {
    deleted += tape
    stored -= tape
  }

  override suspend fun deleteAllExcept(tapes: Set<TapeId>) {
    spared = tapes
    stored.keys.retainAll(tapes)
  }
}
