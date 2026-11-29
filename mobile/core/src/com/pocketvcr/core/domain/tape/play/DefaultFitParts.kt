package com.pocketvcr.core.domain.tape.play

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.ktx.mapConcurrently
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.ProbesAtOnce
import com.pocketvcr.core.model.tape.playable
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.infoOrNull
import com.pocketvcr.core.platform.video.VideoDownloads
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.time.Duration

private val Log = Logger.withTag("FitParts")

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultFitParts(
  private val prober: VideoProber,
  private val downloads: VideoDownloads,
) : FitParts {
  override suspend fun invoke(
    tape: Tape,
    missing: Set<PartId>,
  ): Map<PartId, Duration> =
    tape
      .playable(missing)
      .mapConcurrently(ProbesAtOnce) { part -> probed(part)?.let { part.id to it } }
      .filterNotNull()
      .toMap()

  // Probing an iCloud video would download it, so it waits for the player to.
  private suspend fun probed(part: TapePart): Duration? =
    nullOnFailure(Log, "A video's probe failed", Severity.Debug) {
      if (downloads.pending(part.video) != null) {
        null
      } else {
        prober.infoOrNull(part.video)?.duration
      }
    }
}
