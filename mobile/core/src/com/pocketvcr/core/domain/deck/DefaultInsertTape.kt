package com.pocketvcr.core.domain.deck

import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.play.ResolvePlayback
import com.pocketvcr.core.domain.tape.play.SettleFrame
import com.pocketvcr.core.model.deck.InsertOutcome
import com.pocketvcr.core.model.deck.InsertStep
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.play.PlaybackOutcome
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
  private val resolvePlayback: ResolvePlayback,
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
  ): InsertOutcome {
    val sourced = resolvePlayback(tape) { step(InsertStep.Waiting(it)) }
    // A copy stopped by the caller's leaving comes back as a result and not as a cancellation.
    currentCoroutineContext().ensureActive()
    return when (sourced) {
      is PlaybackOutcome.Failed -> {
        if (sourced.error == MediaError.Interrupted) InsertOutcome.Interrupted else InsertOutcome.Failed(sourced.error)
      }
      is PlaybackOutcome.Ready -> {
        step(InsertStep.Resolved(sourced))
        val frame = settled(tape, sourced)
        step(InsertStep.Framed(frame))
        val first = startAt?.let { at -> sourced.parts.indexOfFirst { it.part.id == at } } ?: 0
        val error = deck.insert(sourced.parts, frame, look(), startAt = first.coerceAtLeast(0), holdPlay = holdPlay)
        if (error == null) InsertOutcome.Inserted else InsertOutcome.Failed(error)
      }
    }
  }

  /**
   * Stores the sizes before reading the frame, so a tape whose frame was provisional goes into the deck in the shape of
   * its first video. The write runs in the app's scope, so leaving meanwhile does not lose it.
   */
  private suspend fun settled(
    tape: Tape,
    sourced: PlaybackOutcome.Ready,
  ): PictureRatio {
    appScope.launch { sourced.sizes.forEach { (part, size) -> repository.setDisplaySize(part, size) } }.join()
    return settleFrame(repository.tape(tape.id).first() ?: tape).frame
  }
}
