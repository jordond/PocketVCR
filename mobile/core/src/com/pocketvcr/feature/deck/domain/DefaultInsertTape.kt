package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.InsertResult
import com.pocketvcr.core.domain.deck.InsertStep
import com.pocketvcr.core.domain.deck.InsertTape
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.SettleFrame
import com.pocketvcr.core.domain.tape.SourceParts
import com.pocketvcr.core.domain.tape.SourcedTape
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeRepository
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultInsertTape(
  private val repository: TapeRepository,
  private val sources: SourceParts,
  private val settleFrame: SettleFrame,
  private val appScope: CoroutineScope,
) : InsertTape {
  override suspend fun invoke(
    tape: Tape,
    deck: Deck,
    startAt: PartId?,
    look: () -> VhsLook,
    holdPlay: Boolean,
    step: (InsertStep) -> Unit,
  ): InsertResult {
    val sourced = sources(tape) { step(InsertStep.Waiting(it)) }
    // A copy stopped by the caller's leaving comes back as a result and not as a cancellation.
    currentCoroutineContext().ensureActive()
    return when (sourced) {
      is SourcedTape.Failed -> {
        if (sourced.error == MediaError.Interrupted) InsertResult.Interrupted else InsertResult.Failed(sourced.error)
      }
      is SourcedTape.Ready -> {
        step(InsertStep.Sourced(sourced))
        val frame = settled(tape, sourced)
        step(InsertStep.Framed(frame))
        val first = startAt?.let { at -> sourced.parts.indexOfFirst { it.part.id == at } } ?: 0
        val error = deck.insert(sourced.parts, frame, look(), startAt = first.coerceAtLeast(0), holdPlay = holdPlay)
        if (error == null) InsertResult.Inserted else InsertResult.Failed(error)
      }
    }
  }

  /**
   * The sizes are stored before the frame is read, so a tape whose frame was provisional goes into
   * the deck in the shape of its first video. The write is the app's, so leaving meanwhile
   * does not lose it.
   */
  private suspend fun settled(
    tape: Tape,
    sourced: SourcedTape.Ready,
  ): PictureRatio {
    appScope.launch { sourced.sizes.forEach { (part, size) -> repository.setDisplaySize(part, size) } }.join()
    return settleFrame(repository.tape(tape.id).first() ?: tape).frame
  }
}
