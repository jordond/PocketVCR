package com.pocketvcr.core.domain.tape

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.platform.background.BackgroundCover
import com.pocketvcr.core.platform.media.HeldCopy
import com.pocketvcr.core.platform.media.MediaError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.jvm.JvmInline
import kotlin.time.Duration

@Immutable
sealed interface PrepareProgress {
  /** Behind another video being prepared, or an export that is running. */
  data object Waiting : PrepareProgress

  data class Downloading(
    val fraction: Float,
  ) : PrepareProgress

  data class Copying(
    val fraction: Float,
  ) : PrepareProgress

  data object Ready : PrepareProgress

  /**
   * It was stopped before it was made, by the background cover's Cancel or by the system a second
   * time with nothing made ready since, and it is still on its tape. Only the queue says this, of
   * a part nothing is being done for: it is held until the app next comes to the front or the user
   * asks for it, and its entry goes when it is taken up, or when it needs no copy any more.
   */
  data object Stopped : PrepareProgress

  /** The part is not marked ready and nothing is taken off the tape: the caller decides. */
  data class Failed(
    val reason: MediaError,
  ) : PrepareProgress
}

/** How far making a copy has got, or null when the step says nothing of that. */
val PrepareProgress.fraction: Float?
  get() =
    when (this) {
      is PrepareProgress.Downloading -> this.fraction
      is PrepareProgress.Copying -> this.fraction
      PrepareProgress.Waiting, PrepareProgress.Ready, PrepareProgress.Stopped, is PrepareProgress.Failed -> null
    }

/** [fraction], and 1 once the video is ready, for a caller that counts a finished one. */
val PrepareProgress.fractionDone: Float?
  get() = if (this == PrepareProgress.Ready) 1f else fraction

/** Waiting its turn or being made, which is neither ended, stopped nor failed. */
val PrepareProgress.inFlight: Boolean
  get() =
    when (this) {
      PrepareProgress.Waiting, is PrepareProgress.Downloading, is PrepareProgress.Copying -> true
      PrepareProgress.Ready, PrepareProgress.Stopped, is PrepareProgress.Failed -> false
    }

/**
 * Its copy is not there to play: it is [inFlight], it was stopped and is held, or it failed. Such a
 * part does not count as ready, whatever [TapePart.ready] says, since that is left set while a copy
 * is made again and after that failed.
 */
val PrepareProgress.unmade: Boolean
  get() = this != PrepareProgress.Ready

/**
 * Makes one video on a tape ready: downloads it when it is only in iCloud, probes it, copies
 * it whole when [CopyRule] says so, probes the copy before trusting it, and marks the part ready.
 * It runs one video at a time, behind a running export.
 */
interface PrepareVideo {
  /**
   * Prepares [part] of [tape] while the flow is collected, ending in [PrepareProgress.Ready] or
   * [PrepareProgress.Failed]. A copy another tape already holds is used as it is. Cancelling the
   * collector cancels the work, leaves no half-made copy and does not mark the part ready. It
   * runs under [cover] when the caller holds one for several videos, and under one of its own when
   * not.
   */
  fun prepare(
    tape: TapeId,
    part: TapePart,
    rule: CopyRule,
    cover: BackgroundCover? = null,
  ): Flow<PrepareProgress>
}

sealed interface CopyOutcome {
  /** [copy] plays at [size] and is as long as the whole video, which now measures [length]. */
  data class Prepared(
    val copy: VideoRef,
    val size: IntSize,
    val length: Duration,
  ) : CopyOutcome

  data class Failed(
    val reason: MediaError,
  ) : CopyOutcome
}

/** Whose background cover a copy asked for by name is made under. */
enum class CopyCover {
  /** The queue's own, whose Cancel stops everything the queue is making. */
  Queue,

  /** One the asker holds, as an export does: the queue opens none, and only the asker leaving stops the copy. */
  Askers,
}

@JvmInline
value class PrepareBatch(
  val value: Int,
)

@Immutable
data class PreparingPart(
  val batch: PrepareBatch,
  val tape: TapeId,
  val part: PartId,
  val progress: PrepareProgress,
)

