package app.bekindrewind.feature.library.data

import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.TapeRepository
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.VideoAccess
import app.bekindrewind.core.platform.media.LabelPictures
import app.bekindrewind.feature.library.data.db.TapeDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Duration

/** The shelf in Room. Rows stay in this layer and leave it as [Tape]. */
internal class RoomTapeRepository(
  private val dao: TapeDao,
  private val access: VideoAccess,
  private val labels: LabelPictures,
  private val clock: Clock,
) : TapeRepository {
  override val tapes: Flow<List<Tape>> = dao.observeAll().map { rows -> rows.mapNotNull { it.toTape() } }

  override suspend fun add(
    video: VideoRef,
    duration: Duration,
  ): Tape {
    access.keep(video)
    return newTape(video, duration, clock).also { dao.upsert(it.toEntity()) }
  }

  override suspend fun rename(
    id: TapeId,
    name: String,
  ) = dao.rename(id.value, name)

  override suspend fun remove(id: TapeId) = dao.delete(id.value)

  override suspend fun restore(tape: Tape) = dao.upsert(tape.toEntity())

  override suspend fun discard(tape: Tape) {
    access.forget(tape.video)
    labels.delete(tape.id)
  }

  override suspend fun sweep() {
    val shelf = tapes.first()
    access.forgetAllExcept(shelf.map { it.video })
    labels.deleteAllExcept(shelf.map { it.id }.toSet())
  }
}
