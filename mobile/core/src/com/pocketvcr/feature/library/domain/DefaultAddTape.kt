package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.canAddTape
import com.pocketvcr.core.domain.tape.AddTape
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.VideoDownloads
import com.pocketvcr.core.platform.files.VideoIdentity
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.RecordedDateReader
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.recordedAtOrNull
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
  private val membership: MembershipRepository,
) : AddTape {
  /**
   * A video that is not on the device becomes a tape unread, so the takeover can show its
   * download. The player finds out whether it plays, and drops the tape when it does not.
   * The shelf's limit is checked here, after the tape that is already there, so it holds for the
   * picker and the grid alike and a tape on a full shelf still plays.
   */
  override suspend fun invoke(video: VideoRef): AddTapeOutcome {
    val shelf = repository.tapes.first()
    existing(video, shelf)?.let { return AddTapeOutcome.Existing(it) }
    if (!membership.standing.value.canAddTape(shelf.size)) return AddTapeOutcome.ShelfFull
    val duration = downloads.pending(video)?.duration ?: probedDuration(video) ?: return AddTapeOutcome.Unreadable
    return AddTapeOutcome.Added(repository.add(video, duration, reader.recordedAtOrNull(video)))
  }

  private suspend fun probedDuration(video: VideoRef): Duration? =
    (prober.probe(video) as? ProbeOutcome.Playable)?.info?.duration

  private suspend fun existing(
    video: VideoRef,
    shelf: List<Tape>,
  ): Tape? =
    if (video is VideoRef.Kept) {
      null
    } else {
      val key = identity.key(video)
      shelf.firstOrNull { identity.key(it.video) == key }
    }
}
