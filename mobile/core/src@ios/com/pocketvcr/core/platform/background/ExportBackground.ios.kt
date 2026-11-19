package com.pocketvcr.core.platform.background

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.background.BackgroundJob
import com.pocketvcr.core.domain.background.CoverStep
import com.pocketvcr.core.domain.background.StoppedBy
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import platform.BackgroundTasks.BGContinuedProcessingTask
import platform.BackgroundTasks.BGContinuedProcessingTaskRequest
import platform.BackgroundTasks.BGContinuedProcessingTaskRequestResourcesGPU
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSBundle
import platform.Foundation.NSError
import platform.Foundation.NSLock
import platform.Foundation.NSProcessInfo
import platform.BackgroundTasks.BGContinuedProcessingTaskRequestSubmissionStrategy as Strategy

internal actual fun platformExportBackground(): RawExportBackground = IosExportBackground

/**
 * For the application delegate, which has to register the launch handler before the app finishes
 * launching.
 */
object IosExportBackgroundRegistration {
  fun register() = IosExportBackground.register()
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

private val Log = Logger.withTag("ExportBackground")

/** Asks iOS 26 for a continued processing task, so that an export carries on in the background. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal object IosExportBackground : RawExportBackground {
  private val lock = NSLock()
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var running: RunningExport? = null

  /** The text of the cover is looked up in resources, so it is set later, and in the order it was asked for. */
  private val text = Channel<suspend () -> Unit>(Channel.UNLIMITED)

  init {
    scope.launch { for (change in text) runCatching { change() } }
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
    runCatching {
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
    val previous = locked { running.also { running = export } }
    runCatching { previous?.task?.setTaskCompletedWithSuccess(true) }
    if (runCatching { available }.getOrDefault(false)) {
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
      locked {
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
    runCatching { attached.task?.let { report(it, fraction) } }
  }

  override fun progress(fraction: Float) {
    val task =
      locked {
        running?.fraction = fraction
        running?.task
      }
    runCatching { task?.let { report(it, fraction) } }
  }

  override fun end() {
    val export = locked { running.also { running = null } }
    runCatching { export?.task?.setTaskCompletedWithSuccess(!export.stopped) }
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
      locked {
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
    locked {
      export.title = title
      export.subtitle = subtitle
    }
    if (locked { running } !== export) return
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
    val export = locked { running?.also { it.task = task } }
    if (export == null) {
      task.setTaskCompletedWithSuccess(true)
      return
    }
    val (title, subtitle) = locked { export.title to export.subtitle }
    if (title.isNotEmpty()) task.updateTitle(title, subtitle)
    task.expirationHandler = {
      locked { export.stopped = true }
      runCatching { export.cancel(StoppedBy.System) }
    }
    report(task, locked { export.fraction })
  }

  private fun report(
    task: BGContinuedProcessingTask,
    fraction: Float,
  ) {
    task.progress.totalUnitCount = ProgressUnits
    task.progress.completedUnitCount = (fraction.coerceIn(0f, 1f) * ProgressUnits).toLong()
  }

  private fun <T> locked(block: () -> T): T {
    lock.lock()
    try {
      return block()
    } finally {
      lock.unlock()
    }
  }
}