/**
 * How a batch ended, however it did: [parts] are all of its parts in the order they ran, [ready]
 * and [failed] those that got that far, and the rest were not reached when it was [cancelled], which
 * is every stop. It was [undone] when [PrepareParts.cancel] stopped it, which for an add put the
 * tape back as it was; a stop by the cover or the system left its videos on the tape. By the
 * time it is sent the tape has been put right: see [PrepareParts].
 */
@Immutable
data class PrepareResult(
  val batch: PrepareBatch,
  val tape: TapeId,
  val parts: List<PartId>,
  val ready: List<PartId>,
  val failed: Map<PartId, MediaError>,
  val cancelled: Boolean,
  val undone: Boolean = false,
)

/**
 * The queue that makes videos ready, and the one place that decides what may come off a tape
 *: only the videos a live [add] put there, and a tape only when that [add] made it. Work it
 * finds for itself, a part a dead process left unready, is adopted and never removed, since the
 * user had that video and a failure must not cost them it; its entry stays in [parts] as Failed
 * until it is [dismiss]ed, which is what keeps it from being tried again, so no part is left
 * unready with nothing queued for it and nothing to be seen.
 *
 * A part stays ready while its copy is made again, so a tape that played goes on playing:
 * [TapePart.ready] says the video was prepared once, and not that its copy is held now. Work the
 * system stopped is taken up again at once when the app is in front, and when it next comes there
 * when it is not; work that is stopped a second time with no video made ready since is held, so a
 * stop that repeats is not answered without end. Work the cover's Cancel stopped is the user's to
 * stop, and is held too; that Cancel takes nothing off a tape, also not the videos of a live [add]
 * nor the tape it made, which only [cancel] does. A held part still on its tape stays in [parts] as
 * [PrepareProgress.Stopped] until the next time the app comes to the front (which a screen that is
 * stopped for a moment and started again is not), or until the user asks: an [add] to its tape, a
 * copy of it asked for by name ([copyFor]), which an export does for every video and the player
 * and the trim screen do only for a video already marked ready, or a [retry] of it, which is how a
 * list tries it again. So no part of a tape waits with nothing queued, nothing to be seen and no
 * way forward. On iOS every stop of the cover is told as the system's, so the Cancel rule is
 * Android's.
 *
 * It belongs to the app and not to a screen, so the work goes on when the user leaves one. It
 * watches the shelf: a part that is on no tape is dropped from the queue, and a copy nothing
 * holds is deleted by the repository, not here.
 */
interface PrepareParts {
  /**
   * The parts of every batch that has not finished, in the order they run: those waiting or being
   * prepared, those that are ready while others of their batch are not, those that failed until
   * they are [dismiss]ed, and those that were stopped and are held ([PrepareProgress.Stopped])
   * until they are taken up. A batch that ends with all of them ready leaves, and one that is cancelled
   * leaves its failures behind.
   */
  val parts: StateFlow<List<PreparingPart>>

  /** One result for each batch that ends, and the last few are replayed to a collector that comes late. */
  val results: SharedFlow<PrepareResult>

  /**
   * Runs [commit], which puts the videos on [tape] (or makes a new tape when [tape] is null, and
   * returns its id), and queues the new parts, and the ones that now need a copy. The add is
   * registered before [commit] runs, so the shelf's change does not queue the same parts as work
   * of its own and lose what the add knows. A part that fails is taken off and the others are
   * kept; a video the tape already had that cannot be prepared reverts the whole add, unless it
   * is gone or cannot be reached, when it is left as it is and the others are added; a tape this
   * add made goes when none is left, and takes its date and frame from the first video that stays
   *; a tape that was on the shelf already never goes; [cancel] of the batch puts the tape
   * back as it was, and nothing else does: a stop by the system or by the cover's Cancel leaves the
   * parts on the tape unready to be taken up later. A copy that ends interrupted is a system stop. Null when there is nothing to
   * queue.
   */
  suspend fun add(
    tape: TapeId?,
    commit: suspend () -> TapeId,
  ): PrepareBatch?

