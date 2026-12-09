package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.data.tape.ShelfNotices
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.prepare.BatchEnding
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.shelf.ShelfNotice
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private class NotShelved(
  val outcome: AddTapeOutcome,
) : Exception()

/**
 * Hands the add to the queue, as an add of several is ([PrepareParts.add]), so a video whose copy or download fails is
 * taken off with the tape it made, and a stop by the system or by the cover's Cancel leaves the tape on the shelf. A
 * video that is already a tape, or that is not stored, never reaches the queue. Watches the preparing from [scope],
 * the app's, as it outlives the screen that added the tape.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultShelveVideo(
  private val addTape: AddTape,
  private val prepare: PrepareParts,
  private val notices: ShelfNotices,
  private val scope: CoroutineScope,
  private val counter: TapeCounter,
) : ShelveVideo {
  override suspend fun invoke(
    video: VideoRef,
    reuse: TapeReuse,
    label: NewLabel?,
  ): AddTapeOutcome {
    var added: AddTapeOutcome.Added? = null
    val batch =
      try {
        prepare.add(null) {
          when (val outcome = addTape(video, reuse, label)) {
            is AddTapeOutcome.Added -> {
              added = outcome
              outcome.tape.id
            }
            is AddTapeOutcome.Existing, AddTapeOutcome.Unreadable, AddTapeOutcome.ShelfFull -> {
              throw NotShelved(outcome)
            }
          }
        }
      } catch (notShelved: NotShelved) {
        return notShelved.outcome
      }
    val shelved = checkNotNull(added) { "The queue's add returned without storing the tape" }
    batch?.let(::tellWhenLost)
    counter.added(shelved.tape.id, parts = null, created = true)
    return shelved
  }

  /**
   * Leaves the shelf to say that a video could not be made ready, which takes the tape off: the tape is on the shelf by
   * now with nobody watching its preparing.
   */
  private fun tellWhenLost(batch: PrepareBatch) {
    scope.launch {
      val result = prepare.results.first { it.batch == batch }
      if (result.ending != BatchEnding.Undone &&
        result.failed.isNotEmpty()
      ) {
        notices.post(ShelfNotice.VideoCouldNotBePlayed)
      }
    }
  }
}
