package com.pocketvcr.core.domain.tape.prepare

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.background.StoppedBy
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.BatchEnding
import com.pocketvcr.core.model.tape.prepare.BatchSummary
import com.pocketvcr.core.model.tape.prepare.CopyCover
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.HeldCopy
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.model.tape.prepare.copyRule
import com.pocketvcr.core.model.tape.prepare.fraction
import com.pocketvcr.core.model.tape.prepare.inFlight
import com.pocketvcr.core.model.tape.prepare.preparing
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.background.BackgroundCovers
import com.pocketvcr.core.platform.background.NoBackgroundCover
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.media.copies.TapeCopies
import com.pocketvcr.core.platform.media.copies.held
import com.pocketvcr.core.platform.video.VideoDownloads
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

internal const val ResultBuffer = 16
internal const val ResultReplay = 4

private val Log = Logger.withTag("PrepareParts")

private const val StoppedBySystem = "The copy was interrupted, which is the system stopping the work"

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
  covers: BackgroundCovers,
  private val foreground: AppForeground,
  private val scope: CoroutineScope,
) : PrepareParts {
  private val state = MutableStateFlow(emptyList<PreparingPart>())
  private val jobs = MutableStateFlow(emptyMap<PrepareBatch, Job>())
  private val running = MutableStateFlow(emptyMap<PartId, Job>())
  private val batches = MutableStateFlow(0)
  private val pendingAdds = MutableStateFlow(emptyList<PendingAdd>())

  private val stops = PrepareStops()
  private val stoppedBySystem = MutableStateFlow(emptySet<PrepareBatch>())

  private val undoneByCancel = MutableStateFlow(emptySet<PrepareBatch>())

  private val underAskersCover = MutableStateFlow(emptySet<PrepareBatch>())
  private val cover = PrepareCover(covers, ::stopAll)
  private val copiesOf =
    PrepareCopies(
      queue = state,
      held = ::held,
      start = { tape, part, rule, cover ->
        enqueue(tape, BatchIntent.Copy, false, listOf(part), listOf(part), listOf(part), rule, cover)
      },
      stop = { batch -> cancel(batch.id) },
      toTheQueue = { batch -> underAskersCover.update { it - batch.id } },
    )

  private val reconcile =
    PrepareReconcile(
      state,
      stops,
      pendingAdds,
      running,
      repository,
      copies,
      failures,
      foreground,
      scope,
    ) { tape, todo ->
      enqueue(tape.id, BatchIntent.Adopt, createdTape = false, tape.parts, tape.parts, todo)
    }

  // Two adds that each make a tape must not both judge the same tape created.
  private val addLock = Mutex()
  private val finished = MutableSharedFlow<BatchSummary>(replay = ResultReplay, extraBufferCapacity = ResultBuffer)

  override val parts: StateFlow<List<PreparingPart>> = state
  override val results: SharedFlow<BatchSummary> = finished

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
    val pending = PendingAdd(tape)
    pendingAdds.update { it + pending }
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
      return enqueue(made, BatchIntent.Add, createdTape = existing == null, before, after, todo)?.id
    } finally {
      pendingAdds.update { it - pending }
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
    intent: BatchIntent,
    createdTape: Boolean,
    before: List<TapePart>,
    after: List<TapePart>,
    todo: List<TapePart>,
    rule: CopyRule? = null,
    cover: CopyCover = CopyCover.Queue,
  ): RunningBatch? {
    if (todo.isEmpty()) return null
    val id = PrepareBatch(batches.updateAndGet { it + 1 })
    val batch = RunningBatch(id, tape, intent, createdTape, before, after, todo, rule, cover)
    if (cover == CopyCover.Askers) underAskersCover.update { it + id }
    if (intent != BatchIntent.Copy) {
      state.update { it + todo.map { part -> PreparingPart(batch.id, tape, part.id, PrepareProgress.Waiting) } }
    }
    val job = scope.launch(start = CoroutineStart.LAZY) { process(batch) }
    job.invokeOnCompletion { cause -> scope.launch { conclude(batch, cancelled = cause != null) } }
    jobs.update { it + (batch.id to job) }
    job.start()
    return batch
  }

  private suspend fun CoroutineScope.process(batch: RunningBatch) {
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
        if (batch.intent != BatchIntent.Copy && !queued(batch, part.id)) continue
        var last: PrepareProgress? = null
        val rule = batch.ruleOverride ?: batch.after.copyRule(part)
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
        if (batch.intent == BatchIntent.Copy) {
          batch.outcome.complete(
            when (outcome) {
              PrepareProgress.Ready -> BatchOutcome.Made
              is PrepareProgress.Failed -> BatchOutcome.Failed(outcome.reason)
              else -> BatchOutcome.Failed(MediaError.Interrupted)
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
   * Treats a copy that ended interrupted as stopped by the system, as when the app is switched away with no cover
   * attached. It is no failure of the video, so nothing is taken off and the result does not name it as failed.
   */
  private suspend fun stopAsTheSystemDid(
    batch: RunningBatch,
    part: PartId,
  ) {
    set(batch, part, PrepareProgress.Waiting)
    stoppedBySystem.update { it + batch.id }
    currentCoroutineContext().cancel(CancellationException(StoppedBySystem))
    currentCoroutineContext().ensureActive()
  }

  /**
   * Marks that something was made ready, so the next stop is not one that only repeats, and a copy asked for by name is
   * no longer held nor said to have failed. A copy is asked for by name only for a video on its tape, never for one
   * left off, so this never clears a left-off video's entry.
   */
  private fun made(
    batch: RunningBatch,
    part: PartId,
  ) {
    stops.progressed()
    if (batch.intent == BatchIntent.Copy) state.settle(part)
  }

  /**
   * Takes the entries of what was stopped and is held out of the queue, and gives their parts. Such an entry is all
   * that holds a part, so whoever lets it go takes it up.
   */
  private fun release(which: (PartId) -> Boolean = { true }): Set<PartId> {
    fun held(entry: PreparingPart) = entry.progress == PrepareProgress.Stopped && which(entry.part)
    return state.getAndUpdate { all -> all.filterNot(::held) }.filter(::held).mapTo(mutableSetOf()) { it.part }
  }

  private suspend fun report(progress: PrepareProgress) {
    if (progress !is PrepareProgress.Downloading && progress !is PrepareProgress.Copying) return
    cover.report(progress.fraction) {
      val running = jobs.value.keys
      val all = state.value.filter { it.batch in running && it.progress !is PrepareProgress.Failed }
      CoverCount(done = all.count { it.progress == PrepareProgress.Ready }, total = all.size)
    }
  }

  private fun stopAll(by: StoppedBy) {
    val mine = jobs.value - underAskersCover.value
    if (by == StoppedBy.System) stoppedBySystem.update { it + mine.keys }
    mine.values.forEach { it.cancel() }
  }

  /**
   * True when the batch stops. A video the tape already had that is out of reach is left for the next time the app
   * comes to the front when it was ready before, and keeps its Failed entry when it was not. Only that entry keeps a
   * failed part from being tried again, so it is tried again once the failure is seen.
   */
  private suspend fun fail(
    batch: RunningBatch,
    part: TapePart,
    reason: MediaError,
  ): Boolean {
    if (batch.intent != BatchIntent.Add) return false
    return when (failures.judge(batch, part)) {
      FailureVerdict.TakeOff -> {
        guarded("Taking a failed part off") { failures.takeOff(batch, part.id) }
        false
      }
      FailureVerdict.LeaveOut -> {
        if (part.ready) {
          stops.unreachable(part.id)
          batch.forgave(part.id)
          state.update { all -> all.filterNot { it.batch == batch.id && it.part == part.id } }
        }
        false
      }
      FailureVerdict.Revert -> {
        revert(batch, reason)
        true
      }
    }
  }

  private suspend fun revert(
    batch: RunningBatch,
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
   * Holds with a Stopped entry the unfinished parts, a live add's videos among them, of a batch the cover's Cancel
   * stopped or the system stopped again with nothing made ready since. Only [cancel] undoes an add, and it wins over a
   * stop that fell with it.
   */
  private suspend fun conclude(
    batch: RunningBatch,
    cancelled: Boolean,
  ) {
    val bySystem = batch.id in stoppedBySystem.value
    val queued = batch.intent != BatchIntent.Copy
    // Out of jobs first: a cancel from here on finds no job, so it is not taken for an undo nor left in undoneByCancel.
    jobs.update { it - batch.id }
    val undo = batch.id in undoneByCancel.getAndUpdate { it - batch.id } && cancelled && queued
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
    if (undo && batch.intent == BatchIntent.Add) guarded("Putting the tape back") { failures.putBack(batch) }
    batch.outcome.complete(BatchOutcome.Failed(MediaError.Interrupted))
    if (batch.intent == BatchIntent.Copy) copiesOf.making.update { it - batch.todo.map { part -> part.id }.toSet() }
    finished.tryEmit(
      BatchSummary(
        batch = batch.id,
        tape = batch.tape,
        parts = batch.todo.map { it.id },
        ready = batch.ready,
        failed = batch.failed,
        ending =
          when {
            undo -> BatchEnding.Undone
            cancelled -> BatchEnding.Stopped
            else -> BatchEnding.Finished
          },
      ),
    )
    state.update { all -> (if (cancelled) all.afterStopOf(batch, undo, parked) else all).withoutFinished() }
    if (cancelled) guarded("Taking up what was stopped") { reconcile.run() }
  }

  override fun cancel(batch: PrepareBatch) {
    undoneByCancel.update { it + batch }
    val job = jobs.getAndUpdate { it - batch }[batch]
    if (job == null) undoneByCancel.update { it - batch } else job.cancel()
  }

  override fun dismiss(part: PartId) = reconcile.dismiss(part)

  override fun retry(part: PartId) = reconcile.retry(part)

  override suspend fun abandon(part: PartId) = reconcile.abandon(part)

  private fun queued(
    batch: RunningBatch,
    part: PartId,
  ): Boolean = state.value.any { it.batch == batch.id && it.part == part }

  // A copy asked for by name has no entry and tells its asker how it went, so its result names no failure.
  private fun set(
    batch: RunningBatch,
    part: PartId,
    progress: PrepareProgress,
  ) {
    if (batch.intent == BatchIntent.Copy) return
    batch.reached(part, progress)
    state.update { all ->
      all.map { if (it.batch == batch.id && it.part == part) it.copy(progress = progress) else it }
    }
  }
}
