package com.pocketvcr.feature.trim.ui

import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.fitted
import com.pocketvcr.core.domain.tape.fraction
import com.pocketvcr.core.domain.tape.playable
import com.pocketvcr.core.domain.tape.runtime
import com.pocketvcr.core.platform.files.VideoAccess
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import kotlinx.coroutines.flow.first
import kotlin.time.Duration

/** Where a video stands among the videos that play, as the deck and the list number them. */
internal class Numbering(
  val number: Int,
  val of: Int,
  val mark: Duration,
)

/** Something learned on the way to opening, which the screen shows before it is done. */
internal sealed interface Step {
  data class Numbered(
    val numbering: Numbering,
  ) : Step

  data class Shaped(
    val aspect: Float,
  ) : Step

  /** The copy is being made. A null [stage] says it is only waiting, and a null [fraction] that how far it has got is not known. */
  data class Preparing(
    val fraction: Float?,
    val stage: Stage?,
  ) : Step
}

internal sealed interface Opened {
  /** The video is not on the tape any more. */
  data object NotOnTape : Opened

  /** The video cannot be trimmed, for [phase]. */
  data class Stopped(
    val phase: Phase,
  ) : Opened

  /**
   * Ready to be moved about in: [stored] as the tape has it, [fitted] to the video as it is now,
   * [length] on the frame grid, and the [copy] the player holds.
   */
  data class Loaded(
    val tape: TapeId,
    val stored: TapePart,
    val fitted: TapePart,
    val length: Duration,
    val copy: VideoRef,
  ) : Opened
}

/**
 * Everything that has to be true before a video can be trimmed: it is on the tape, ready, not gone,
 * long enough, and has a copy that plays, which is made first when there is none.
 */
internal class TrimOpening(
  private val repository: TapeRepository,
  private val prepare: PrepareParts,
  private val prober: VideoProber,
  private val access: VideoAccess,
) {
  suspend fun open(
    tape: TapeId,
    partId: PartId,
    report: (Step) -> Unit,
  ): Opened {
    val found = repository.tape(tape).first() ?: return Opened.NotOnTape
    val stored = found.parts.firstOrNull { it.id == partId } ?: return Opened.NotOnTape
    val lost = access.missing(found.parts.map { it.video })
    val playing = found.playable(found.parts.filter { it.video in lost }.mapTo(mutableSetOf()) { it.id })
    val at = playing.indexOfFirst { it.id == partId }
    val numbering =
      if (at >= 0) {
        Numbering(at + 1, playing.size, playing.take(at).runtime())
      } else {
        Numbering(
          found.parts.indexOf(stored) + 1,
          found.parts.size,
          found.parts.take(found.parts.indexOf(stored)).runtime(),
        )
      }
    report(Step.Numbered(numbering))
    if (!stored.ready) return Opened.Stopped(Phase.Unavailable(Phase.Unavailable.Why.NotReady))
    if (stored.video in lost) return Opened.Stopped(Phase.Unavailable(Phase.Unavailable.Why.Gone))
    // A copy that is held says what the video measures, so a video that is only in iCloud is not fetched to ask it.
    val held = prepare.held(stored)
    val (size, duration) =
      if (held != null) {
        held.size to held.length
      } else {
        when (val probed = prober.probe(stored.video)) {
          is ProbeOutcome.Playable -> probed.info.displaySize to probed.info.duration
          is ProbeOutcome.Unplayable -> return Opened.Stopped(Phase.Failed(probed.error))
        }
      }
    size
      .takeIf { it.width > 0 && it.height > 0 }
      ?.let { report(Step.Shaped(it.width.toFloat() / it.height)) }
    val fitted = stored.fitted(duration)
    val length = FrameGrid.floor(fitted.sourceLength)
    if (length < TapeLimits.ShortestPart) {
      return Opened.Stopped(Phase.TooShort(fitted.sourceLength.inWholeSeconds.toInt()))
    }
    val copy =
      held?.file
        ?: when (val made = copyOf(tape, stored, report)) {
          is Copy.Made -> made.video
          is Copy.Failed -> return Opened.Stopped(Phase.Failed(made.error))
        }
    return Opened.Loaded(tape, stored, fitted, length, copy)
  }

  private sealed interface Copy {
    data class Made(
      val video: VideoRef,
    ) : Copy

    data class Failed(
      val error: MediaError,
    ) : Copy
  }

  private suspend fun copyOf(
    tape: TapeId,
    stored: TapePart,
    report: (Step) -> Unit,
  ): Copy =
    when (val made = prepare.copyFor(tape, stored, progress = { making(it, report) })) {
      is CopyOutcome.Prepared -> Copy.Made(made.copy)
      is CopyOutcome.Failed -> Copy.Failed(made.reason)
    }

  private fun making(
    step: PrepareProgress,
    report: (Step) -> Unit,
  ) {
    if (step == PrepareProgress.Ready || step is PrepareProgress.Failed) return
    val stage =
      when (step) {
        is PrepareProgress.Downloading -> Stage.Download
        is PrepareProgress.Copying -> Stage.Copy
        PrepareProgress.Waiting, PrepareProgress.Ready, PrepareProgress.Stopped, is PrepareProgress.Failed -> null
      }
    report(Step.Preparing(step.fraction, stage))
  }
}
