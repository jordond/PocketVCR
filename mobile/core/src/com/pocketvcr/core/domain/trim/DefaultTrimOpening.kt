package com.pocketvcr.core.domain.trim

import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.play.TapeAvailability
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.fitted
import com.pocketvcr.core.model.tape.frameOf
import com.pocketvcr.core.model.tape.playable
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.core.model.trim.PartNumbering
import com.pocketvcr.core.model.trim.TrimOpeningOutcome
import com.pocketvcr.core.model.trim.TrimStep
import com.pocketvcr.core.model.trim.TrimStop
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultTrimOpening(
  private val repository: TapeRepository,
  private val prepare: PrepareParts,
  private val prober: VideoProber,
  private val availability: TapeAvailability,
) : TrimOpening {
  override suspend fun open(
    tape: TapeId,
    part: PartId,
    report: (TrimStep) -> Unit,
  ): TrimOpeningOutcome {
    val found = repository.tape(tape).first() ?: return TrimOpeningOutcome.NotOnTape
    val stored = found.parts.firstOrNull { it.id == part } ?: return TrimOpeningOutcome.NotOnTape
    val lost = availability.lost(found).gone
    val playing = found.playable(lost)
    val at = playing.indexOfFirst { it.id == part }
    val numbering =
      if (at >= 0) {
        PartNumbering(at + 1, playing.size, playing.take(at).runtime())
      } else {
        val index = found.parts.indexOf(stored)
        PartNumbering(index + 1, found.parts.size, found.parts.take(index).runtime())
      }
    report(TrimStep.Numbered(numbering))
    if (!stored.ready) return TrimOpeningOutcome.Stopped(TrimStop.NotReady)
    if (stored.id in lost) return TrimOpeningOutcome.Stopped(TrimStop.Gone)
    // A copy that is held says what the video measures, so a video that is only in iCloud is not fetched to ask it.
    val held = prepare.held(stored)
    val (size, duration) =
      if (held != null) {
        held.size to held.length
      } else {
        when (val probed = prober.probe(stored.video)) {
          is ProbeOutcome.Playable -> probed.info.displaySize to probed.info.duration
          is ProbeOutcome.Unplayable -> return TrimOpeningOutcome.Stopped(TrimStop.Failed(probed.error))
        }
      }
    frameOf(stored.turn.of(size))?.let { report(TrimStep.Shaped(it.aspect)) }
    val fitted = stored.fitted(duration)
    val length = FrameGrid.floor(fitted.sourceLength)
    if (length < TapeLimits.ShortestPart) {
      return TrimOpeningOutcome.Stopped(TrimStop.TooShort(fitted.sourceLength))
    }
    val copy =
      held?.file
        ?: when (val made = copyOf(tape, stored, report)) {
          is CopyOutcome.Prepared -> made.copy
          is CopyOutcome.Failed -> return TrimOpeningOutcome.Stopped(TrimStop.Failed(made.reason))
        }
    return TrimOpeningOutcome.Loaded(tape, stored, fitted, length, copy)
  }

  // Reports the making's progress. Its end is the outcome, which is returned.
  private suspend fun copyOf(
    tape: TapeId,
    stored: TapePart,
    report: (TrimStep) -> Unit,
  ): CopyOutcome =
    prepare.copyFor(tape, stored, progress = { step ->
      if (step != PrepareProgress.Ready && step !is PrepareProgress.Failed) report(TrimStep.Preparing(step))
    })
}
