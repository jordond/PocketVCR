package com.pocketvcr.core.data.tape

import androidx.compose.ui.unit.IntSize
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.data.tape.db.FirstVideo
import com.pocketvcr.core.data.tape.db.PartPlacement
import com.pocketvcr.core.data.tape.db.TapeDao
import com.pocketvcr.core.data.tape.db.TapePartEntity
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.LabelOrigin
import com.pocketvcr.core.model.tape.MostZoom
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.NoZoom
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PartReplaceOutcome
import com.pocketvcr.core.model.tape.PartRestoreOutcome
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.RemovedTape
import com.pocketvcr.core.model.tape.ReplacedVideo
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.frameOf
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.copies.TapeCopies
import com.pocketvcr.core.platform.media.pictures.LabelPictures
import com.pocketvcr.core.platform.media.pictures.PartPictures
import com.pocketvcr.core.platform.video.VideoAccess
import com.pocketvcr.core.platform.video.VideoIdentity
import com.pocketvcr.core.platform.video.matchKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

private val UnreadableLog = Logger.withTag("Shelf")

internal class RoomTapeRepository(
  private val dao: TapeDao,
  private val access: VideoAccess,
  private val labels: LabelPictures,
  private val partPictures: PartPictures,
  private val clock: Clock,
  private val identity: VideoIdentity,
  private val copies: TapeCopies,
  private val onOffer: VideosOnOffer,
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
   * Deletes a part row that cannot be read back when it is met, with a tape it leaves empty, so every
   * other operation counts only real parts.
   */
  private suspend fun discardUnreadable(parts: List<TapePartEntity>) {
    val unreadable = parts.filter { it.toPart() == null }
    if (unreadable.isEmpty()) return
    UnreadableLog.w { "Deleting ${unreadable.size} part rows that cannot be read: ${unreadable.map { it.id }}" }
    nullOnFailure(UnreadableLog, "Could not delete part rows that cannot be read", Severity.Error) {
      dao.discardUnreadable(unreadable.map { it.id })
    }
  }

  override suspend fun add(
    first: NewPart,
    frame: PictureRatio?,
    reuse: TapeReuse,
    case: TapeCase,
    label: NewLabel?,
  ): Tape =
    // Under the lock, so a discard does not forget the video between its keep and its row.
    editing.withLock {
      if (reuse == TapeReuse.Reuse) shelved(first.video)?.let { return@withLock it }
      access.keep(first.video)
      val sleeve = label?.sleeve ?: Sleeve.next(dao.count())
      val tape = newTape(first, frame, clock, sleeve, case).copy(name = label?.name?.trim()?.ifBlank { null })
      dao.upsert(tape.toEntity(), tape.toPartEntities())
      tape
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
        val fresh =
          videos
            .filter { draft -> identity.matchKey(draft.video)?.let(keys::add) != false }
            .map { newPart(it, ready = false) }
        if (fresh.isEmpty() || !dao.append(tape.value, fresh.map { it.toEntity(tape, 0) })) emptyList() else fresh
      }
    parts.forEach { access.keep(it.video) }
    return parts
  }

  override suspend fun removePart(
    tape: TapeId,
    part: PartId,
    held: (List<VideoRef>) -> Unit,
  ): RemovedPart? =
    editing.withLock {
      discardUnreadable(dao.partsOf(tape.value))
      val row = dao.removePart(tape.value, part.value)
      row?.toPart()?.let { removed ->
        held(listOf(removed.video))
        RemovedPart(tape, removed, row.position)
      }
    }

  override suspend fun restorePart(removed: RemovedPart): PartRestoreOutcome =
    editing.withLock {
      discardUnreadable(dao.partsOf(removed.tape.value))
      val key = identity.matchKey(removed.part.video)
      val held = dao.partsOf(removed.tape.value).mapNotNull { it.toPart() }
      if (key != null && held.any { identity.key(it.video) == key }) return@withLock PartRestoreOutcome.AlreadyOnTape
      val row = removed.part.toEntity(removed.tape, removed.position)
      when (dao.restorePart(row)) {
        PartPlacement.Placed -> PartRestoreOutcome.Restored
        PartPlacement.TapeGone -> PartRestoreOutcome.TapeGone
        PartPlacement.Duplicate -> PartRestoreOutcome.AlreadyOnTape
      }
    }

  // Under the lock, so a put-back being written is on the shelf before what it holds is looked at.
  override suspend fun discardPart(removed: RemovedPart) =
    editing.withLock {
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

  override suspend fun setZoom(
    tape: TapeId,
    part: PartId,
    zoom: Float,
    at: Float,
    across: Float,
  ) = dao.setZoom(tape.value, part.value, zoom.coerceIn(NoZoom, MostZoom), at.coerceIn(0f, 1f), across.coerceIn(0f, 1f))

  override suspend fun setTurn(
    tape: TapeId,
    part: PartId,
    turn: PictureTurn,
  ) = editing.withLock {
    // Pictures are named by their turn, so this only clears the old one away.
    partPictures.delete(part)
    dao.turnPart(tape.value, part.value, turn.quarters, turn.mirrored) { rows ->
      frameOf(rows.firstVideo()?.pictureSize)?.toStored()
    }
  }

  override suspend fun setDisplaySize(
    part: PartId,
    size: IntSize,
  ) = editing.withLock {
    dao.sizePart(part.value, size.width, size.height) { rows -> frameOf(rows.firstVideo()?.pictureSize)?.toStored() }
  }

  override suspend fun setSourceLength(
    part: PartId,
    length: Duration,
  ) = dao.setSourceLength(part.value, length.inWholeMilliseconds)

  override suspend fun replaceVideo(
    tape: TapeId,
    part: PartId,
    video: VideoRef,
    sourceLength: Duration,
    displaySize: IntSize?,
    recordedAt: Instant?,
    keepTrim: Boolean,
    held: (List<VideoRef>) -> Unit,
  ): PartReplaceOutcome =
    editing.withLock {
      discardUnreadable(dao.partsOf(tape.value))
      val parts = dao.partsOf(tape.value).mapNotNull { it.toPart() }
      val old = parts.firstOrNull { it.id == part } ?: return@withLock PartReplaceOutcome.Gone
      if (parts.holdsBesides(part, video)) return@withLock PartReplaceOutcome.AlreadyOnTape
      // Moved before the write, so a label read in between is never taken as the new video's.
      if (parts.first().id == part) labels.setAside(tape)
      val new =
        old.copy(
          video = video,
          sourceLength = sourceLength,
          displaySize = displaySize,
          recordedAt = recordedAt,
          from = old.from?.takeIf { keepTrim },
          to = old.to?.takeIf { keepTrim },
          ready = false,
        )
      if (!writeVideo(tape, new)) return@withLock PartReplaceOutcome.Gone
      access.keep(video)
      held(listOf(old.video))
      letGoOf(old.video)
      PartReplaceOutcome.Replaced
    }

  override suspend fun putVideoBack(replaced: ReplacedVideo): PartReplaceOutcome =
    editing.withLock {
      val (tape, before, found) = replaced
      discardUnreadable(dao.partsOf(tape.value))
      val parts = dao.partsOf(tape.value).mapNotNull { it.toPart() }
      if (parts.none { it.id == before.id && it.video == found }) return@withLock PartReplaceOutcome.Gone
      if (parts.holdsBesides(before.id, before.video)) return@withLock PartReplaceOutcome.AlreadyOnTape
      if (parts.first().id == before.id) labels.putBack(tape)
      if (!writeVideo(tape, before)) return@withLock PartReplaceOutcome.Gone
      letGoOf(found)
      PartReplaceOutcome.Replaced
    }

  // Under the lock, so a put-back being written is on the shelf before what it holds is looked at.
  override suspend fun discardReplaced(replaced: ReplacedVideo) =
    editing.withLock {
      letGoOf(replaced.before.video)
      labels.dropAside(replaced.tape)
    }

  private fun List<TapePart>.holdsBesides(
    part: PartId,
    video: VideoRef,
  ): Boolean {
    val key = identity.matchKey(video) ?: return false
    return any { it.id != part && identity.key(it.video) == key }
  }

  private suspend fun writeVideo(
    tape: TapeId,
    part: TapePart,
  ): Boolean {
    partPictures.delete(part.id)
    return dao.replaceVideo(
      tape.value,
      part.id.value,
      part.video.toJson(),
      part.sourceLength.inWholeMilliseconds,
      part.displaySize?.width,
      part.displaySize?.height,
      part.recordedAt?.toEpochMilliseconds(),
      part.from?.inWholeMilliseconds,
      part.to?.inWholeMilliseconds,
      part.ready,
    ) { rows -> frameOf(rows.firstVideo()?.pictureSize)?.toStored() }
  }

  private suspend fun letGoOf(video: VideoRef) {
    if (holds(video)) return
    access.forget(video)
    copies.delete(video)
  }

  override suspend fun settleFromFirstVideo(id: TapeId) =
    editing.withLock {
      dao.takeFromFirstVideo(id.value) { rows ->
        rows.firstVideo()?.let { first ->
          val frame = frameOf(first.pictureSize)
          FirstVideo(
            frame = (frame ?: DefaultTapeFrame).toStored(),
            provisional = frame == null,
            recordedAt = first.recordedAt?.toEpochMilliseconds(),
          )
        }
      }
    }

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
    case: TapeCase,
    stickers: List<LabelSticker>,
  ) = dao.relabel(id.value, name, sleeve.name, style.name, case.name, stickers.toStored())

  override suspend fun setLabelOrigin(
    id: TapeId,
    origin: LabelOrigin,
  ) = dao.setLabelOrigin(
    id.value,
    origin.part.value,
    origin.from.inWholeMilliseconds,
    origin.turn.quarters,
    origin.turn.mirrored,
  )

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

  override suspend fun remove(
    id: TapeId,
    held: (List<VideoRef>) -> Unit,
  ): RemovedTape? =
    editing.withLock {
      val row = dao.observe(id.value).first()
      if (!dao.remove(id.value)) return@withLock null
      val tape = row?.toTape()
      if (tape == null) discardUnreadable(id, row?.parts.orEmpty())
      tape?.let {
        held(it.parts.map { part -> part.video })
        RemovedTape(it)
      }
    }

  /**
   * Deletes what was kept for a tape none of whose videos can be read back, since it cannot be offered
   * again. Its videos cannot be named, so nothing is kept for them that could be deleted.
   */
  private suspend fun discardUnreadable(
    id: TapeId,
    parts: List<TapePartEntity>,
  ) {
    UnreadableLog.w { "Removed tape ${id.value}, which had no video that can be read, so it cannot be put back" }
    parts.forEach { partPictures.delete(PartId(it.id)) }
    labels.delete(id)
  }

  override suspend fun restore(tape: Tape) =
    editing.withLock {
      dao.upsert(tape.toEntity(), tape.toPartEntities())
    }

  private suspend fun shelved(video: VideoRef): Tape? = identity.soleTapeOf(video, tapes.first())

  /**
   * Tells whether any part of any tape on the shelf is [video], or any video on an Undo offer. Either
   * one keeps the app's copy of it.
   */
  private suspend fun holds(video: VideoRef): Boolean = holdsElsewhere(video, emptySet())

  override suspend fun holdsElsewhere(
    video: VideoRef,
    besides: Set<PartId>,
  ): Boolean {
    val key = identity.matchKey(video)
    val same = { held: VideoRef -> if (key == null) held == video else identity.key(held) == key }
    return tapes.first().any { tape -> tape.parts.any { it.id !in besides && same(it.video) } } ||
      onOffer.videos.any(same)
  }

  // Under the lock, so a put-back being written is on the shelf before what it holds is looked at.
  override suspend fun discard(tape: Tape) =
    editing.withLock {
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
    onOffer.endAll()
    // Under the lock, so an add in flight keeps its video until its row is written, then goes with the rest.
    editing.withLock {
      dao.deleteAll()
      sweep()
    }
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
