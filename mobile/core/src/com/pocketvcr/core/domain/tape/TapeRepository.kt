package com.pocketvcr.core.domain.tape

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration
import kotlin.time.Instant

/** The tape shelf. What stores it is not known above the data layer. */
interface TapeRepository {
  /** Every tape, the newest first, and every change to them. */
  val tapes: Flow<List<Tape>>

  /** One tape, and every change to it, or null when it is not on the shelf. */
  fun tape(id: TapeId): Flow<Tape?>

  /**
   * Returns the tape already on the shelf when [first] is the only video on it, unless
   * [reuse] is [TapeReuse.Never]. A new tape
   * is of that one video, ready, in [frame], and gets the next [Sleeve] in rotation. A null [frame]
   * says the video's shape is not known: the tape gets [DefaultTapeFrame] provisionally, and the
   * shape of its first video when [setDisplaySize] finds that it has one.
   */
  suspend fun add(
    first: NewPart,
    frame: PictureRatio? = null,
    reuse: TapeReuse = TapeReuse.Reuse,
  ): Tape

  /**
   * Puts [videos] on the end of [tape], in order, not yet ready. Against the parts stored now, it
   * skips a video the tape holds already (also within [videos]) and stores only what fits under
   * [TapeLimits.MostVideos]. Returns the parts it stored, none when the tape is not on the shelf.
   * The guest's shelf limit is [AddParts]'s.
   */
  suspend fun addParts(
    tape: TapeId,
    videos: List<NewPart>,
  ): List<TapePart>

  /**
   * Takes [part] off [tape]. Null when it is the last one on the tape, or is not on it, and
   * nothing changed.
   */
  suspend fun removePart(
    tape: TapeId,
    part: PartId,
  ): RemovedPart?

  /**
   * Puts a removed part back where it was, with its trim, unless the tape no longer takes
   * it, or the shelf would then hold more than [mostOnShelf] videos, which is null for a
   * shelf with no limit.
   */
  suspend fun restorePart(
    removed: RemovedPart,
    mostOnShelf: Int? = null,
  ): PartRestore

  /** Deletes what the app kept for a removed part, once it can no longer be put back. */
  suspend fun discardPart(removed: RemovedPart)

  /**
   * Puts the parts of [tape] in [order], which must hold each of them once. Returns the order
   * before, which undoes the move when given back, and the same order when [order] is not valid.
   */
  suspend fun moveParts(
    tape: TapeId,
    order: List<PartId>,
  ): List<PartId>

  /** Stores a trim that [withTrim] has checked. A null end is the video's own. */
  suspend fun setTrim(
    tape: TapeId,
    part: PartId,
    from: Duration?,
    to: Duration?,
  )

  /** Stores where [part]'s crop is cut from its video, from 0 to 1 ([TapePart.cropAt]). */
  suspend fun setCropAt(
    tape: TapeId,
    part: PartId,
    at: Float,
  )

  /**
   * Stores the size of the picture of [part]'s own video, read after the part was added. A part
   * that has a size keeps it, and a part that is not on the shelf is left alone. In the same write,
   * the tape of [part] takes its shape from the first video on it when its frame is provisional and
   * that video has a size, whichever part this was told of.
   */
  suspend fun setDisplaySize(
    part: PartId,
    size: IntSize,
  )

  /**
   * Stores how long [part]'s own video measured when it was read to be copied. What was stored when
   * the part was added is what the platform said of a video it had not read, which for one that was
   * only in iCloud can be frames off, and a copy is held to this length while its video is off the
   * device. It is written for a video that is not copied too, since every video that is prepared is
   * read. The stored trim is left as it is, so an in point may then lie past the end, and
   * [TapePart.length] is nothing for it until the part is fitted.
   */
  suspend fun setSourceLength(
    part: PartId,
    length: Duration,
  )

  /**
   * Takes the date and the frame of tape [id] again from the video that is first on it now, for a
   * tape still being made whose first video did not stay on it. A frame that video cannot
   * give is provisional.
   */
  suspend fun settleFromFirstVideo(id: TapeId)

  suspend fun setReady(
    tape: TapeId,
    part: PartId,
    ready: Boolean,
  )

  /** Changes the name and the sleeve in one write. A null [name] puts the tape back to its date. */
  suspend fun relabel(
    id: TapeId,
    name: String?,
    sleeve: Sleeve,
    style: SleeveStyle,
    stickers: List<LabelSticker>,
  )

  /** Records what the picture on the label of tape [id] was taken from, once the picture is in place. */
  suspend fun setLabelSource(
    id: TapeId,
    source: LabelSource,
  )

  /**
   * The day read from video [part] after tape [id] was made without one. It is the tape's date, and
   * the video's too unless the video has one, and both are written or neither is.
   */
  suspend fun setRecordedAt(
    id: TapeId,
    part: PartId,
    recordedAt: Instant,
  )

  suspend fun setLook(
    id: TapeId,
    look: VhsLook,
  )

  /** Stamps the tape as played now. */
  suspend fun markPlayed(id: TapeId)

  /**
   * Takes tape [id] off the shelf. Null when it was not on it, and nothing changed, and when none of
   * its videos could be read back, when it is gone with what was kept for it and cannot be restored.
   */
  suspend fun remove(id: TapeId): RemovedTape?

  /**
   * Puts back a tape that was removed, with every video and trim it had, unless the shelf
   * would then hold more than [mostOnShelf] videos, which is null for a shelf with no limit.
   */
  suspend fun restore(
    tape: Tape,
    mostOnShelf: Int? = null,
  ): TapeRestore

  /**
   * Deletes what the app kept for a removed [tape], once it can no longer be restored. A
   * video that another tape holds is kept.
   */
  suspend fun discard(tape: Tape)

  /**
   * Deletes what the app kept for tapes that are not on the shelf. A removal leaves that behind
   * when the app closes before [discard].
   */
  suspend fun sweep()

  /** Removes every tape and what the app kept for them: labels and kept videos. */
  suspend fun clear()
}

/** A video to put on a tape, as it was read. */
data class NewPart(
  val video: VideoRef,
  val sourceLength: Duration,
  val recordedAt: Instant?,
  /** The picture as it is shown, null when the video was not read. */
  val displaySize: IntSize? = null,
)

/** What putting a removed part back takes. */
data class RemovedPart(
  val tape: TapeId,
  val part: TapePart,
  val position: Int,
  /** How many videos the whole shelf held with it, which an Undo may bring the shelf back to. */
  val videosOnShelf: Int,
)

/** What putting a removed tape back takes. */
data class RemovedTape(
  val tape: Tape,
  /** How many videos the whole shelf held with it, which an Undo may bring the shelf back to. */
  val videosOnShelf: Int,
)

/** What putting a removed part back came to. */
enum class PartRestore {
  Restored,

  /** The tape was removed meanwhile. */
  TapeGone,

  /** The tape holds that video again, and a video is on a tape once. */
  AlreadyOnTape,

  /** The tape reached [TapeLimits.MostVideos] meanwhile. */
  TapeFull,

  /** A guest's shelf has no room for the video any more. */
  ShelfFull,
}

/** What putting a removed tape back came to. */
enum class TapeRestore {
  Restored,

  /** A guest's shelf has no room for the tape's videos any more. */
  ShelfFull,
}
