package com.pocketvcr.core.platform.background

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import co.touchlab.kermit.Logger
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.background.BackgroundJob
import com.pocketvcr.core.model.background.CoverStep
import com.pocketvcr.core.model.background.StoppedBy
import com.pocketvcr.core.platform.app.AppContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

internal class ExportNotice(
  val name: String,
  val job: BackgroundJob,
  val fraction: Float,
  val cancel: (StoppedBy) -> Unit,
  val step: CoverStep? = null,
  // A retarget keeps it, so a worker knows whether the notice is still its own.
  val token: Any = Any(),
) {
  val percent: Int get() = (fraction * 100).toInt().coerceIn(0, 100)

  fun at(fraction: Float) = ExportNotice(name, job, fraction, cancel, step, token)
}

private const val WorkName = "export-background"
private val Log = Logger.withTag("PlatformCover")

internal actual fun platformCover(scope: CoroutineScope): PlatformCover = AndroidPlatformCover

internal object AndroidPlatformCover : PlatformCover {
  private val running = MutableStateFlow<ExportNotice?>(null)

  val notice: StateFlow<ExportNotice?> get() = running

  override fun begin(
    name: String,
    job: BackgroundJob,
    cancel: (StoppedBy) -> Unit,
  ) {
    running.value = ExportNotice(name, job, fraction = 0f, cancel = cancel)
    // Without the foreground service the export lives only while the process does.
    nullOnFailure(Log, "The export runs without the foreground service") {
      val request =
        OneTimeWorkRequestBuilder<ExportWorker>()
          .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
          .build()
      WorkManager.getInstance(AppContext.context).enqueueUniqueWork(WorkName, ExistingWorkPolicy.REPLACE, request)
    }
  }

  override fun retarget(
    name: String,
    job: BackgroundJob,
    cancel: (StoppedBy) -> Unit,
    fraction: Float,
    step: CoverStep?,
  ) {
    var attached = false
    running.update { current ->
      attached = current != null
      current?.let { ExportNotice(name, job, fraction, cancel, step, it.token) }
    }
    if (!attached) {
      begin(name, job, cancel)
      running.update { n -> n?.let { ExportNotice(it.name, it.job, fraction, it.cancel, step, it.token) } }
    }
  }

  override fun progress(fraction: Float) = running.update { it?.at(fraction) }

  override fun end() {
    running.value = null
  }
}
