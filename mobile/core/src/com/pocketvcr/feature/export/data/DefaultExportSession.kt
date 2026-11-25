package com.pocketvcr.feature.export.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.background.BackgroundCover
import com.pocketvcr.core.domain.crash.CrashReporter
import com.pocketvcr.core.domain.crash.FailureTrigger
import com.pocketvcr.core.domain.crash.reportFailure
import com.pocketvcr.core.domain.export.ExportActivity
import com.pocketvcr.core.domain.export.ExportRequest
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.ExportSources
import com.pocketvcr.core.domain.export.ExportSourcesOutcome
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.background.ExportBackground
import com.pocketvcr.core.platform.files.ExportFiles
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.TapeExporter
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile

private const val EndedWithoutAResult = "The export ended without a result"

/**
 * Runs exports in the app's scope. Every piece of file work is chained behind [work], so a file is
 * never deleted while something else is still writing a file of the same name.
 *
 * An export runs on another thread than the one that cancels it. So the state is kept together
 * with the [Run] that owns it, and a write from a run that is no longer the current one changes
 * nothing.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultExportSession(
  private val exporter: TapeExporter,
  private val sources: ExportSources,
  private val activity: ExportActivity,
  private val scope: CoroutineScope,
  private val files: ExportFiles,
  private val background: ExportBackground,
  private val crashReporter: CrashReporter,
) : ExportSession {
  private class Run

  private data class Slot(
    val owner: Run?,
    val state: ExportState,
  )

  private val slot = MutableStateFlow(Slot(owner = null, state = ExportState.Idle))

  @OptIn(ExperimentalForInheritanceCoroutinesApi::class)
  override val state: StateFlow<ExportState> =
    object : StateFlow<ExportState> {
      override val value: ExportState get() = slot.value.state
      override val replayCache: List<ExportState> get() = listOf(value)

      override suspend fun collect(collector: FlowCollector<ExportState>): Nothing {
        slot.map { it.state }.distinctUntilChanged().collect(collector)
        error("A state flow does not complete")
      }
    }

  @Volatile
  override var request: ExportRequest? = null
    private set

  init {
    scope.launch { state.collect { activity.setWriting(it is ExportState.Running && !it.waiting) } }
  }

  /** The file of the export that is running, finished or failed, or one that is still to be deleted. */
  private var kept: VideoRef? = null

  /** A killed process leaves its outputs behind, and nothing can be using one yet. */
  private var work: Job? = scope.launch { files.sweep() }

  override fun start(request: ExportRequest) {
    val run = Run()
    var started = false
    slot.update {
      started = it.state !is ExportState.Running
      if (started) Slot(run, ExportState.Running(request.tape, fraction = 0f, remaining = null)) else it
    }
    if (!started) return
    this.request = request
    val before = work
    work =
      scope.launch {
        before?.join()
        takeKept()?.let { files.delete(it) }
        var cover: BackgroundCover? = null
        try {
          cover = background.begin(request.name, cancel = { cancel() })
          export(run, request, cover)
        } catch (cancelled: CancellationException) {
          throw cancelled
        } catch (failure: Throwable) {
          write(run, ExportState.Failed(request.tape, MediaError.Unknown(failure.message ?: failure.toString())))
        } finally {
          cover?.end()
        }
      }
  }

  private suspend fun export(
    run: Run,
    request: ExportRequest,
    cover: BackgroundCover,
  ) {
    val parts =
      when (
        val laid =
          sources.made(request.tape, request.parts, request.source) { fraction ->
            write(run, ExportState.Running(request.tape, fraction, remaining = null, waiting = true))
          }
      ) {
        is ExportSourcesOutcome.Ready -> {
          laid.parts
        }
        is ExportSourcesOutcome.Failed -> {
          write(run, ExportState.Failed(request.tape, laid.error))
          return
        }
      }
    write(run, ExportState.Running(request.tape, fraction = 0f, remaining = null))
    val output = files.newOutput(request.name)
    kept = output
    exporter
      .export(
        parts,
        request.frame,
        request.source,
        request.look,
        request.quality,
        request.text,
        request.watermark,
        output,
      ).collect { progress ->
        currentCoroutineContext().ensureActive()
        when (progress) {
          ExportProgress.Waiting -> {
            write(run, ExportState.Running(request.tape, fraction = 0f, remaining = null, waiting = true))
          }
          ExportProgress.Started -> {
            write(run, ExportState.Running(request.tape, fraction = 0f, remaining = null))
          }
          is ExportProgress.Running -> {
            cover.progress(progress.fraction)
            write(run, ExportState.Running(request.tape, progress.fraction, progress.remaining))
          }
          is ExportProgress.Finished -> {
            kept = progress.output
            files.date(progress.output, request.date)
            val bytes = files.size(progress.output)
            write(
              run,
              ExportState.Finished(request.tape, progress.output, fileName(progress.output, request.name), bytes),
            )
          }
          is ExportProgress.Failed -> {
            write(run, ExportState.Failed(request.tape, progress.error))
          }
        }
      }
    if (slot.value.let { it.owner === run && it.state is ExportState.Running }) {
      write(run, ExportState.Failed(request.tape, MediaError.Unknown(EndedWithoutAResult)))
    }
  }

  override fun cancel() {
    var cancelled = false
    slot.update {
      cancelled = it.state is ExportState.Running
      if (cancelled) Slot(null, ExportState.Idle) else it
    }
    if (!cancelled) return
    val running = work
    running?.cancel()
    deleteAfter(running)
  }

  override fun discard() {
    var discarded = false
    slot.update {
      discarded = it.state is ExportState.Finished || it.state is ExportState.Failed
      if (discarded) Slot(null, ExportState.Idle) else it
    }
    if (discarded) deleteAfter(work)
  }

  private fun write(
    run: Run,
    next: ExportState,
  ) {
    var written = false
    slot.update {
      written = it.owner === run && it.state is ExportState.Running
      if (written) Slot(run, next) else it
    }
    // Reported once, by the write that ended the run.
    if (written && next is ExportState.Failed) crashReporter.reportFailure(next.error, FailureTrigger.Export)
  }

  private fun deleteAfter(before: Job?) {
    work =
      scope.launch {
        before?.join()
        takeKept()?.let { files.delete(it) }
      }
  }

  private fun takeKept(): VideoRef? = kept.also { kept = null }

  /** The name the file was written under, which [ExportFiles] may have made safe. */
  private fun fileName(
    output: VideoRef,
    asked: String,
  ): String =
    (output as? VideoRef.File)
      ?.path
      ?.substringAfterLast('/')
      ?.substringAfterLast('\\')
      ?.substringBeforeLast('.')
      ?.takeIf(String::isNotEmpty)
      ?: asked
}
