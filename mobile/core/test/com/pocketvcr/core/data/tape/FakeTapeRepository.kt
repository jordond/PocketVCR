package com.pocketvcr.core.data.tape

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.LabelOrigin
import com.pocketvcr.core.model.tape.NewPart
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
import com.pocketvcr.core.model.tape.soleVideo
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Adds each tape a second after the one before it.
 */
internal class FakeTapeRepository(
  private val start: Instant = Instant.fromEpochMilliseconds(1_700_000_000_000),
) : TapeRepository {
  private val stored = MutableStateFlow(emptyList<Tape>())
  private var added = 0
  private var partsMade = 0

  var failure: Throwable? = null

  val current: List<Tape>
    get() = stored.value

  override val tapes: Flow<List<Tape>> =
    stored.map { tapes ->
      failure?.let { throw it }
      tapes.sortedByDescending { it.addedAt }
    }

  var tapeFailure: Throwable? = null

  override fun tape(id: TapeId): Flow<Tape?> =
    stored.map { tapes ->
      tapeFailure?.let { throw it }
      tapes.firstOrNull { it.id == id }
    }

  override suspend fun add(
    first: NewPart,
    frame: PictureRatio?,
    reuse: TapeReuse,
    case: TapeCase,
    label: NewLabel?,
  ): Tape {
    val video = first.video
    if (reuse == TapeReuse.Reuse && video !is VideoRef.Kept) {
      stored.value.firstOrNull { it.soleVideo == video }?.let { return it }
    }
    val tape =
      Tape(
        TapeId("tape-$added"),
        name = label?.name?.trim()?.ifBlank { null },
        parts =
          listOf(
            wholeVideo(nextPartId(), video, first.sourceLength, first.recordedAt, displaySize = first.displaySize),
          ),
        frame = frame ?: DefaultTapeFrame,
        addedAt = start + added.seconds,
        sleeve = label?.sleeve ?: Sleeve.next(stored.value.size),
        case = case,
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
    held: (List<VideoRef>) -> Unit,
  ): RemovedPart? {
    val parts = stored.value.firstOrNull { it.id == tape }?.parts ?: return null
    val position = parts.indexOfFirst { it.id == part }
    if (position < 0 || parts.size <= 1) return null
    change(tape) { it.copy(parts = it.parts.filterNot { other -> other.id == part }) }
    held(listOf(parts[position].video))
    return RemovedPart(tape, parts[position], position)
  }

  override suspend fun restorePart(removed: RemovedPart): PartRestoreOutcome {
    val tape = stored.value.firstOrNull { it.id == removed.tape } ?: return PartRestoreOutcome.TapeGone
    val held = tape.parts.any { it.video == removed.part.video }
    return when {
      tape.parts.any { it.id == removed.part.id } || (removed.part.video !is VideoRef.Kept && held) -> {
        PartRestoreOutcome.AlreadyOnTape
      }
      else -> {
        val position = removed.position.coerceAtMost(tape.parts.size)
        change(removed.tape) { it.copy(parts = it.parts.take(position) + removed.part + it.parts.drop(position)) }
        PartRestoreOutcome.Restored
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

  override suspend fun setZoom(
    tape: TapeId,
    part: PartId,
    zoom: Float,
    at: Float,
    across: Float,
  ) = changePart(tape, part) { it.copy(zoom = zoom, cropAt = at, cropAcross = across) }

  override suspend fun setTurn(
    tape: TapeId,
    part: PartId,
    turn: PictureTurn,
  ) = changePart(tape, part) { it.copy(turn = turn) }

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

  override suspend fun replaceVideo(
    tape: TapeId,
    part: PartId,
    video: VideoRef,
    sourceLength: Duration,
    displaySize: IntSize?,
    recordedAt: Instant?,
    keepTrim: Boolean,
    held: (List<VideoRef>) -> Unit,
  ): PartReplaceOutcome {
    val current = stored.value.firstOrNull { it.id == tape } ?: return PartReplaceOutcome.Gone
    val before = current.parts.firstOrNull { it.id == part } ?: return PartReplaceOutcome.Gone
    if (video !is VideoRef.Kept && current.parts.any { it.id != part && it.video == video }) {
      return PartReplaceOutcome.AlreadyOnTape
    }
    if (current.parts.first().id == part) change(tape) { it.copy(labelOrigin = null) }
    changePart(tape, part) { old ->
      old.copy(
        video = video,
        sourceLength = sourceLength,
        displaySize = displaySize,
        recordedAt = recordedAt,
        from = old.from.takeIf { keepTrim },
        to = old.to.takeIf { keepTrim },
        ready = false,
      )
    }
    held(listOf(before.video))
    return PartReplaceOutcome.Replaced
  }

  val discardedReplaced = mutableListOf<ReplacedVideo>()

  override suspend fun putVideoBack(replaced: ReplacedVideo): PartReplaceOutcome {
    val (tape, before, found) = replaced
    val parts =
      stored.value
        .firstOrNull { it.id == tape }
        ?.parts
        .orEmpty()
    if (parts.none { it.id == before.id && it.video == found }) return PartReplaceOutcome.Gone
    if (parts.any { it.id != before.id && it.video == before.video }) return PartReplaceOutcome.AlreadyOnTape
    if (parts.first().id == before.id) change(tape) { it.copy(labelOrigin = null) }
    changePart(tape, before.id) {
      before.copy(turn = it.turn, cropAt = it.cropAt, zoom = it.zoom, cropAcross = it.cropAcross)
    }
    return PartReplaceOutcome.Replaced
  }

  override suspend fun discardReplaced(replaced: ReplacedVideo) {
    discardedReplaced += replaced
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
    case: TapeCase,
    stickers: List<LabelSticker>,
  ) {
    relabelFailure?.let { throw it }
    change(id) { it.copy(name = name, sleeve = sleeve, sleeveStyle = style, case = case, stickers = stickers) }
  }

  var relabelFailure: Throwable? = null

  override suspend fun setLabelOrigin(
    id: TapeId,
    origin: LabelOrigin,
  ) = change(id) { it.copy(labelOrigin = origin) }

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

  var now: Instant = start

  override suspend fun markPlayed(id: TapeId) = change(id) { it.copy(lastPlayedAt = now) }

  private fun change(
    id: TapeId,
    transform: (Tape) -> Tape,
  ) = stored.update { tapes -> tapes.map { if (it.id == id) transform(it) else it } }

  override suspend fun remove(
    id: TapeId,
    held: (List<VideoRef>) -> Unit,
  ): RemovedTape? {
    val tape = stored.value.firstOrNull { it.id == id } ?: return null
    stored.update { tapes -> tapes.filterNot { it.id == id } }
    held(tape.parts.map { it.video })
    return RemovedTape(tape)
  }

  override suspend fun restore(tape: Tape) {
    stored.update { tapes -> tapes.filterNot { it.id == tape.id } + tape }
  }

  val discarded = mutableListOf<Tape>()
  var sweeps = 0

  override suspend fun discard(tape: Tape) {
    discarded += tape
  }

  // Looks only at the shelf: this fake keeps no Undo offers.
  override suspend fun holdsElsewhere(
    video: VideoRef,
    besides: Set<PartId>,
  ): Boolean = stored.value.any { tape -> tape.parts.any { it.id !in besides && it.video == video } }

  override suspend fun sweep() {
    sweeps++
  }

  override suspend fun clear() {
    stored.value = emptyList()
    sweeps++
  }
}

internal suspend fun TapeRepository.addVideo(
  video: VideoRef,
  sourceLength: Duration,
  recordedAt: Instant? = null,
  frame: PictureRatio = DefaultTapeFrame,
  displaySize: IntSize? = null,
  reuse: TapeReuse = TapeReuse.Reuse,
): Tape = add(NewPart(video, sourceLength, recordedAt, displaySize), frame = frame, reuse = reuse)
