package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.FitParts
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.ProbesAtOnce
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.playable
import com.pocketvcr.core.platform.files.VideoDownloads
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.time.Duration

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultFitParts(
  private val prober: VideoProber,
  private val downloads: VideoDownloads,
) : FitParts {
  override suspend fun invoke(
    tape: Tape,
    missing: Set<PartId>,
  ): Map<PartId, Duration> {
    val permits = Semaphore(ProbesAtOnce)
    return coroutineScope {
      tape
        .playable(missing)
        .map { part -> async { permits.withPermit { probed(part)?.let { part.id to it } } } }
        .awaitAll()
        .filterNotNull()
        .toMap()
    }
  }

  /** Probing an iCloud video would download it, so it waits for the player to. */
  private suspend fun probed(part: TapePart): Duration? =
    try {
      if (downloads.pending(part.video) != null) {
        null
      } else {
        (prober.probe(part.video) as? ProbeOutcome.Playable)?.info?.duration
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }
}
