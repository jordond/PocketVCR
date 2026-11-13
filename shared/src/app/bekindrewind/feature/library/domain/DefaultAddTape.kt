package app.bekindrewind.feature.library.domain

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.AddTape
import app.bekindrewind.core.domain.tape.AddTapeOutcome
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeRepository
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.VideoDownloads
import app.bekindrewind.core.platform.files.VideoIdentity
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.core.platform.media.RecordedDateReader
import app.bekindrewind.core.platform.media.VideoProber
import app.bekindrewind.core.platform.media.recordedAtOrNull
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first
import kotlin.time.Duration

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultAddTape(
  private val repository: TapeRepository,
  private val prober: VideoProber,
  private val reader: RecordedDateReader,
  private val identity: VideoIdentity,
  private val downloads: VideoDownloads,
) : AddTape {
  /**
   * A video that is not on the device becomes a tape unread, so the takeover can show its
   * download. The player finds out whether it plays, and drops the tape when it does not.
   */
  override suspend fun invoke(video: VideoRef): AddTapeOutcome {
    existing(video)?.let { return AddTapeOutcome.Existing(it) }
    val duration = downloads.pending(video)?.duration ?: probedDuration(video) ?: return AddTapeOutcome.Unreadable
    return AddTapeOutcome.Added(repository.add(video, duration, reader.recordedAtOrNull(video)))
  }

  private suspend fun probedDuration(video: VideoRef): Duration? =
    (prober.probe(video) as? ProbeOutcome.Playable)?.info?.duration

  private suspend fun existing(video: VideoRef): Tape? =
    if (video is VideoRef.Kept) {
      null
    } else {
      val key = identity.key(video)
      repository.tapes.first().firstOrNull { identity.key(it.video) == key }
    }
}
