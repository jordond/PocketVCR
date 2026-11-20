package com.pocketvcr.feature.library.data

import androidx.compose.ui.unit.IntSize
import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.DefaultTapeFrame
import com.pocketvcr.core.domain.tape.LabelSource
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartRestore
import com.pocketvcr.core.domain.tape.RemovedPart
import com.pocketvcr.core.domain.tape.RemovedTape
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.TapeRestore
import com.pocketvcr.core.domain.tape.TapeReuse
import com.pocketvcr.core.domain.tape.VideoIdentity
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.frameOf
import com.pocketvcr.core.domain.tape.matchKey
import com.pocketvcr.core.domain.tape.soleTapeOf
import com.pocketvcr.core.platform.files.VideoAccess
import com.pocketvcr.core.platform.media.LabelPictures
import com.pocketvcr.core.platform.media.PartPictures
import com.pocketvcr.core.platform.media.TapeCopies
import com.pocketvcr.feature.library.data.db.FirstVideo
import com.pocketvcr.feature.library.data.db.PartPlacement
import com.pocketvcr.feature.library.data.db.TapeDao
import com.pocketvcr.feature.library.data.db.TapePartEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

private val UnreadableLog = Logger.withTag("Shelf")

/** The shelf in Room. Rows stay in this layer and leave it as [Tape]. */
internal class RoomTapeRepository(
  private val dao: TapeDao,
  private val access: VideoAccess,
  private val labels: LabelPictures,
  private val partPictures: PartPictures,
  private val clock: Clock,
  private val identity: VideoIdentity,
  private val copies: TapeCopies,
) : TapeRepository {
  private val editing = Mutex()

  override val tapes: Flow<List<Tape>> =
    dao.observeAll().map { rows ->
      discardUnreadable(rows.flatMap { it.parts })
      rows.mapNotNull { it.toTape() }
    }

  override fun tape(id: TapeId): Flow<Tape?> =
    dao.observe(id.value).map { row ->
      row?.let { discardUnreadable(it.parts) }
      row?.toTape()
    }

  /**
   * A part row that cannot be read back is deleted when it is met, with a tape it leaves empty, so
   * that every other operation counts only parts that are real.
   */
  private suspend fun discardUnreadable(parts: List<TapePartEntity>) {
    val unreadable = parts.filter { it.toPart() == null }
    if (unreadable.isEmpty()) return
    UnreadableLog.w { "Deleting ${unreadable.size} part rows that cannot be read: ${unreadable.map { it.id }}" }
    try {
      dao.discardUnreadable(unreadable.map { it.id })
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: Exception) {
      UnreadableLog.e(failure) { "Could not delete part rows that cannot be read" }
    }
  }

  override suspend fun add(
    first: NewPart,
    frame: PictureRatio?,
    reuse: TapeReuse,
  ): Tape {
    if (reuse == TapeReuse.Reuse) shelved(first.video)?.let { return it }
    access.keep(first.video)
    val tape = newTape(first, frame, clock, Sleeve.next(dao.count()))
    dao.upsert(tape.toEntity(), tape.toPartEntities())
    return tape
  }

  override suspend fun addParts(
    tape: TapeId,
    videos: List<NewPart>,
  ): List<TapePart> {
    val parts =
      editing.withLock {
        discardUnreadable(dao.partsOf(tape.value))
        val held = dao.partsOf(tape.value).mapNotNull { it.toPart() }
        val keys = held.mapNotNullTo(mutableSetOf()) { identity.matchKey(it.video) }
        val room = TapeLimits.MostVideos - held.size
        val fitting =
          videos
            .filter { draft -> identity.matchKey(draft.video)?.let(keys::add) != false }
            .take(room.coerceAtLeast(0))
            .map { newPart(it, ready = false) }
        if (fitting.isEmpty() || !dao.append(tape.value, fitting.map { it.toEntity(tape, 0) })) emptyList() else fitting
      }
    parts.forEach { access.keep(it.video) }
    return parts
  }

  override suspend fun removePart(
    tape: TapeId,
    part: PartId,
  ): RemovedPart? {
    val (row, held) =
      editing.withLock {
        discardUnreadable(dao.partsOf(tape.value))
        val held = dao.partCount()
        dao.removePart(tape.value, part.value) to held
      }
    return row?.toPart()?.let { RemovedPart(tape, it, row.position, held) }
  }

  override suspend fun restorePart(
    removed: RemovedPart,
    mostOnShelf: Int?,
  ): PartRestore =
    editing.withLock {
      discardUnreadable(dao.partsOf(removed.tape.value))
      val key = identity.matchKey(removed.part.video)
      val held = dao.partsOf(removed.tape.value).mapNotNull { it.toPart() }
      if (key != null && held.any { identity.key(it.video) == key }) return@withLock PartRestore.AlreadyOnTape
      val row = removed.part.toEntity(removed.tape, removed.position)
      when (dao.restorePart(row, TapeLimits.MostVideos, mostOnShelf)) {
        PartPlacement.Placed -> PartRestore.Restored
        PartPlacement.TapeGone -> PartRestore.TapeGone
        PartPlacement.Duplicate -> PartRestore.AlreadyOnTape
        PartPlacement.Full -> PartRestore.TapeFull
        PartPlacement.ShelfFull -> PartRestore.ShelfFull
      }
    }

  override suspend fun discardPart(removed: RemovedPart) {
    if (!holds(removed.part.video)) {
      access.forget(removed.part.video)
      copies.delete(removed.part.video)
    }
    partPictures.delete(removed.part.id)
  }

  override suspend fun moveParts(
    tape: TapeId,
    order: List<PartId>,
  ): List<PartId> =
    editing.withLock {
      discardUnreadable(dao.partsOf(tape.value))
      dao.reorder(tape.value, order.map { it.value }).map(::PartId)
    }

  override suspend fun setTrim(
    tape: TapeId,
    part: PartId,
    from: Duration?,
    to: Duration?,
  ) {
    // Pictures are named by the moment they were taken at, so this only clears the old one away.
    partPictures.delete(part)
    dao.setTrim(tape.value, part.value, from?.inWholeMilliseconds, to?.inWholeMilliseconds)
  }

  override suspend fun setCropAt(
    tape: TapeId,
    part: PartId,
    at: Float,
  ) = dao.setCropAt(tape.value, part.value, at.coerceIn(0f, 1f))

  override suspend fun setDisplaySize(
    part: PartId,
    size: IntSize,
  ) = editing.withLock {
    dao.sizePart(part.value, size.width, size.height) { rows -> frameOf(rows.firstVideo()?.displaySize)?.toStored() }
  }

  override suspend fun setSourceLength(
    part: PartId,
    length: Duration,
  ) = dao.setSourceLength(part.value, length.inWholeMilliseconds)

  override suspend fun settleFromFirstVideo(id: TapeId) =
    editing.withLock {
      dao.takeFromFirstVideo(id.value) { rows ->
        rows.firstVideo()?.let { first ->
          val frame = frameOf(first.displaySize)
          FirstVideo(
            frame = (frame ?: DefaultTapeFrame).toStored(),
            provisional = frame == null,
            recordedAt = first.recordedAt?.toEpochMilliseconds(),
          )
        }
      }
    }

  /** The first of a tape's rows, in order, that can be read back. */
  private fun List<TapePartEntity>.firstVideo(): TapePart? = firstNotNullOfOrNull { it.toPart() }

  override suspend fun setReady(
    tape: TapeId,
    part: PartId,
    ready: Boolean,
  ) = dao.setReady(tape.value, part.value, ready)

  override suspend fun relabel(
    id: TapeId,
    name: String?,
    sleeve: Sleeve,
    style: SleeveStyle,
    stickers: List<LabelSticker>,
  ) = dao.relabel(id.value, name, sleeve.name, style.name, stickers.toStored())

  override suspend fun setLabelSource(
    id: TapeId,
    source: LabelSource,
  ) = dao.setLabelSource(id.value, source.part.value, source.from.inWholeMilliseconds)

  override suspend fun setRecordedAt(
    id: TapeId,
    part: PartId,
    recordedAt: Instant,
  ) = dao.setRecordedAt(id.value, part.value, recordedAt.toEpochMilliseconds())

  override suspend fun setLook(
    id: TapeId,
    look: VhsLook,
  ) = dao.setLook(id.value, look.toJson())

  override suspend fun markPlayed(id: TapeId) = dao.markPlayed(id.value, clock.now().toEpochMilliseconds())

  override suspend fun remove(id: TapeId): RemovedTape? =
    editing.withLock {
      val row = dao.observe(id.value).first()
      val held = dao.remove(id.value) ?: return@withLock null
      val tape = row?.toTape()
      if (tape == null) discardUnreadable(id, row?.parts.orEmpty())
      tape?.let { RemovedTape(it, held) }
    }

  /**
   * A tape none of whose videos can be read back cannot be offered again, so what was kept for it
   * goes with it. Its videos cannot be named, so nothing is kept for them that could be deleted.
   */
  private suspend fun discardUnreadable(
    id: TapeId,
    parts: List<TapePartEntity>,
  ) {
    UnreadableLog.w { "Removed tape ${id.value}, which had no video that can be read, so it cannot be put back" }
    parts.forEach { partPictures.delete(PartId(it.id)) }
    labels.delete(id)
  }

  override suspend fun restore(
    tape: Tape,
    mostOnShelf: Int?,
  ): TapeRestore =
    editing.withLock {
      val restored = dao.restore(tape.toEntity(), tape.toPartEntities(), mostOnShelf)
      if (restored) TapeRestore.Restored else TapeRestore.ShelfFull
    }

  /** The tape the [video] is the only one on, which is what "on the shelf" means. */
  private suspend fun shelved(video: VideoRef): Tape? = identity.soleTapeOf(video, tapes.first())

  /** Whether any part of any tape on the shelf is [video], which is what keeps the app's copy of it. */
  private suspend fun holds(video: VideoRef): Boolean {
    val key = identity.matchKey(video)
    return tapes.first().any { tape ->
      tape.parts.any { part -> if (key == null) part.video == video else identity.key(part.video) == key }
    }
  }

  override suspend fun discard(tape: Tape) {
    tape.parts.forEach { part ->
      if (!holds(part.video)) {
        access.forget(part.video)
        copies.delete(part.video)
      }
      partPictures.delete(part.id)
    }
    labels.delete(tape.id)
  }

  override suspend fun clear() {
    dao.deleteAll()
    sweep()
  }

  override suspend fun sweep() {
    val shelf = tapes.first()
    val parts = shelf.flatMap { it.parts }
    access.forgetAllExcept(parts.map { it.video })
    val ids = shelf.map { it.id }.toSet()
    labels.deleteAllExcept(ids)
    copies.deleteAllExcept(parts.mapTo(mutableSetOf()) { identity.key(it.video) })
    partPictures.deleteAllExcept(parts.map { it.id }.toSet())
  }
}
