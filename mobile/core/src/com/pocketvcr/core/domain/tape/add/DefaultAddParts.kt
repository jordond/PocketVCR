package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.add.AddPartsOutcome
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.video.VideoIdentity
import com.pocketvcr.core.platform.video.matchKey
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultAddParts(
  private val repository: TapeRepository,
  private val reader: NewPartReader,
  private val identity: VideoIdentity,
) : AddParts {
  /**
   * Adds the videos in the order picked and names the ones that cannot be read. A tape no longer on the shelf takes
   * nothing.
   */
  override suspend fun invoke(
    tape: Tape,
    videos: List<VideoRef>,
  ): AddPartsOutcome {
    val shelf = repository.tapes.first()
    val current = shelf.firstOrNull { it.id == tape.id } ?: return AddPartsOutcome.TapeGone
    val held = current.parts.mapNotNullTo(mutableSetOf()) { identity.matchKey(it.video) }
    val toAdd = mutableListOf<NewPart>()
    val unreadable = mutableListOf<VideoRef>()
    for (video in videos) {
      val key = identity.matchKey(video)
      if (key != null && key in held) continue
      val read = reader.read(video)
      if (read == null) {
        unreadable += video
      } else {
        key?.let(held::add)
        toAdd += read.part
      }
    }
    val added = if (toAdd.isEmpty()) emptyList() else repository.addParts(current.id, toAdd)
    // The repository skips a video the tape holds by now, and stores nothing on a tape that is gone.
    if (added.size < toAdd.size && repository.tape(current.id).first() == null) return AddPartsOutcome.TapeGone
    return if (unreadable.isEmpty()) AddPartsOutcome.Added(added) else AddPartsOutcome.Unreadable(added, unreadable)
  }
}
