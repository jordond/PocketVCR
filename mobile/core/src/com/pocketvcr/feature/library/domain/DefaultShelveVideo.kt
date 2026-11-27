package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.AddTape
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.PrepareBatch
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.ShelfNotice
import com.pocketvcr.core.domain.tape.ShelfNotices
import com.pocketvcr.core.domain.tape.ShelveVideo
import com.pocketvcr.core.domain.tape.TapeReuse
import com.pocketvcr.core.domain.tape.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private class NotShelved(
  val outcome: AddTapeOutcome,
) : Exception()

/**
 * The add is the queue's, as an add of several is ([PrepareParts.add]), so a video whose copy or
 * download fails is taken off with the tape it made, and a stop by the system or by the
 * cover's Cancel leaves the tape on the shelf. A video that is already a tape, or that is not
 * stored, never reaches the queue.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultShelveVideo(
  private val addTape: AddTape,
  private val prepare: PrepareParts,
  private val notices: ShelfNotices,
  /** The app's scope, as the tape's preparing outlives the screen that added it. */
  private val scope: CoroutineScope,
  private val counter: TapeCounter,
) : ShelveVideo {
  override suspend fun invoke(
    video: VideoRef,
    reuse: TapeReuse,
  ): AddTapeOutcome {
    var added: AddTapeOutcome.Added? = null
    val batch =
      try {
        prepare.add(null) {
          when (val outcome = addTape(video, reuse)) {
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
   * The tape is on the shelf by now with nobody watching its preparing, so a video that could not
   * be made ready, which takes the tape off, is the shelf's to say.
   */
  private fun tellWhenLost(batch: PrepareBatch) {
    scope.launch {
      val result = prepare.results.first { it.batch == batch }
      if (!result.undone && result.failed.isNotEmpty()) notices.post(ShelfNotice.VideoCouldNotBePlayed)
    }
  }
}
