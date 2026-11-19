package com.pocketvcr.feature.trim.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.TapeAvailability
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.fitted
import com.pocketvcr.core.domain.tape.playable
import com.pocketvcr.core.domain.tape.runtime
import com.pocketvcr.core.domain.trim.PartNumbering
import com.pocketvcr.core.domain.trim.TrimOpened
import com.pocketvcr.core.domain.trim.TrimOpening
import com.pocketvcr.core.domain.trim.TrimStep
import com.pocketvcr.core.domain.trim.TrimStop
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
  ): TrimOpened {
    val found = repository.tape(tape).first() ?: return TrimOpened.NotOnTape
    val stored = found.parts.firstOrNull { it.id == part } ?: return TrimOpened.NotOnTape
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
    if (!stored.ready) return TrimOpened.Stopped(TrimStop.NotReady)
    if (stored.id in lost) return TrimOpened.Stopped(TrimStop.Gone)
    // A copy that is held says what the video measures, so a video that is only in iCloud is not fetched to ask it.
    val held = prepare.held(stored)
    val (size, duration) =
      if (held != null) {
        held.size to held.length
      } else {
        when (val probed = prober.probe(stored.video)) {
          is ProbeOutcome.Playable -> probed.info.displaySize to probed.info.duration
          is ProbeOutcome.Unplayable -> return TrimOpened.Stopped(TrimStop.Failed(probed.error))
        }
      }
    size
      .takeIf { it.width > 0 && it.height > 0 }
      ?.let { report(TrimStep.Shaped(it.width.toFloat() / it.height)) }
    val fitted = stored.fitted(duration)
    val length = FrameGrid.floor(fitted.sourceLength)
    if (length < TapeLimits.ShortestPart) {
      return TrimOpened.Stopped(TrimStop.TooShort(fitted.sourceLength.inWholeSeconds.toInt()))
    }
    val copy =
      held?.file
        ?: when (val made = copyOf(tape, stored, report)) {
          is CopyOutcome.Prepared -> made.copy
          is CopyOutcome.Failed -> return TrimOpened.Stopped(TrimStop.Failed(made.reason))
        }
    return TrimOpened.Loaded(tape, stored, fitted, length, copy)
  }

  /** What is reported of the making is how it goes: its end is the outcome, which is returned. */
  private suspend fun copyOf(
    tape: TapeId,
    stored: TapePart,
    report: (TrimStep) -> Unit,
  ): CopyOutcome =
    prepare.copyFor(tape, stored, progress = { step ->
      if (step != PrepareProgress.Ready && step !is PrepareProgress.Failed) report(TrimStep.Preparing(step))
    })
}
