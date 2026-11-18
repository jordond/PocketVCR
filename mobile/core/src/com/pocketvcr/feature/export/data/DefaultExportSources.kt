package com.pocketvcr.feature.export.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.ExportSources
import com.pocketvcr.core.domain.export.ExportSourcesOutcome
import com.pocketvcr.core.domain.export.PartSource
import com.pocketvcr.core.domain.tape.CopyCover
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.fitted
import com.pocketvcr.core.domain.tape.fractionDone
import com.pocketvcr.core.platform.files.VideoDownloads
import com.pocketvcr.core.platform.media.FoundVideo
import com.pocketvcr.core.platform.media.TapeCopies
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.found
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultExportSources(
  private val prepare: PrepareParts,
  private val copies: TapeCopies,
  private val prober: VideoProber,
  private val downloads: VideoDownloads,
) : ExportSources {
  override suspend fun found(
    parts: List<TapePart>,
    source: PartSource,
  ): List<PartToPlay> =
    when (source) {
      PartSource.Originals -> parts.map(PartToPlay::original)
      PartSource.Copies -> parts.map { part -> found(part) }
    }

  /** A video with no copy is fitted to what it measures now, as its copy would be, when it is on the device to be read. */
  private suspend fun found(part: TapePart): PartToPlay =
    when (val found = copies.found(part, prober, downloads)) {
      is FoundVideo.Copied -> found.copy.playing(part)
      is FoundVideo.Uncopied -> PartToPlay.original(part.fitted(found.length))
      FoundVideo.Unread -> PartToPlay.original(part)
    }

  override suspend fun made(
    tape: TapeId,
    parts: List<TapePart>,
    source: PartSource,
    onMaking: (fraction: Float) -> Unit,
  ): ExportSourcesOutcome {
    if (source == PartSource.Originals) return ExportSourcesOutcome.Ready(parts.map(PartToPlay::original))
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
            return ExportSourcesOutcome.Failed(made.reason)
          }
        }
      }
    return ExportSourcesOutcome.Ready(laid)
  }
}
