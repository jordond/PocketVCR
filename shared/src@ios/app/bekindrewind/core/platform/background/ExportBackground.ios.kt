package app.bekindrewind.core.platform.background

import app.bekindrewind.resources.Res
import app.bekindrewind.resources.export_background_subtitle
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

internal actual fun platformExportBackground(): ExportBackground = IosExportBackground

/**
 * For the application delegate, which has to register the launch handler before the app finishes
 * launching.
 */
object IosExportBackgroundRegistration {
  fun register() = IosExportBackground.register()
}

private class RunningExport(
  val cancel: () -> Unit,
) {
  var fraction: Float = 0f
  var task: BGContinuedProcessingTask? = null
  var stopped = false
}

private const val ProgressUnits = 100L

/** Asks iOS 26 for a continued processing task, so that an export carries on in the background. */
@OptIn(ExperimentalForeignApi::class)
internal object IosExportBackground : ExportBackground {
  private val lock = NSLock()
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private var running: RunningExport? = null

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
    cancel: () -> Unit,
  ) {
    val export = RunningExport(cancel)
    val previous = locked { running.also { running = export } }
    runCatching { previous?.task?.setTaskCompletedWithSuccess(true) }
    if (runCatching { available }.getOrDefault(false)) {
      scope.launch { runCatching { submit(export, name) } }
    }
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

  private suspend fun submit(
    export: RunningExport,
    name: String,
  ) {
    val subtitle = getString(Res.string.export_background_subtitle)
    if (locked { running } !== export) return
    val request =
      BGContinuedProcessingTaskRequest(identifier, name, subtitle).apply {
        requiredResources = BGContinuedProcessingTaskRequestResourcesGPU
        strategy = Strategy.BGContinuedProcessingTaskRequestSubmissionStrategyFail
      }
    memScoped {
      val error = alloc<ObjCObjectVar<NSError?>>()
      BGTaskScheduler.sharedScheduler.submitTaskRequest(request, error.ptr)
    }
  }

  private fun attach(task: BGContinuedProcessingTask) {
    val export = locked { running?.also { it.task = task } }
    if (export == null) {
      task.setTaskCompletedWithSuccess(true)
      return
    }
    task.expirationHandler = {
      locked { export.stopped = true }
      runCatching { export.cancel() }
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
