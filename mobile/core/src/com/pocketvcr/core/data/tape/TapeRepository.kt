package com.pocketvcr.core.data.tape

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.LabelOrigin
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PartRestoreOutcome
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.RemovedTape
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.TapeRestoreOutcome
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.withTrim
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration
import kotlin.time.Instant

internal interface TapeRepository {
  /**
   * Gives every tape, the newest first.
   */
  val tapes: Flow<List<Tape>>

  /**
   * Gives null while tape [id] is not on the shelf.
   */
  fun tape(id: TapeId): Flow<Tape?>

  /**
   * Gives the tape already on the shelf when [first] is the only video on it, unless [reuse] is
   * [TapeReuse.Never]. A new tape holds that one video, ready, in [frame], and takes the next [Sleeve]
   * in rotation, in [case]. With a [label] it takes the label's name and sleeve instead. A null [frame] means the video's shape is not known: the tape takes [DefaultTapeFrame]
   * provisionally, and the shape of its first video once [setDisplaySize] finds one.
   */
  suspend fun add(
    first: NewPart,
    frame: PictureRatio? = null,
    reuse: TapeReuse = TapeReuse.Reuse,
    case: TapeCase = TapeCase.Sleeve,
    label: NewLabel? = null,
  ): Tape

  /**
   * Puts [videos] on the end of [tape], in order, not yet ready. Against the parts stored now, it skips
   * a video the tape holds already (also within [videos]) and stores only what fits under
   * [TapeLimits.MostVideos]. Gives the parts it stored, none when the tape is not on the shelf. The
   * guest's shelf limit is [AddParts]'s to check.
   */
  suspend fun addParts(
    tape: TapeId,
    videos: List<NewPart>,
  ): List<TapePart>

  /**
   * Takes [part] off [tape]. Gives null, with nothing changed, when it is the last one on the tape or
   * not on it. [held] is given its video before any other edit of the shelf can run, so an offer can
   * hold it before a discard looks at what the shelf holds.
   */
  suspend fun removePart(
    tape: TapeId,
    part: PartId,
    held: (List<VideoRef>) -> Unit = {},
  ): RemovedPart?

  /**
   * Puts a removed part back where it was, with its trim, unless the tape no longer takes it or the
   * shelf would then hold more than [mostOnShelf] videos. A null [mostOnShelf] is no limit.
   */
  suspend fun restorePart(
    removed: RemovedPart,
    mostOnShelf: Int? = null,
  ): PartRestoreOutcome

  /**
   * Deletes what the app kept for a removed part. Call it only once the part can no longer be put back.
   */
  suspend fun discardPart(removed: RemovedPart)

  /**
   * Puts the parts of [tape] in [order], which must hold each of them once. Gives the order before,
   * which undoes the move when given back, and the same order when [order] is not valid.
   */
  suspend fun moveParts(
    tape: TapeId,
    order: List<PartId>,
  ): List<PartId>

  /**
   * Stores a trim that [withTrim] has checked. A null [from] is the video's start, a null [to] its end.
   */
  suspend fun setTrim(
    tape: TapeId,
    part: PartId,
    from: Duration?,
    to: Duration?,
  )

  /**
   * Stores where [part]'s crop is cut from its video, [at] from 0 to 1 ([TapePart.cropAt]).
   */
  suspend fun setCropAt(
    tape: TapeId,
    part: PartId,
    at: Float,
  )

  /**
   * Stores how close [part]'s picture is cut, [zoom] from 1 ([TapePart.zoom]), and where the cut is taken
   * from both ways, each from 0 to 1 ([TapePart.cropAt], [TapePart.cropAcross]).
   */
  suspend fun setZoom(
    tape: TapeId,
    part: PartId,
    zoom: Float,
    at: Float,
    across: Float,
  )

  /**
   * Stores how [part]'s picture is turned and mirrored. A tape in the shape of its first video stays in
   * it when that video is turned onto its side or back.
   */
  suspend fun setTurn(
    tape: TapeId,
    part: PartId,
    turn: PictureTurn,
  )

  /**
   * Stores the picture size of [part]'s own video, read after the part was added. A part that has a
   * size keeps it, and a part not on the shelf is left alone. In the same write, the tape of [part]
   * takes its shape from its first video when its frame is provisional and that video has a size,
   * whichever part was passed.
   */
  suspend fun setDisplaySize(
    part: PartId,
    size: IntSize,
  )

  /**
   * Stores how long [part]'s own video measured when read to be copied. The platform's length at add,
   * for a video it had not read, can be frames off for an iCloud-only one, and a copy is held to this
   * length while its video is off the device. Every prepared video is read, so it is written for one
   * not copied too. The trim stays, so an in point may lie past the end, and [TapePart.length] is
   * nothing until the part is fitted.
   */
  suspend fun setSourceLength(
    part: PartId,
    length: Duration,
  )

  /**
   * Takes the date and the frame of tape [id] again from the video first on it now, for a tape still
   * being made whose first video did not stay on it. A frame that video cannot give is provisional.
   */
  suspend fun settleFromFirstVideo(id: TapeId)

  suspend fun setReady(
    tape: TapeId,
    part: PartId,
    ready: Boolean,
  )

  /**
   * Writes the name, the sleeve, the case and the stickers in one write. A null [name] puts the tape back to
   * its date.
   */
  suspend fun relabel(
    id: TapeId,
    name: String?,
    sleeve: Sleeve,
    style: SleeveStyle,
    case: TapeCase,
    stickers: List<LabelSticker>,
  )

  /**
   * Records what the label picture of tape [id] was taken from. Call it only once the picture is in place.
   */
  suspend fun setLabelOrigin(
    id: TapeId,
    origin: LabelOrigin,
  )

  /**
   * Stores the day read from video [part] after tape [id] was made without one. It is the tape's date,
   * and the video's too unless the video has one, and both are written or neither is.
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

  suspend fun markPlayed(id: TapeId)

  /**
   * Takes tape [id] off the shelf. Gives null, with nothing changed, when it was not on it. Gives null
   * too when none of its videos could be read back: it is then gone with what was kept for it and
   * cannot be restored. [held] is given its videos before any other edit of the shelf can run, as for
   * [removePart].
   */
  suspend fun remove(
    id: TapeId,
    held: (List<VideoRef>) -> Unit = {},
  ): RemovedTape?

  /**
   * Puts back a removed tape, with every video and trim it had, unless the shelf would then hold more
   * than [mostOnShelf] videos. A null [mostOnShelf] is no limit.
   */
  suspend fun restore(
    tape: Tape,
    mostOnShelf: Int? = null,
  ): TapeRestoreOutcome

  /**
   * Deletes what the app kept for a removed [tape]. Call it only once the tape can no longer be
   * restored. A video that another tape holds is kept.
   */
  suspend fun discard(tape: Tape)

  /**
   * Deletes what the app kept for tapes not on the shelf. A removal leaves that behind when the app
   * closes before [discard].
   */
  suspend fun sweep()

  /**
   * Removes every tape and what the app kept for them: labels and kept videos. A tape or a video
   * on an Undo offer goes too: the offer ends, and there is nothing left to put back.
   */
  suspend fun clear()
}
