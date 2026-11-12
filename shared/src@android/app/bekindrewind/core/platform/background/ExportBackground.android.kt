package app.bekindrewind.core.platform.background

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

internal class ExportNotice(
  val name: String,
  val fraction: Float,
  val cancel: () -> Unit,
) {
  val percent: Int get() = (fraction * 100).toInt().coerceIn(0, 100)

  fun at(fraction: Float) = ExportNotice(name, fraction, cancel)
}

private const val WorkName = "export-background"

internal actual fun platformExportBackground(): ExportBackground = AndroidExportBackground

/** Holds the export that is running for [ExportWorker], which keeps the process in the foreground. */
internal object AndroidExportBackground : ExportBackground {
  private val running = MutableStateFlow<ExportNotice?>(null)

  val notice: StateFlow<ExportNotice?> get() = running

  override fun begin(
    name: String,
    cancel: () -> Unit,
  ) {
    running.value = ExportNotice(name, fraction = 0f, cancel = cancel)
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

  override fun progress(fraction: Float) = running.update { it?.at(fraction) }

  override fun end() {
    running.value = null
  }
}
