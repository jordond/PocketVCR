package app.bekindrewind.feature.library.data

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.TapeRepository
import app.bekindrewind.core.domain.tape.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlin.time.Clock
import kotlin.time.Duration

/**
 * The shelf on web, which keeps nothing: a picked video is an object URL that does not
 * outlive the page, so the shelf is always empty and a tape exists only while it plays.
 */
@ContributesBinding(AppScope::class)
@Inject
internal class UnkeptTapeRepository : TapeRepository {
  override val tapes: Flow<List<Tape>> = flowOf(emptyList())

  override suspend fun add(
    video: VideoRef,
    duration: Duration,
  ): Tape = newTape(video, duration, Clock.System)

  override suspend fun rename(
    id: TapeId,
    name: String,
  ) = Unit

  override suspend fun remove(id: TapeId) = Unit

  override suspend fun restore(tape: Tape) = Unit

  override suspend fun discard(tape: Tape) = Unit

  override suspend fun sweep() = Unit
}
