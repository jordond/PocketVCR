package com.pocketvcr.feature.library.domain

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.canAdd
import com.pocketvcr.core.domain.tape.AddTape
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.TapeReuse
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.soleTapeOf
import com.pocketvcr.core.platform.files.VideoIdentity
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first

@ContributesBinding(AppScope::class)
@Inject
internal class DefaultAddTape(
  private val repository: TapeRepository,
  private val reader: NewPartReader,
  private val identity: VideoIdentity,
  private val membership: MembershipRepository,
) : AddTape {
  /**
   * The shelf's limit is checked here, after the tape that is already there, so it holds for the
   * picker and the grid alike and a tape on a full shelf still plays.
   */
  override suspend fun invoke(
    video: VideoRef,
    reuse: TapeReuse,
  ): AddTapeOutcome {
    val shelf = repository.tapes.first()
    if (reuse == TapeReuse.Reuse) identity.soleTapeOf(video, shelf)?.let { return AddTapeOutcome.Existing(it) }
    if (!membership.standing.value.canAdd(shelf.sumOf { it.parts.size }, adding = 1)) return AddTapeOutcome.ShelfFull
    val read = reader.read(video) ?: return AddTapeOutcome.Unreadable
    return AddTapeOutcome.Added(
      repository.add(read.part, frame = read.frame, reuse = reuse),
    )
  }
}
