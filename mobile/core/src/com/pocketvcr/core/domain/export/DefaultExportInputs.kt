package com.pocketvcr.core.domain.export

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportInputsOutcome
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.fitted
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.prepare.CopyCover
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.fractionDone
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.copies.FoundVideo
import com.pocketvcr.core.platform.media.copies.TapeCopies
import com.pocketvcr.core.platform.media.copies.found
import com.pocketvcr.core.platform.video.VideoDownloads
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultExportInputs(
  private val prepare: PrepareParts,
  private val copies: TapeCopies,
  private val prober: VideoProber,
  private val downloads: VideoDownloads,
) : ExportInputs {
  override suspend fun found(
    parts: List<TapePart>,
    from: ExportFrom,
  ): List<PartToPlay> =
    when (from) {
      ExportFrom.Originals -> parts.map(PartToPlay::original)
      ExportFrom.Copies -> parts.map { part -> found(part) }
    }

  private suspend fun found(part: TapePart): PartToPlay =
    when (val found = copies.found(part, prober, downloads)) {
      is FoundVideo.Copied -> found.copy.playing(part)
      is FoundVideo.Uncopied -> PartToPlay.original(part.fitted(found.length))
      FoundVideo.Unread -> PartToPlay.original(part)
    }

  override suspend fun made(
    tape: TapeId,
    parts: List<TapePart>,
    from: ExportFrom,
    onMaking: (fraction: Float) -> Unit,
  ): ExportInputsOutcome {
    if (from == ExportFrom.Originals) return ExportInputsOutcome.Ready(parts.map(PartToPlay::original))
    // Steps reach one asker one at a time, since a batch tells its askers under its lock, so these need no guard.
    var furthest = 0f
    var reported = false

    fun report(fraction: Float) {
      furthest = maxOf(furthest, fraction)
      reported = true
      onMaking(furthest)
    }
    val laid =
      parts.mapIndexed { index, part ->
        val made =
          prepare.copyFor(tape, part, CopyCover.Askers) { step ->
            report(step.fractionDone?.let { (index + it) / parts.size } ?: (index.toFloat() / parts.size))
          }
        when (made) {
          is CopyOutcome.Prepared -> {
            if (reported) report((index + 1f) / parts.size)
            PartToPlay.copy(part, made.copy, made.size, made.length)
          }
          is CopyOutcome.Failed -> {
            return ExportInputsOutcome.Failed(made.reason)
          }
        }
      }
    return ExportInputsOutcome.Ready(laid)
  }
}
