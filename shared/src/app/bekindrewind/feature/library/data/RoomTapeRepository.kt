package app.bekindrewind.feature.library.data

import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.Sleeve
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.TapeRepository
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.VideoAccess
import app.bekindrewind.core.platform.files.VideoIdentity
import app.bekindrewind.core.platform.media.LabelPictures
import app.bekindrewind.core.platform.media.TapeCopies
import app.bekindrewind.feature.library.data.db.TapeDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** The shelf in Room. Rows stay in this layer and leave it as [Tape]. */
internal class RoomTapeRepository(
  private val dao: TapeDao,
  private val access: VideoAccess,
  private val labels: LabelPictures,
  private val clock: Clock,
  private val identity: VideoIdentity,
  private val copies: TapeCopies,
) : TapeRepository {
  override val tapes: Flow<List<Tape>> = dao.observeAll().map { rows -> rows.mapNotNull { it.toTape() } }

  override fun tape(id: TapeId): Flow<Tape?> = dao.observe(id.value).map { it?.toTape() }

  override suspend fun add(
    video: VideoRef,
    duration: Duration,
    recordedAt: Instant?,
  ): Tape {
    shelved(video)?.let { return it }
    access.keep(video)
    return newTape(video, duration, clock, Sleeve.next(dao.count()), recordedAt).also { dao.upsert(it.toEntity()) }
  }

  override suspend fun relabel(
    id: TapeId,
    name: String?,
    sleeve: Sleeve,
  ) = dao.relabel(id.value, name, sleeve.name)

  override suspend fun setRecordedAt(
    id: TapeId,
    recordedAt: Instant,
  ) = dao.setRecordedAt(id.value, recordedAt.toEpochMilliseconds())

  override suspend fun setLook(
    id: TapeId,
    look: VhsLook,
  ) = dao.setLook(id.value, look.toJson())

  override suspend fun markPlayed(id: TapeId) = dao.markPlayed(id.value, clock.now().toEpochMilliseconds())

  override suspend fun markEjected(
    id: TapeId,
    rewound: Boolean,
  ) = dao.markEjected(id.value, rewound)

  override suspend fun remove(id: TapeId) = dao.delete(id.value)

  override suspend fun restore(tape: Tape) {
    if (shelved(tape.video) == null) dao.upsert(tape.toEntity())
  }

  /** A kept copy is one pick's own, so it never matches. */
  private suspend fun shelved(video: VideoRef): Tape? =
    if (video is VideoRef.Kept) {
      null
    } else {
      val key = identity.key(video)
      tapes.first().firstOrNull { identity.key(it.video) == key }
    }

  override suspend fun discard(tape: Tape) {
    if (shelved(tape.video) == null) access.forget(tape.video)
    labels.delete(tape.id)
    copies.delete(tape.id)
  }

  override suspend fun clear() {
    dao.deleteAll()
    sweep()
  }

  override suspend fun sweep() {
    val shelf = tapes.first()
    access.forgetAllExcept(shelf.map { it.video })
    val ids = shelf.map { it.id }.toSet()
    labels.deleteAllExcept(ids)
    copies.deleteAllExcept(ids)
  }
}
