package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.canAdd
import com.pocketvcr.core.domain.tape.AddParts
import com.pocketvcr.core.domain.tape.AddPartsOutcome
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.VideoIdentity
import com.pocketvcr.core.platform.files.matchKey
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultAddParts(
  private val repository: TapeRepository,
  private val reader: NewPartReader,
  private val identity: VideoIdentity,
  private val membership: MembershipRepository,
) : AddParts {
  /**
   * The limits are checked one video at a time, so a pick that goes over one adds the videos that
   * fit, in the order picked, and names the rest. A tape that is not on the shelf any more takes
   * nothing.
   */
  override suspend fun invoke(
    tape: Tape,
    videos: List<VideoRef>,
  ): AddPartsOutcome {
    val shelf = repository.tapes.first()
    val current = shelf.firstOrNull { it.id == tape.id } ?: return AddPartsOutcome.TapeGone
    val standing = membership.standing.value
    val held = current.parts.mapNotNullTo(mutableSetOf()) { identity.matchKey(it.video) }
    var onTape = current.parts.size
    var onShelf = shelf.sumOf { it.parts.size }
    val toAdd = mutableListOf<NewPart>()
    val unreadable = mutableListOf<VideoRef>()
    val tapeLeft = mutableListOf<VideoRef>()
    val shelfLeft = mutableListOf<VideoRef>()
    for (video in videos) {
      val key = identity.matchKey(video)
      when {
        key != null && key in held -> {
          continue
        }
        onTape >= TapeLimits.MostVideos -> {
          tapeLeft += video
        }
        !standing.canAdd(onShelf, adding = 1) -> {
          shelfLeft += video
        }
        else -> {
          val read = reader.read(video)
          if (read == null) {
            unreadable += video
          } else {
            key?.let(held::add)
            toAdd += read.part
            onTape++
            onShelf++
          }
        }
      }
    }
    val added = if (toAdd.isEmpty()) emptyList() else repository.addParts(current.id, toAdd)
    val notStored = notStored(current.id, toAdd, added) ?: return AddPartsOutcome.TapeGone
    val tapeStopped = (tapeLeft + notStored).sortedBy { videos.indexOf(it) }
    return when {
      shelfLeft.isNotEmpty() -> AddPartsOutcome.ShelfFull(added, shelfLeft, unreadable, tapeStopped)
      tapeStopped.isNotEmpty() -> AddPartsOutcome.TapeFull(added, tapeStopped, unreadable)
      unreadable.isNotEmpty() -> AddPartsOutcome.Unreadable(added, unreadable)
      else -> AddPartsOutcome.Added(added)
    }
  }

  /**
   * What the repository left out of [toAdd] because the tape changed while the videos were read:
   * a video the tape holds now is on it already, and the rest did not fit. Null when the tape is
   * gone.
   */
  private suspend fun notStored(
    tape: TapeId,
    toAdd: List<NewPart>,
    added: List<TapePart>,
  ): List<VideoRef>? {
    if (toAdd.isEmpty()) return emptyList()
    val stored = added.map { it.video }.toSet()
    val rejected = toAdd.map { it.video }.filter { it !in stored }
    val now = repository.tape(tape).first()?.parts ?: return null
    val keys = now.mapNotNullTo(mutableSetOf()) { identity.matchKey(it.video) }
    return rejected.filter { identity.matchKey(it)?.let(keys::contains) != true }
  }
}
