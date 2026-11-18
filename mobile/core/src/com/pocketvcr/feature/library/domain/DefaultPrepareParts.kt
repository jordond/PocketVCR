package com.pocketvcr.feature.library.domain

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.tape.CopyCover
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareBatch
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PrepareResult
import com.pocketvcr.core.domain.tape.PrepareVideo
import com.pocketvcr.core.domain.tape.PreparingPart
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.copyRule
import com.pocketvcr.core.domain.tape.fraction
import com.pocketvcr.core.domain.tape.inFlight
import com.pocketvcr.core.domain.tape.preparing
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.background.ExportBackground
import com.pocketvcr.core.platform.background.NoBackgroundCover
import com.pocketvcr.core.platform.background.StoppedBy
import com.pocketvcr.core.platform.files.VideoDownloads
import com.pocketvcr.core.platform.media.HeldCopy
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.TapeCopies
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.held
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val Log = Logger.withTag("PrepareParts")

private const val StoppedBySystem = "The copy was interrupted, which is the system stopping the work"

/**
 * Runs in the app's scope, like the export session. A batch is one job that prepares its parts in
 * order. One background cover is held for the whole queue ([PrepareCover]). Batches queue behind
 * each other in [PrepareVideo], which takes one video at a time.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultPrepareParts(
  private val prepare: PrepareVideo,
  private val repository: TapeRepository,
  private val copies: TapeCopies,
  private val prober: VideoProber,
  private val downloads: VideoDownloads,
  private val failures: PrepareFailures,
  background: ExportBackground,
  private val foreground: AppForeground,
  private val scope: CoroutineScope,
) : PrepareParts {
  private val state = MutableStateFlow(emptyList<PreparingPart>())
  private val jobs = MutableStateFlow(emptyMap<PrepareBatch, Job>())
  private val running = MutableStateFlow(emptyMap<PartId, Job>())
  private val batches = MutableStateFlow(0)
  private val registered = MutableStateFlow(emptyList<Registered>())

  private val stops = PrepareStops()
  private val stoppedBySystem = MutableStateFlow(emptySet<PrepareBatch>())

  /** The batches [cancel] stopped, which is the one stop that undoes an add. */
  private val undone = MutableStateFlow(emptySet<PrepareBatch>())

  /** The batches made under an asker's own cover, which the queue's Cancel does not stop. */
  private val underAskersCover = MutableStateFlow(emptySet<PrepareBatch>())
  private val cover = PrepareCover(background, ::stopAll)
  private val copiesOf =
    PrepareCopies(
      queue = state,
      held = ::held,
      start = { tape, part, rule, cover ->
        enqueue(tape, Intent.Copy, false, listOf(part), listOf(part), listOf(part), rule, cover)
      },
      stop = { batch -> cancel(batch.id) },
      toTheQueue = { batch -> underAskersCover.update { it - batch.id } },
    )

  private val reconcile =
    PrepareReconcile(state, stops, registered, running, repository, copies, failures, foreground, scope) { tape, todo ->
      enqueue(tape.id, Intent.Adopt, createdTape = false, tape.parts, tape.parts, todo)
    }

  /** Two adds that each make a tape must not judge the same tape created. */
  private val addLock = Mutex()
  private val finished = MutableSharedFlow<PrepareResult>(replay = ResultReplay, extraBufferCapacity = ResultBuffer)

  override val parts: StateFlow<List<PreparingPart>> = state
  override val results: SharedFlow<PrepareResult> = finished

  init {
    scope.launch {
      repository.tapes
        .catch { Log.w(it) { "Reading the shelf failed" } }
        .collect { guarded("Reconciling with the shelf") { reconcile.run() } }
    }
    // The count is read and not each arrival, so one that falls while the last is handled is not lost.
    scope.launch {
      foreground.arrivals.filter { it > 0 }.collect {
        stops.arrived(release())
        guarded("Taking up what was stopped") { reconcile.run() }
      }
    }
  }

  override suspend fun add(
    tape: TapeId?,
    commit: suspend () -> TapeId,
  ): PrepareBatch? {
    val intent = Registered(tape)
    registered.update { it + intent }
    try {
      val (existing, made, after) =
        addLock.withLock {
          val shelf = repository.tapes.first()
          val made = commit()
          Triple(
            shelf.firstOrNull { it.id == made },
            made,
            repository
              .tape(made)
              .first()
              ?.parts
              .orEmpty(),
          )
        }
      val before = existing?.parts.orEmpty()
      val asked = after.mapTo(mutableSetOf()) { it.id }
      stops.asked(release { it in asked })
      val queued = state.value.mapTo(mutableSetOf()) { it.part }
      val wanted = preparing(before, after).filter { it.id !in queued && !(it.ready && copies.holds(it.video)) }
      val had = before.mapTo(mutableSetOf()) { it.id }
      val gone = wanted.filter { it.id in had }.let { held -> held - failures.reachable(held).toSet() }
      val todo = (wanted - gone.toSet()).sortedByDescending { it.ready }
      return enqueue(made, Intent.Add, createdTape = existing == null, before, after, todo)?.id
    } finally {
      registered.update { it - intent }
      scope.launch { guarded("Adopting what the add left") { reconcile.run() } }
    }
  }

  override suspend fun copyFor(
    tape: TapeId,
    part: TapePart,
    cover: CopyCover,
    progress: (PrepareProgress) -> Unit,
  ): CopyOutcome = copiesOf.copyFor(tape, part, cover, progress)

  override suspend fun held(part: TapePart): HeldCopy? = copies.held(part, prober, downloads)

  private fun enqueue(
    tape: TapeId,
    intent: Intent,
    createdTape: Boolean,
    before: List<TapePart>,
    after: List<TapePart>,
    todo: List<TapePart>,
    rule: CopyRule? = null,
    cover: CopyCover = CopyCover.Queue,
  ): Batch? {
    if (todo.isEmpty()) return null
    val id = PrepareBatch(batches.updateAndGet { it + 1 })
    val batch = Batch(id, tape, intent, createdTape, before, after, todo, rule, cover)
    if (cover == CopyCover.Askers) underAskersCover.update { it + id }
    if (intent != Intent.Copy) {
      state.update { it + todo.map { part -> PreparingPart(batch.id, tape, part.id, PrepareProgress.Waiting) } }
    }
    val job = scope.launch(start = CoroutineStart.LAZY) { process(batch) }
    job.invokeOnCompletion { cause -> scope.launch { conclude(batch, cancelled = cause != null) } }
    jobs.update { it + (batch.id to job) }
    job.start()
    return batch
  }

  /**
   * A part stays ready while its copy is made, so a tape that played goes on playing if the making
   * is stopped. A batch made under an asker's cover comes under the queue's, showing where it has
   * got to, when that asker leaves it to others.
   */
  private suspend fun CoroutineScope.process(batch: Batch) {
    val covered = MutableStateFlow(false)

    suspend fun comeUnderTheCover() {
      cover.enter()
      covered.value = true
    }
    if (batch.cover == CopyCover.Queue) comeUnderTheCover()
    val moving =
      if (covered.value) {
        null
      } else {
        launch {
          batch.cameUnderTheQueue.await()
          comeUnderTheCover()
          batch.heardLast?.let { report(it) }
        }
      }
    try {
      for (part in batch.todo) {
        if (batch.intent != Intent.Copy && !queued(batch, part.id)) continue
        var last: PrepareProgress? = null
        val rule = batch.rule ?: batch.after.copyRule(part)
        val child =
          launch {
            try {
              prepare.prepare(batch.tape, part, rule, NoBackgroundCover).collect { progress ->
                last = progress
                batch.heard(progress)
                set(batch, part.id, progress)
                if (covered.value) report(progress)
              }
            } catch (cancelled: CancellationException) {
              throw cancelled
            } catch (failure: Throwable) {
              val failed = PrepareProgress.Failed(MediaError.Unknown(failure.message ?: failure.toString()))
              last = failed
              set(batch, part.id, failed)
            }
          }
        running.update { it + (part.id to child) }
        child.join()
        running.update { it - part.id }
        val outcome = last
        if (outcome == PrepareProgress.Ready) made(batch, part.id)
        if (batch.intent == Intent.Copy) {
          batch.outcome.complete(
            when (outcome) {
              PrepareProgress.Ready -> BatchEnd.Made
              is PrepareProgress.Failed -> BatchEnd.Failed(outcome.reason)
              else -> BatchEnd.Failed(MediaError.Interrupted)
            },
          )
        } else if (outcome is PrepareProgress.Failed) {
          if (outcome.reason == MediaError.Interrupted) stopAsTheSystemDid(batch, part.id)
          if (fail(batch, part, outcome.reason)) break
        }
      }
    } finally {
      withContext(NonCancellable) {
        moving?.cancelAndJoin()
        if (covered.value) cover.leave()
      }
    }
  }

  /**
   * A copy that ends interrupted was stopped by the system, as when the app is switched away with
   * no cover attached. It is no failure of the video, so nothing is taken off and the
   * result does not name it as failed.
   */
  private suspend fun stopAsTheSystemDid(
    batch: Batch,
    part: PartId,
  ) {
    set(batch, part, PrepareProgress.Waiting)
    stoppedBySystem.update { it + batch.id }
    currentCoroutineContext().cancel(CancellationException(StoppedBySystem))
    currentCoroutineContext().ensureActive()
  }

  /**
   * Something was made ready, so the next stop is not one that only repeats, and a copy asked for
   * by name is no longer held, nor said to have failed. A copy is asked for by name only for a
   * video on its tape, never for one that was left off, so this never clears a left-off video's entry.
   */
  private fun made(
    batch: Batch,
    part: PartId,
  ) {
    stops.progressed()
    if (batch.intent == Intent.Copy) state.settle(part)
  }

  /**
   * Takes the entries of what was stopped and is held out of the queue, and says which they were. A
   * part is held by such an entry and by nothing else, so whoever lets it go takes it up.
   */
  private fun release(which: (PartId) -> Boolean = { true }): Set<PartId> {
    fun held(entry: PreparingPart) = entry.progress == PrepareProgress.Stopped && which(entry.part)
    return state.getAndUpdate { all -> all.filterNot(::held) }.filter(::held).mapTo(mutableSetOf()) { it.part }
  }

  /** The count is of the parts of batches still running, and not of failures waiting to be seen. */
  private suspend fun report(progress: PrepareProgress) {
    if (progress !is PrepareProgress.Downloading && progress !is PrepareProgress.Copying) return
    cover.report(progress.fraction) {
      val running = jobs.value.keys
      val all = state.value.filter { it.batch in running && it.progress !is PrepareProgress.Failed }
      CoverCount(done = all.count { it.progress == PrepareProgress.Ready }, total = all.size)
    }
  }

  /**
   * The cover's stop takes nothing off a tape, whoever stopped it: the parts stay to be taken
   * up later, at once after the system's stop and held after the user's Cancel. A copy made under
   * its asker's cover is neither's to stop.
   */
  private fun stopAll(by: StoppedBy) {
    val mine = jobs.value - underAskersCover.value
    if (by == StoppedBy.System) stoppedBySystem.update { it + mine.keys }
    mine.values.forEach { it.cancel() }
  }

  /**
   * Only a part a live add put on the tape comes off, and a tape comes off only if that add made it
   *. A video the tape already had that cannot be prepared reverts the whole add, unless it
   * cannot be reached: one that was ready before is left for the next time the app comes to the
   * front, and one that was not keeps its Failed entry, so it does not wait with nothing queued and
   * nothing to be seen. True when the batch stops. A part that failed is kept from being tried again by its Failed entry and by
   * nothing else, so it is tried again once that is seen.
   */
  private suspend fun fail(
    batch: Batch,
    part: TapePart,
    reason: MediaError,
  ): Boolean {
    if (batch.intent != Intent.Add) return false
    return when (failures.judge(batch, part)) {
      Verdict.TakeOff -> {
        guarded("Taking a failed part off") { failures.takeOff(batch, part.id) }
        false
      }
      Verdict.LeaveOut -> {
        if (part.ready) {
          stops.unreachable(part.id)
          batch.forgave(part.id)
          state.update { all -> all.filterNot { it.batch == batch.id && it.part == part.id } }
        }
        false
      }
      Verdict.Revert -> {
        revert(batch, reason)
        true
      }
    }
  }

  /** The tape exactly as it was: the added videos off, each with a Failed entry. */
  private suspend fun revert(
    batch: Batch,
    reason: MediaError,
  ) {
    batch.reverted(reason)
    state.update { all ->
      all
        .filter { it.batch != batch.id || it.part in batch.added }
        .map { if (it.batch == batch.id) it.copy(progress = PrepareProgress.Failed(reason)) else it }
    }
    guarded("Putting the tape back") { failures.putBack(batch) }
  }

  /**
   * A batch that was stopped leaves the parts it had not finished to be taken up again: at once
   * while the app is in front when the system stopped it, the first time. When the system stopped
   * it again with nothing made ready since, or the cover's Cancel did, they keep an entry that says
   * they were stopped, so that the stop holds, can be seen and can be tried again; the videos of a
   * live add are among them, since the cover's Cancel takes none off. Only [cancel] undoes an
   * add, and that wins over a stop that fell with it. Its failures stay to be seen.
   */
  private suspend fun conclude(
    batch: Batch,
    cancelled: Boolean,
  ) {
    val bySystem = batch.id in stoppedBySystem.value
    val queued = batch.intent != Intent.Copy
    // Out of jobs first: a cancel from here on finds no job, so it is not taken for an undo nor left in undone.
    jobs.update { it - batch.id }
    val undo = batch.id in undone.getAndUpdate { it - batch.id } && cancelled && queued
    stoppedBySystem.update { it - batch.id }
    underAskersCover.update { it - batch.id }
    val mine = state.value.filter { it.batch == batch.id }
    val unfinished = mine.filter { it.progress.inFlight }.map { it.part }
    val parked =
      when {
        !cancelled || !queued || undo -> emptySet()
        bySystem -> stops.bySystem(unfinished)
        else -> unfinished.toSet()
      }
    if (undo && batch.intent == Intent.Add) guarded("Putting the tape back") { failures.putBack(batch) }
    batch.outcome.complete(BatchEnd.Failed(MediaError.Interrupted))
    if (batch.intent == Intent.Copy) copiesOf.making.update { it - batch.todo.map { part -> part.id }.toSet() }
    finished.tryEmit(
      PrepareResult(
        batch = batch.id,
        tape = batch.tape,
        parts = batch.todo.map { it.id },
        ready = batch.ready,
        failed = batch.failed,
        cancelled = cancelled,
        undone = undo,
      ),
    )
    state.update { all -> (if (cancelled) all.afterStopOf(batch, undo, parked) else all).withoutFinished() }
    if (cancelled) guarded("Taking up what was stopped") { reconcile.run() }
  }

  override fun cancel(batch: PrepareBatch) {
    undone.update { it + batch }
    val job = jobs.getAndUpdate { it - batch }[batch]
    if (job == null) undone.update { it - batch } else job.cancel()
  }

  override fun dismiss(part: PartId) = reconcile.dismiss(part)

  override fun retry(part: PartId) = reconcile.retry(part)

  private fun queued(
    batch: Batch,
    part: PartId,
  ): Boolean = state.value.any { it.batch == batch.id && it.part == part }

  /** A copy asked for by name has no entry and tells its asker how it went, so its result names no failure. */
  private fun set(
    batch: Batch,
    part: PartId,
    progress: PrepareProgress,
  ) {
    if (batch.intent == Intent.Copy) return
    batch.reached(part, progress)
    state.update { all ->
      all.map { if (it.batch == batch.id && it.part == part) it.copy(progress = progress) else it }
    }
  }
}
