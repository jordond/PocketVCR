package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.BatchSummary
import com.pocketvcr.core.model.tape.prepare.CopyCover
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.HeldCopy
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Queues the videos to make ready, and alone decides what may come off a tape: only the videos a live [add] put there,
 * and a tape only when that [add] made it. Work it finds for itself, a part a dead process left unready, is adopted and
 * never removed, since a failure must not cost the user a video they had. So no part waits unready with nothing
 * queued, nothing to be seen and no way forward: a failed part keeps a Failed entry in [parts] until [dismiss]ed, and
 * a held part on its tape keeps a [PrepareProgress.Stopped] entry until the app next comes to the front (not a screen
 * stopped and started for a moment) or the user asks with an [add] to its tape, a [copyFor] or a [retry].
 *
 * A part stays ready while its copy is made again, so a tape that played goes on playing: [TapePart.ready] says the
 * video was prepared once, not that its copy is held now. Work the system stopped is taken up again at once when the
 * app is in front, or when it next comes there. Work stopped again with no video made ready since is held, so a stop
 * that repeats is not answered without end. Work the cover's Cancel stopped is held too, and nothing comes off its
 * tape. On iOS every stop of the cover is reported as the system's, so the Cancel rule is Android's.
 *
 * Lives in the app scope, so the work goes on when the user leaves a screen. A part on no tape is dropped from the
 * queue. The repository, not this, deletes a copy nothing holds.
 */
internal interface PrepareParts {
  /**
   * Lists the parts of every unfinished batch in run order: waiting or being prepared, ready while others of their
   * batch are not, failed until [dismiss]ed, and stopped and held ([PrepareProgress.Stopped]) until taken up. A batch
   * that ends all ready leaves. One that is cancelled leaves its failures behind.
   */
  val parts: StateFlow<List<PreparingPart>>

  /**
   * Emits one summary per batch that ends, and replays the last few to a collector that comes late.
   */
  val results: SharedFlow<BatchSummary>

  /**
   * Runs [commit], which puts the videos on [tape] (or makes a new tape when [tape] is null and returns its id), then
   * queues the new parts and the ones that now need a copy. Null when there is nothing to queue.
   *
   * The add is registered before [commit] runs, so the shelf's change does not queue the same parts as work of its own
   * and lose what the add knows. A part that fails is taken off and the others kept. A video the tape already had that
   * cannot be prepared reverts the whole add, unless it is gone or out of reach: then it is left as it is. A tape this
   * add made goes when none is left, and takes its date and frame from the first video that stays. A tape already on
   * the shelf never goes. A copy that ends interrupted counts as a system stop.
   */
  suspend fun add(
    tape: TapeId?,
    commit: suspend () -> TapeId,
  ): PrepareBatch?

  /**
   * Gives the copy of [part]'s video that plays in its place: found, probed and checked whole, or made when it is
   * missing, stale, cut short or does not play, whatever [TapePart.ready] says. A copy already held is given at once
   * and silently. Otherwise it is made whatever the part's size and the tape's make-up, and marked ready on success. It
   * keeps no entry in [parts].
   *
   * It is made once per part however many ask: an asker waits for a copy the queue or another asker is making. An
   * asker that must wait is told [PrepareProgress.Waiting] first, then the latest step of what it joins. A joined
   * stream may say Waiting again after progress, so a caller that shows how far it is must not let the figure go back.
   * [progress] may be called on any thread, and before this returns. The copy stops when its last asker leaves, unless
   * the queue owns it. An asker that arrives after that waits for the stop and makes its own. Two parts of one video
   * are not joined: the one-video-at-a-time turn of preparing serialises them.
   *
   * [CopyOutcome.Failed] with `MediaError.Interrupted` also means the background cover's Cancel or a system stop. That
   * holds too for an asker under the queue's cover that waited on the queue's own making of the part when it was
   * stopped and held: the Cancel is not answered with a new copy. An asker that comes while the part is held (Stopped)
   * counts as asking for it and is given one. An export asks for every video, the player and the trim screen only for
   * one already marked ready. The trim screen asks also for a tape of one whole video, which has no copy until it is
   * trimmed, and reopening it while the copy is being made joins that making.
   *
   * With [CopyCover.Askers] a copy this starts is made under the asker's cover: the queue's cover is not opened for it
   * and its Cancel does not stop it, and a joined making that was stopped that way is made again for it. When that
   * asker leaves and others still wait, the copy goes on under the queue's cover and within reach of its Cancel.
   */
  suspend fun copyFor(
    tape: TapeId,
    part: TapePart,
    cover: CopyCover = CopyCover.Queue,
    progress: (PrepareProgress) -> Unit = {},
  ): CopyOutcome

  /**
   * Gives the copy stored for [part]'s video as it is now, found, probed and checked whole, or null. Makes and fetches
   * nothing: for a video not on the device it takes the copy the platform can name without reading the video, with
   * the length stored for the part.
   */
  suspend fun held(part: TapePart): HeldCopy?

  /**
   * Stops [batch] and undoes it: an add puts its tape back as it was, and a tape it made goes. Called by the taping
   * card's own Cancel while the card is up, and the only stop that takes a video off. A batch that has already ended
   * is not undone, and its result says which it was.
   */
  fun cancel(batch: PrepareBatch)

  /**
   * Marks the failure of [part] seen: its entry goes, also when the part was left off its tape, and a part still on
   * its tape is tried again as [retry] does.
   */
  fun dismiss(part: PartId)

  /**
   * Makes [part] ready again after it failed or was stopped ([PrepareProgress.Stopped]) on its tape. Its entry goes
   * and it is queued as work the queue found for itself, so it is never taken off the tape, wherever the app is, since
   * the user asked. Queues nothing for a part on no tape, which keeps its failure to be seen, nor for one already being
   * made ready, nor for one that is ready with no entry to let go.
   */
  fun retry(part: PartId)

  /**
   * Stops making [part] ready and drops its entry, for a part whose video was taken back out of it. Returns once the
   * work has stopped, so it no longer marks the part ready.
   */
  suspend fun abandon(part: PartId)
}
