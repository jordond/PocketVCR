package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.soleTapeOf
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.video.VideoIdentity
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
  private val settings: SettingsRepository,
) : AddTape {
  /**
   * Makes a member's new tape in their last case, and a guest's in a sleeve.
   */
  override suspend fun invoke(
    video: VideoRef,
    reuse: TapeReuse,
    label: NewLabel?,
  ): AddTapeOutcome {
    val shelf = repository.tapes.first()
    if (reuse == TapeReuse.Reuse) identity.soleTapeOf(video, shelf)?.let { return AddTapeOutcome.Existing(it) }
    val read = reader.read(video) ?: return AddTapeOutcome.Unreadable
    val case = settings.stored().newTapeCase(membership.standing.value::owns)
    return AddTapeOutcome.Added(
      repository.add(read.part, frame = read.frame, reuse = reuse, case = case, label = label),
    )
  }
}
