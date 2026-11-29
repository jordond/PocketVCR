package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.membership.canAdd
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.TapePart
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
  private val membership: MembershipRepository,
) : AddParts {
  /**
   * Checks the limits one video at a time, so a pick that goes over one adds the videos that fit, in the order picked,
   * and names the rest. A tape no longer on the shelf takes nothing.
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
   * Gives what the repository left out of [toAdd] because the tape changed while the videos were read: a video the tape
   * holds now is on it already, and the rest did not fit. Null when the tape is gone.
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
