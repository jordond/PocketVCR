package com.pocketvcr.core.data.tape.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
internal interface TapeDao {
  @Transaction
  @Query("SELECT * FROM tape ORDER BY addedAt DESC")
  fun observeAll(): Flow<List<TapeWithParts>>

  @Transaction
  @Query("SELECT * FROM tape WHERE id = :id")
  fun observe(id: String): Flow<TapeWithParts?>

  @Upsert
  suspend fun upsertTape(tape: TapeEntity)

  @Upsert
  suspend fun upsertParts(parts: List<TapePartEntity>)

  @Query("DELETE FROM tape_part WHERE tapeId = :tape")
  suspend fun deleteParts(tape: String)

  @Transaction
  suspend fun upsert(
    tape: TapeEntity,
    parts: List<TapePartEntity>,
  ) {
    upsertTape(tape)
    deleteParts(tape.id)
    upsertParts(parts)
  }

  @Query("SELECT * FROM tape_part WHERE tapeId = :tape ORDER BY position")
  suspend fun partsOf(tape: String): List<TapePartEntity>

  @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM tape_part WHERE tapeId = :tape")
  suspend fun nextPosition(tape: String): Int

  @Query("SELECT COUNT(*) FROM tape WHERE id = :tape")
  suspend fun tapeCount(tape: String): Int

  @Query("DELETE FROM tape_part WHERE id IN (:ids)")
  suspend fun deletePartsById(ids: List<String>)

  @Query("DELETE FROM tape WHERE id NOT IN (SELECT tapeId FROM tape_part)")
  suspend fun deleteEmptyTapes()

  @Transaction
  suspend fun discardUnreadable(ids: List<String>) {
    deletePartsById(ids)
    deleteEmptyTapes()
  }

  @Transaction
  suspend fun append(
    tape: String,
    parts: List<TapePartEntity>,
  ): Boolean {
    if (tapeCount(tape) == 0) return false
    val first = nextPosition(tape)
    upsertParts(parts.mapIndexed { index, part -> part.copy(tapeId = tape, position = first + index) })
    return true
  }

  @Query("DELETE FROM tape_part WHERE id = :id")
  suspend fun deletePart(id: String)

  @Query("UPDATE tape_part SET position = :position WHERE id = :id")
  suspend fun setPosition(
    id: String,
    position: Int,
  )

  @Query("UPDATE tape_part SET position = position + 1 WHERE tapeId = :tape AND position >= :position")
  suspend fun openGap(
    tape: String,
    position: Int,
  )

  @Query("UPDATE tape_part SET position = position - 1 WHERE tapeId = :tape AND position > :position")
  suspend fun closeGap(
    tape: String,
    position: Int,
  )

  @Query("UPDATE tape_part SET fromMillis = :from, toMillis = :to WHERE id = :id AND tapeId = :tape")
  suspend fun setTrim(
    tape: String,
    id: String,
    from: Long?,
    to: Long?,
  )

  @Query("UPDATE tape_part SET cropAt = :at WHERE id = :id AND tapeId = :tape")
  suspend fun setCropAt(
    tape: String,
    id: String,
    at: Float,
  )

  @Query("UPDATE tape_part SET zoom = :zoom, cropAt = :at, cropAcross = :across WHERE id = :id AND tapeId = :tape")
  suspend fun setZoom(
    tape: String,
    id: String,
    zoom: Float,
    at: Float,
    across: Float,
  )

  @Query("UPDATE tape_part SET turns = :turns, mirrored = :mirrored WHERE id = :id AND tapeId = :tape")
  suspend fun setPartTurn(
    tape: String,
    id: String,
    turns: Int,
    mirrored: Boolean,
  )

  @Query("SELECT frame FROM tape WHERE id = :tape")
  suspend fun frameOfTape(tape: String): String?

  @Query("UPDATE tape SET frame = :frame WHERE id = :tape")
  suspend fun setFrame(
    tape: String,
    frame: String,
  )

