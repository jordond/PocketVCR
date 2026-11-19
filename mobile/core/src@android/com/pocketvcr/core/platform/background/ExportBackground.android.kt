package com.pocketvcr.core.platform.background

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import com.pocketvcr.core.domain.background.BackgroundJob
import com.pocketvcr.core.domain.background.CoverStep
import com.pocketvcr.core.domain.background.StoppedBy
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

internal class ExportNotice(
  val name: String,
  val job: BackgroundJob,
  val fraction: Float,
  val cancel: (StoppedBy) -> Unit,
  val step: CoverStep? = null,
  /** One for each request for a worker: a retarget keeps it, so a worker knows whether the notice is still its own. */
  val token: Any = Any(),
) {
  val percent: Int get() = (fraction * 100).toInt().coerceIn(0, 100)

  fun at(fraction: Float) = ExportNotice(name, job, fraction, cancel, step, token)
}

private const val WorkName = "export-background"

internal actual fun platformExportBackground(): RawExportBackground = AndroidExportBackground

/** Holds the export that is running for [ExportWorker], which keeps the process in the foreground. */
internal object AndroidExportBackground : RawExportBackground {
  private val running = MutableStateFlow<ExportNotice?>(null)

  val notice: StateFlow<ExportNotice?> get() = running

  override fun begin(
    name: String,
    job: BackgroundJob,
    cancel: (StoppedBy) -> Unit,
  ) {
    running.value = ExportNotice(name, job, fraction = 0f, cancel = cancel)
    try {
      val request =
        OneTimeWorkRequestBuilder<ExportWorker>()
          .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
          .build()
      WorkManager.getInstance(FileKit.context).enqueueUniqueWork(WorkName, ExistingWorkPolicy.REPLACE, request)
    } catch (_: Exception) {
      // The export runs without the foreground service. It then lives only while the process does.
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
