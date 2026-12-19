package com.pocketvcr.core.data.tape

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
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
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Keeps nothing: on web a picked video is an object URL that does not outlive the page, so the shelf
 * is always empty and the one tape in the deck lives here.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class UnkeptTapeRepository : TapeRepository {
  private val deck = MutableStateFlow<Tape?>(null)

  override val tapes: Flow<List<Tape>> = flowOf(emptyList())

  override fun tape(id: TapeId): Flow<Tape?> = deck.map { tape -> tape?.takeIf { it.id == id } }

  override suspend fun add(
    first: NewPart,
    frame: PictureRatio?,
    reuse: TapeReuse,
    case: TapeCase,
    label: NewLabel?,
  ): Tape =
    newTape(first, frame, Clock.System, label?.sleeve ?: Sleeve.next(0), case)
      .copy(name = label?.name?.trim()?.ifBlank { null })
      .also { deck.value = it }

  override suspend fun addParts(
    tape: TapeId,
    videos: List<NewPart>,
  ): List<TapePart> = emptyList()

  override suspend fun removePart(
    tape: TapeId,
    part: PartId,
    held: (List<VideoRef>) -> Unit,
  ): RemovedPart? = null

  override suspend fun restorePart(removed: RemovedPart): PartRestoreOutcome = PartRestoreOutcome.TapeGone

  override suspend fun discardPart(removed: RemovedPart) = Unit

  override suspend fun moveParts(
    tape: TapeId,
    order: List<PartId>,
  ): List<PartId> = order

  override suspend fun setTrim(
    tape: TapeId,
    part: PartId,
    from: Duration?,
    to: Duration?,
  ) = Unit

  override suspend fun setCropAt(
    tape: TapeId,
    part: PartId,
    at: Float,
  ) = Unit

  override suspend fun setZoom(
    tape: TapeId,
    part: PartId,
    zoom: Float,
    at: Float,
    across: Float,
  ) = Unit

  override suspend fun setTurn(
    tape: TapeId,
    part: PartId,
    turn: PictureTurn,
  ) = Unit

  override suspend fun setDisplaySize(
    part: PartId,
    size: IntSize,
  ) = Unit

  override suspend fun setSourceLength(
    part: PartId,
    length: Duration,
  ) = Unit

  override suspend fun replaceVideo(
    tape: TapeId,
    part: PartId,
    video: VideoRef,
    sourceLength: Duration,
    displaySize: IntSize?,
    recordedAt: Instant?,
    keepTrim: Boolean,
    held: (List<VideoRef>) -> Unit,
  ): PartReplaceOutcome = PartReplaceOutcome.Gone

  override suspend fun putVideoBack(replaced: ReplacedVideo): PartReplaceOutcome = PartReplaceOutcome.Gone

  override suspend fun discardReplaced(replaced: ReplacedVideo) = Unit

  override suspend fun settleFromFirstVideo(id: TapeId) = Unit

  override suspend fun setReady(
    tape: TapeId,
    part: PartId,
    ready: Boolean,
  ) = Unit

  override suspend fun relabel(
    id: TapeId,
    name: String?,
    sleeve: Sleeve,
    style: SleeveStyle,
    case: TapeCase,
    stickers: List<LabelSticker>,
  ) = change(id) { it.copy(name = name, sleeve = sleeve, sleeveStyle = style, case = case, stickers = stickers) }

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

  override suspend fun markPlayed(id: TapeId) = change(id) { it.copy(lastPlayedAt = Clock.System.now()) }

  override suspend fun remove(
    id: TapeId,
    held: (List<VideoRef>) -> Unit,
  ): RemovedTape? = null

  override suspend fun restore(tape: Tape) = Unit

  override suspend fun discard(tape: Tape) = Unit

  override suspend fun holdsElsewhere(
    video: VideoRef,
    besides: Set<PartId>,
  ): Boolean =
    deck.value
      ?.parts
      .orEmpty()
      .any { it.id !in besides && it.video == video }

  override suspend fun sweep() = Unit

  override suspend fun clear() = deck.update { null }

  private fun change(
    id: TapeId,
    transform: (Tape) -> Tape,
  ) = deck.update { tape -> if (tape?.id == id) transform(tape) else tape }
}