  /**
   * Stores the turn of a part and, in the same write, gives its tape the frame [frameOf] reads from the
   * tape's parts in order, when the tape had the frame [frameOf] read before the turn. A tape in another
   * frame keeps it.
   */
  @Transaction
  suspend fun turnPart(
    tape: String,
    id: String,
    turns: Int,
    mirrored: Boolean,
    frameOf: (List<TapePartEntity>) -> String?,
  ) {
    val before = frameOf(partsOf(tape))
    setPartTurn(tape, id, turns, mirrored)
    val after = frameOf(partsOf(tape))
    if (after != null && after != before && frameOfTape(tape) == before) setFrame(tape, after)
  }

  @Query("UPDATE tape_part SET widthPx = :width, heightPx = :height WHERE id = :id AND widthPx IS NULL")
  suspend fun setDisplaySize(
    id: String,
    width: Int,
    height: Int,
  )

  @Query("UPDATE tape_part SET sourceLengthMillis = :length WHERE id = :id")
  suspend fun setSourceLength(
    id: String,
    length: Long,
  )

  @Query("SELECT tapeId FROM tape_part WHERE id = :part")
  suspend fun tapeOfPart(part: String): String?

  @Query("UPDATE tape SET frame = :frame, frameProvisional = 0 WHERE id = :tape AND frameProvisional = 1")
  suspend fun settleProvisionalFrame(
    tape: String,
    frame: String,
  )

  /**
   * Stores the size of a part that has none and, in the same write, gives its tape the frame [frameOf]
   * reads from the tape's parts in order, when the tape's frame is provisional. [frameOf] gives null
   * while the first video has no size.
   */
  @Transaction
  suspend fun sizePart(
    id: String,
    width: Int,
    height: Int,
    frameOf: (List<TapePartEntity>) -> String?,
  ) {
    setDisplaySize(id, width, height)
    val tape = tapeOfPart(id) ?: return
    frameOf(partsOf(tape))?.let { settleProvisionalFrame(tape, it) }
  }

  @Transaction
  suspend fun takeFromFirstVideo(
    tape: String,
    read: (List<TapePartEntity>) -> FirstVideo?,
  ) {
    val first = read(partsOf(tape)) ?: return
    setFirstVideo(tape, first.frame, first.provisional, first.recordedAt)
  }

  @Query(
    "UPDATE tape SET frame = :frame, frameProvisional = :provisional, recordedAt = :recordedAt WHERE id = :id",
  )
  suspend fun setFirstVideo(
    id: String,
    frame: String,
    provisional: Boolean,
    recordedAt: Long?,
  )

  @Query(
    "UPDATE tape_part SET video = :video, sourceLengthMillis = :length, widthPx = :width, heightPx = :height, " +
      "recordedAt = :recordedAt, fromMillis = :from, toMillis = :to, ready = :ready WHERE id = :id AND tapeId = :tape",
  )
  suspend fun setVideo(
    tape: String,
    id: String,
    video: String,
    length: Long,
    width: Int?,
    height: Int?,
    recordedAt: Long?,
    from: Long?,
    to: Long?,
    ready: Boolean,
  ): Int

  @Query("UPDATE tape SET labelPart = NULL, labelFromMs = NULL WHERE id = :tape")
  suspend fun clearLabelOrigin(tape: String)

  /**
   * Puts another video in part [id] and in the same write clears the label's source when that part is
   * first on its tape, and settles a provisional frame from what [frameOf] reads. Gives false, with nothing written,
   * when the part is not on the tape.
   */
  @Transaction
  suspend fun replaceVideo(
    tape: String,
    id: String,
    video: String,
    length: Long,
    width: Int?,
    height: Int?,
    recordedAt: Long?,
    from: Long?,
    to: Long?,
    ready: Boolean,
    frameOf: (List<TapePartEntity>) -> String?,
  ): Boolean {
    val first = partsOf(tape).firstOrNull()?.id
    if (setVideo(tape, id, video, length, width, height, recordedAt, from, to, ready) == 0) return false
    if (first == id) clearLabelOrigin(tape)
    frameOf(partsOf(tape))?.let { settleProvisionalFrame(tape, it) }
    return true
  }

