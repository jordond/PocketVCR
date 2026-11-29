package com.pocketvcr.core.platform.background

import co.touchlab.kermit.Logger
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.background.BackgroundJob
import com.pocketvcr.core.model.background.CoverStep
import com.pocketvcr.core.model.background.StoppedBy
import com.pocketvcr.core.platform.sync.ThreadLock
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_background_subtitle
import com.pocketvcr.resources.prepare_background_count
import com.pocketvcr.resources.prepare_background_title
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.useContents
import kotlinx.cinterop.value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import platform.BackgroundTasks.BGContinuedProcessingTask
import platform.BackgroundTasks.BGContinuedProcessingTaskRequest
import platform.BackgroundTasks.BGContinuedProcessingTaskRequestResourcesGPU
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSBundle
import platform.Foundation.NSError
import platform.Foundation.NSProcessInfo
import platform.BackgroundTasks.BGContinuedProcessingTaskRequestSubmissionStrategy as Strategy

internal actual fun platformCover(scope: CoroutineScope): PlatformCover = IosPlatformCover.also { it.startText(scope) }

/**
 * The application delegate registers the launch handler before the app finishes launching.
 */
object IosExportBackgroundRegistration {
  fun register() = IosPlatformCover.register()
}

private class RunningExport(
  var cancel: (StoppedBy) -> Unit,
) {
  var fraction: Float = 0f
  var title: String = ""
  var subtitle: String = ""
  var task: BGContinuedProcessingTask? = null
  var stopped = false
}

private const val ProgressUnits = 100L

private val Log = Logger.withTag("PlatformCover")

/**
 * iOS 26's continued processing task.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal object IosPlatformCover : PlatformCover {
  private val lock = ThreadLock()
  private var running: RunningExport? = null

  // Looked up in resources, so set later, in the order asked for.
  private val text = Channel<suspend () -> Unit>(Channel.UNLIMITED)
  private var settingText = false

  /**
   * An object because the app delegate [register]s it before the graph exists, so the scope comes later.
   */
  fun startText(scope: CoroutineScope) {
    if (lock.withLock { settingText.also { settingText = true } }) return
    scope.launch { for (change in text) nullOnFailure(Log, "Could not set the cover's text") { change() } }
  }

  private fun later(change: suspend () -> Unit) {
    text.trySend(change)
  }

  private val identifier: String
    get() = "${NSBundle.mainBundle.bundleIdentifier}.export"

  private val osMajorVersion: Long
    get() = NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion }

  private val available: Boolean
    get() =
      shouldRequestContinuedProcessing(
        osMajorVersion,
        if (osMajorVersion >= ContinuedProcessingMajorVersion) BGTaskScheduler.supportedResources else 0L,
      )

  fun register() {
    nullOnFailure(Log, "Could not register the background task") {
      if (osMajorVersion >= ContinuedProcessingMajorVersion) {
        BGTaskScheduler.sharedScheduler.registerForTaskWithIdentifier(identifier, null) { task ->
          (task as? BGContinuedProcessingTask)?.let(::attach)
        }
      }
    }
  }

  override fun begin(
    name: String,
    job: BackgroundJob,
    cancel: (StoppedBy) -> Unit,
  ) {
    val export = RunningExport(cancel)
    val previous = lock.withLock { running.also { running = export } }
    nullOnFailure(
      Log,
      "Could not end the previous background task",
    ) { previous?.task?.setTaskCompletedWithSuccess(true) }
    if (nullOnFailure(Log, "Could not ask whether a background task may run") { available } == true) {
      later { submit(export, name, job) }
    }
  }

  override fun retarget(
    name: String,
    job: BackgroundJob,
    cancel: (StoppedBy) -> Unit,
    fraction: Float,
    step: CoverStep?,
  ) {
    val attached =
      lock.withLock {
        running?.also {
          it.cancel = cancel
          it.fraction = fraction
        }
      }
    if (attached == null) {
      begin(name, job, cancel)
      progress(fraction)
      return
    }
    later { retitle(attached, name, job, step) }
    nullOnFailure(Log, "Could not report the progress") { attached.task?.let { report(it, fraction) } }
  }

  override fun progress(fraction: Float) {
    val task =
      lock.withLock {
        running?.fraction = fraction
        running?.task
      }
    nullOnFailure(Log, "Could not report the progress") { task?.let { report(it, fraction) } }
  }

  override fun end() {
    val export = lock.withLock { running.also { running = null } }
    nullOnFailure(
      Log,
      "Could not end the background task",
    ) { export?.task?.setTaskCompletedWithSuccess(!export.stopped) }
  }

  private suspend fun retitle(
    export: RunningExport,
    name: String,
    job: BackgroundJob,
    step: CoverStep?,
  ) {
    val title = titleOf(name, job)
    val subtitle = subtitleOf(job, step)
    val task =
      lock.withLock {
        export.title = title
        export.subtitle = subtitle
        export.task
      }
    task?.updateTitle(title, subtitle)
  }

  private suspend fun titleOf(
    name: String,
    job: BackgroundJob,
  ): String = if (job == BackgroundJob.Prepare) getString(Res.string.prepare_background_title) else name

  private suspend fun subtitleOf(
    job: BackgroundJob,
    step: CoverStep?,
  ): String =
    when {
      job == BackgroundJob.Export -> getString(Res.string.export_background_subtitle)
      step != null && step.of > 1 -> getString(Res.string.prepare_background_count, step.index, step.of)
      else -> ""
    }

  private suspend fun submit(
    export: RunningExport,
    name: String,
    job: BackgroundJob,
  ) {
    val title = titleOf(name, job)
    val subtitle = subtitleOf(job, step = null)
    lock.withLock {
      export.title = title
      export.subtitle = subtitle
    }
    if (lock.withLock { running } !== export) return
    val request =
      BGContinuedProcessingTaskRequest(identifier, title, subtitle).apply {
        requiredResources = BGContinuedProcessingTaskRequestResourcesGPU
        strategy = Strategy.BGContinuedProcessingTaskRequestSubmissionStrategyFail
      }
    memScoped {
      val error = alloc<ObjCObjectVar<NSError?>>()
      val accepted = BGTaskScheduler.sharedScheduler.submitTaskRequest(request, error.ptr)
      if (!accepted) Log.w { "The system refused the background task: ${error.value?.localizedDescription}" }
    }
  }

  private fun attach(task: BGContinuedProcessingTask) {
    val export = lock.withLock { running?.also { it.task = task } }
    if (export == null) {
      task.setTaskCompletedWithSuccess(true)
      return
    }
    val (title, subtitle) = lock.withLock { export.title to export.subtitle }
    if (title.isNotEmpty()) task.updateTitle(title, subtitle)
    task.expirationHandler = {
      lock.withLock { export.stopped = true }
      nullOnFailure(Log, "Could not stop the export the system ended") { export.cancel(StoppedBy.System) }
    }
    report(task, lock.withLock { export.fraction })
  }

  private fun report(
    task: BGContinuedProcessingTask,
    fraction: Float,
  ) {
    task.progress.totalUnitCount = ProgressUnits
    task.progress.completedUnitCount = (fraction.coerceIn(0f, 1f) * ProgressUnits).toLong()
  }
}
