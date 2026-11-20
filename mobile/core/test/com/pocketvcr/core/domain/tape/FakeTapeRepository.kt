package com.pocketvcr.core.domain.tape

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** A shelf in memory. Each tape is added a second after the one before it. */
class FakeTapeRepository(
  private val start: Instant = Instant.fromEpochMilliseconds(1_700_000_000_000),
) : TapeRepository {
  private val stored = MutableStateFlow(emptyList<Tape>())
  private var added = 0
  private var partsMade = 0

  /** When set, reading the shelf fails with it. */
  var failure: Throwable? = null

  val current: List<Tape>
    get() = stored.value

  override val tapes: Flow<List<Tape>> =
    stored.map { tapes ->
      failure?.let { throw it }
      tapes.sortedByDescending { it.addedAt }
    }

  override fun tape(id: TapeId): Flow<Tape?> = stored.map { tapes -> tapes.firstOrNull { it.id == id } }

  override suspend fun add(
    first: NewPart,
    frame: PictureRatio?,
    reuse: TapeReuse,
  ): Tape {
    val video = first.video
    if (reuse == TapeReuse.Reuse && video !is VideoRef.Kept) {
      stored.value.firstOrNull { it.soleVideo == video }?.let { return it }
    }
    val tape =
      Tape(
        TapeId("tape-$added"),
        name = null,
        parts =
          listOf(
            wholeVideo(nextPartId(), video, first.sourceLength, first.recordedAt, displaySize = first.displaySize),
          ),
        frame = frame ?: DefaultTapeFrame,
        addedAt = start + added.seconds,
        sleeve = Sleeve.next(stored.value.size),
        recordedAt = first.recordedAt,
        frameProvisional = frame == null,
      )
    added++
    stored.update { it + tape }
    return tape
  }

  private fun nextPartId() = PartId("part-${partsMade++}")

  override suspend fun addParts(
    tape: TapeId,
    videos: List<NewPart>,
  ): List<TapePart> {
    val current = stored.value.firstOrNull { it.id == tape } ?: return emptyList()
    val held = current.parts.mapTo(mutableSetOf()) { it.video }
    val parts =
      videos
        .filter { it.video is VideoRef.Kept || held.add(it.video) }
        .take((TapeLimits.MostVideos - current.parts.size).coerceAtLeast(0))
        .map {
          wholeVideo(
            nextPartId(),
            it.video,
            it.sourceLength,
            it.recordedAt,
            ready = false,
            displaySize = it.displaySize,
          )
        }
    change(tape) { it.copy(parts = it.parts + parts) }
    return parts
  }

  override suspend fun removePart(
    tape: TapeId,
    part: PartId,
  ): RemovedPart? {
    val parts = stored.value.firstOrNull { it.id == tape }?.parts ?: return null
    val position = parts.indexOfFirst { it.id == part }
    if (position < 0 || parts.size <= 1) return null
    val held = stored.value.sumOf { it.parts.size }
    change(tape) { it.copy(parts = it.parts.filterNot { other -> other.id == part }) }
    return RemovedPart(tape, parts[position], position, held)
  }

  override suspend fun restorePart(
    removed: RemovedPart,
    mostOnShelf: Int?,
  ): PartRestore {
    val tape = stored.value.firstOrNull { it.id == removed.tape } ?: return PartRestore.TapeGone
    val held = tape.parts.any { it.video == removed.part.video }
    return when {
      tape.parts.any { it.id == removed.part.id } || (removed.part.video !is VideoRef.Kept && held) -> {
        PartRestore.AlreadyOnTape
      }
      tape.parts.size >= TapeLimits.MostVideos -> {
        PartRestore.TapeFull
      }
      mostOnShelf != null && stored.value.sumOf { it.parts.size } >= mostOnShelf -> {
        PartRestore.ShelfFull
      }
      else -> {
        val position = removed.position.coerceAtMost(tape.parts.size)
        change(removed.tape) { it.copy(parts = it.parts.take(position) + removed.part + it.parts.drop(position)) }
        PartRestore.Restored
      }
    }
  }

  val discardedParts = mutableListOf<RemovedPart>()

  override suspend fun discardPart(removed: RemovedPart) {
    discardedParts += removed
  }

  override suspend fun moveParts(
    tape: TapeId,
    order: List<PartId>,
  ): List<PartId> {
    val before =
      stored.value
        .firstOrNull { it.id == tape }
        ?.parts
        ?.map { it.id }
        .orEmpty()
    if (order.size != before.size || order.toSet() != before.toSet()) return before
    change(tape) { current -> current.copy(parts = order.map { id -> current.parts.first { it.id == id } }) }
    return before
  }

  override suspend fun setTrim(
    tape: TapeId,
    part: PartId,
    from: Duration?,
    to: Duration?,
  ) = changePart(tape, part) { it.copy(from = from, to = to) }

  override suspend fun setCropAt(
    tape: TapeId,
    part: PartId,
    at: Float,
  ) = changePart(tape, part) { it.copy(cropAt = at) }

  override suspend fun setDisplaySize(
    part: PartId,
    size: IntSize,
  ) {
    stored.update { tapes ->
      tapes.map { tape ->
        val sized = tape.parts.map { if (it.id == part && it.displaySize == null) it.copy(displaySize = size) else it }
        val settled =
          frameOf(sized.first().displaySize).takeIf { tape.frameProvisional && tape.parts.any { it.id == part } }
        tape.copy(
          parts = sized,
          frame = settled ?: tape.frame,
          frameProvisional = tape.frameProvisional && settled == null,
        )
      }
    }
  }

  override suspend fun setSourceLength(
    part: PartId,
    length: Duration,
  ) = stored.update { tapes ->
    tapes.map { tape ->
      tape.copy(
        parts =
          tape.parts.map {
            if (it.id ==
              part
            ) {
              it.copy(sourceLength = length)
            } else {
              it
            }
          },
      )
    }
  }

  override suspend fun settleFromFirstVideo(id: TapeId) =
    change(id) { tape ->
      val first = tape.parts.first()
      val frame = frameOf(first.displaySize)
      tape.copy(frame = frame ?: DefaultTapeFrame, frameProvisional = frame == null, recordedAt = first.recordedAt)
    }

  override suspend fun setReady(
    tape: TapeId,
    part: PartId,
    ready: Boolean,
  ) = changePart(tape, part) { it.copy(ready = ready) }

  private fun changePart(
    tape: TapeId,
    part: PartId,
    transform: (TapePart) -> TapePart,
  ) = change(tape) { current -> current.copy(parts = current.parts.map { if (it.id == part) transform(it) else it }) }

  suspend fun rename(
    id: TapeId,
    name: String?,
  ) = change(id) { it.copy(name = name) }

  override suspend fun relabel(
    id: TapeId,
    name: String?,
    sleeve: Sleeve,
    style: SleeveStyle,
    stickers: List<LabelSticker>,
  ) {
    relabelFailure?.let { throw it }
    change(id) { it.copy(name = name, sleeve = sleeve, sleeveStyle = style, stickers = stickers) }
  }

  /** When set, [relabel] fails with it. */
  var relabelFailure: Throwable? = null

  override suspend fun setLabelSource(
    id: TapeId,
    source: LabelSource,
  ) = change(id) { it.copy(labelSource = source) }

  override suspend fun setRecordedAt(
    id: TapeId,
    part: PartId,
    recordedAt: Instant,
  ) = change(id) { current ->
    current.copy(
      recordedAt = recordedAt,
      parts = current.parts.map { if (it.id == part) it.copy(recordedAt = it.recordedAt ?: recordedAt) else it },
    )
  }

  override suspend fun setLook(
    id: TapeId,
    look: VhsLook,
  ) = change(id) { it.copy(look = look) }

  /** The time [markPlayed] stamps. */
  var now: Instant = start

  override suspend fun markPlayed(id: TapeId) = change(id) { it.copy(lastPlayedAt = now) }

  private fun change(
    id: TapeId,
    transform: (Tape) -> Tape,
  ) = stored.update { tapes -> tapes.map { if (it.id == id) transform(it) else it } }

  override suspend fun remove(id: TapeId): RemovedTape? {
    val tape = stored.value.firstOrNull { it.id == id } ?: return null
    val held = stored.value.sumOf { it.parts.size }
    stored.update { tapes -> tapes.filterNot { it.id == id } }
    return RemovedTape(tape, held)
  }

  override suspend fun restore(
    tape: Tape,
    mostOnShelf: Int?,
  ): TapeRestore {
    val others = stored.value.filterNot { it.id == tape.id }
    if (mostOnShelf != null && others.sumOf { it.parts.size } + tape.parts.size > mostOnShelf) {
      return TapeRestore.ShelfFull
    }
    stored.update { tapes -> tapes.filterNot { it.id == tape.id } + tape }
    return TapeRestore.Restored
  }

  val discarded = mutableListOf<Tape>()
  var sweeps = 0

  override suspend fun discard(tape: Tape) {
    discarded += tape
  }

  override suspend fun sweep() {
    sweeps++
  }

  override suspend fun clear() {
    stored.value = emptyList()
    sweeps++
  }
}

/** A tape of one video, as the tests state it. */
suspend fun TapeRepository.addVideo(
  video: VideoRef,
  sourceLength: Duration,
  recordedAt: Instant? = null,
  frame: PictureRatio = DefaultTapeFrame,
  displaySize: IntSize? = null,
  reuse: TapeReuse = TapeReuse.Reuse,
): Tape = add(NewPart(video, sourceLength, recordedAt, displaySize), frame = frame, reuse = reuse)