  @Query("UPDATE tape_part SET ready = :ready WHERE id = :id AND tapeId = :tape")
  suspend fun setReady(
    tape: String,
    id: String,
    ready: Boolean,
  )

  @Transaction
  suspend fun removePart(
    tape: String,
    id: String,
  ): TapePartEntity? {
    val parts = partsOf(tape)
    val part = parts.firstOrNull { it.id == id }
    if (part == null || parts.size <= 1) return null
    deletePart(id)
    closeGap(tape, part.position)
    return part
  }

  @Transaction
  suspend fun restorePart(part: TapePartEntity): PartPlacement {
    val parts = partsOf(part.tapeId)
    return when {
      tapeCount(part.tapeId) == 0 -> {
        PartPlacement.TapeGone
      }
      parts.any { it.id == part.id } -> {
        PartPlacement.Duplicate
      }
      else -> {
        val position = part.position.coerceAtMost(parts.size)
        openGap(part.tapeId, position)
        upsertParts(listOf(part.copy(position = position)))
        PartPlacement.Placed
      }
    }
  }

  @Transaction
  suspend fun reorder(
    tape: String,
    order: List<String>,
  ): List<String> {
    val before = partsOf(tape).map { it.id }
    if (order.size != before.size || order.toSet() != before.toSet()) return before
    order.forEachIndexed { position, id -> setPosition(id, position) }
    return before
  }

  @Query(
    "UPDATE tape SET name = :name, sleeve = :sleeve, sleeveStyle = :sleeveStyle, tapeCase = :tapeCase, " +
      "stickers = :stickers WHERE id = :id",
  )
  suspend fun relabel(
    id: String,
    name: String?,
    sleeve: String,
    sleeveStyle: String,
    tapeCase: String,
    stickers: String?,
  )

  @Query(
    "UPDATE tape SET labelPart = :part, labelFromMs = :fromMs, labelTurns = :turns, labelMirrored = :mirrored " +
      "WHERE id = :id",
  )
  suspend fun setLabelOrigin(
    id: String,
    part: String,
    fromMs: Long,
    turns: Int,
    mirrored: Boolean,
  )

  @Query("UPDATE tape SET recordedAt = :recordedAt WHERE id = :id")
  suspend fun setTapeRecordedAt(
    id: String,
    recordedAt: Long,
  )

  @Query("UPDATE tape_part SET recordedAt = :recordedAt WHERE id = :id AND tapeId = :tape AND recordedAt IS NULL")
  suspend fun setPartRecordedAt(
    tape: String,
    id: String,
    recordedAt: Long,
  )

  @Transaction
  suspend fun setRecordedAt(
    tape: String,
    part: String,
    recordedAt: Long,
  ) {
    setTapeRecordedAt(tape, recordedAt)
    setPartRecordedAt(tape, part, recordedAt)
  }

  @Query("SELECT COUNT(*) FROM tape")
  suspend fun count(): Int

  @Query("UPDATE tape SET look = :look WHERE id = :id")
  suspend fun setLook(
    id: String,
    look: String,
  )

  @Query("UPDATE tape SET lastPlayedAt = :playedAt WHERE id = :id")
  suspend fun markPlayed(
    id: String,
    playedAt: Long,
  )

  @Query("DELETE FROM tape")
  suspend fun deleteAll()

  @Query("DELETE FROM tape WHERE id = :id")
  suspend fun delete(id: String)

  /**
   * Deletes tape [id]. Gives false, with nothing deleted, when it is not there.
   */
  @Transaction
  suspend fun remove(id: String): Boolean {
    if (tapeCount(id) == 0) return false
    delete(id)
    return true
  }
}