  /**
   * The copy of [part]'s video that is played in place of it: found, probed and checked
   * whole, or made when it is missing, stale, cut short or does not play, whatever [TapePart.ready]
   * says. A copy already held is given at once, behind nothing. Otherwise it is made as a copy is,
   * whatever the part's size and the tape's make-up, and marked ready on success as for any prepared
   * video; it keeps no entry in [parts].
   *
   * It is made once for each part however many ask: a copy the queue or another asker is making is
   * waited for. A copy already held is given silently, and an asker that must wait is told
   * [PrepareProgress.Waiting] before it waits, then the latest step of what it joins; a stream it
   * joins may say Waiting again after progress, so a caller that shows how far it is must not let
   * the figure go back. [progress] may be called on any thread, and before this returns. The copy
   * is stopped when its last asker leaves, unless the queue owns it; an asker that arrives after
   * that waits for the stop and makes its own. Two parts of one video are not joined: the
   * one-video-at-a-time turn of preparing serialises them.
   *
   * [CopyOutcome.Failed] with `MediaError.Interrupted` also means the background cover's Cancel or a
   * system stop. That is so too for an asker under the queue's cover that waited on the queue's own
   * making of the part when it was stopped and held: the Cancel is not answered with a new copy
   *. An asker that comes when the part is held already asks for it, and is given one. The trim screen plays a copy always, also for a tape of one whole video, which has
   * none until it is trimmed, and asks here; reopening it while the copy is being made joins
   * that making. [CopyOutcome.Prepared] carries the copy, already checked.
   *
   * With [CopyCover.Askers] a copy this starts is made under the asker's cover: the queue's cover
   * is not opened for it and its Cancel does not stop it, and a making it joined that was stopped
   * that way is made again for it. When that asker leaves and others still wait, the copy goes on
   * under the queue's cover and within reach of its Cancel.
   */
  suspend fun copyFor(
    tape: TapeId,
    part: TapePart,
    cover: CopyCover = CopyCover.Queue,
    progress: (PrepareProgress) -> Unit = {},
  ): CopyOutcome

  /**
   * The copy stored for [part]'s video as it is now, found, probed and checked whole, or null.
   * Nothing is made and nothing is fetched: for a video that is not on the device, the copy the
   * platform can name without reading the video is taken, with the length stored for the part.
   */
  suspend fun held(part: TapePart): HeldCopy?

  /**
   * Stops [batch] and undoes it: an add puts its tape back as it was, and a tape it made goes. It
   * is the taping card's own Cancel, while the card is up, and the only stop that takes a video off
   *. A batch that has ended already is not undone, and its result says which it was.
   */
  fun cancel(batch: PrepareBatch)

  /**
   * The failure of [part] has been seen: its entry goes, also when the part was left off its tape,
   * and a part that is still on its tape is tried again as [retry] does.
   */
  fun dismiss(part: PartId)

  /**
   * Makes [part] ready again after it failed or was stopped ([PrepareProgress.Stopped]) on its
   * tape: its entry goes and it is queued as work the queue finds for itself, so it is never taken
   * off the tape, wherever the app is, since the user asked. Nothing is queued for a part
   * that is on no tape, which keeps its failure to be seen, nor for one that is being made ready
   * already, nor for one that is ready with no entry to let go.
   */
  fun retry(part: PartId)
}

/**
 * The parts of [tape] whose copy is waited for or being made, was stopped and is held, or failed
 * ([unmade]). Such a part does not count as ready and its row does not say it plays, whatever
 * [TapePart.ready] says, since that is left set while a copy is made again.
 */
fun List<PreparingPart>.unmadeOn(tape: TapeId): Set<PartId> =
  filter { it.tape == tape && it.progress.unmade }.mapTo(mutableSetOf()) { it.part }

@Immutable
data class PrepareCount(
  val ready: Int,
  val of: Int,
)

/** Null when none of the tape's parts are queued. */
fun List<PreparingPart>.countFor(tape: TapeId): PrepareCount? {
  val mine = filter { it.tape == tape }
  return if (mine.isEmpty()) null else PrepareCount(mine.count { it.progress == PrepareProgress.Ready }, mine.size)
}
