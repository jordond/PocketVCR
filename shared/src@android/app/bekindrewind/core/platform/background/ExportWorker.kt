package app.bekindrewind.core.platform.background

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.export_background_cancel
import app.bekindrewind.resources.export_background_channel
import app.bekindrewind.resources.export_background_progress
import app.bekindrewind.resources.export_background_title
import app.bekindrewind.resources.export_background_title_unnamed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.takeWhile
import org.jetbrains.compose.resources.getString

private const val ChannelId = "export"
private const val NotificationId = 8401

/**
 * Keeps the process in the foreground while an export runs, and shows its progress. The export runs
 * in the app's session; this only lives as long as it does. Stopping this stops the export.
 */
class ExportWorker(
  context: Context,
  params: WorkerParameters,
) : CoroutineWorker(context, params) {
  override suspend fun getForegroundInfo(): ForegroundInfo =
    info(AndroidExportBackground.notice.value ?: ExportNotice(name = "", fraction = 0f, cancel = {}))

  override suspend fun doWork(): Result {
    val first = AndroidExportBackground.notice.value ?: return Result.success()
    try {
      AndroidExportBackground.notice
        .takeWhile { it != null }
        .filterNotNull()
        .distinctUntilChangedBy { it.percent }
        .collect { setForeground(info(it)) }
    } catch (stopped: CancellationException) {
      val running = AndroidExportBackground.notice.value
      if (shouldCancelExport(first.cancel, running?.cancel)) running?.cancel?.invoke()
      throw stopped
    }
    return Result.success()
  }

  private suspend fun info(notice: ExportNotice): ForegroundInfo {
    val manager = applicationContext.getSystemService(NotificationManager::class.java)
    val channelName = getString(Res.string.export_background_channel)
    manager.createNotificationChannel(NotificationChannel(ChannelId, channelName, NotificationManager.IMPORTANCE_LOW))
    val title =
      if (notice.name.isBlank()) {
        getString(Res.string.export_background_title_unnamed)
      } else {
        getString(Res.string.export_background_title, notice.name)
      }
    val notification =
      NotificationCompat
        .Builder(applicationContext, ChannelId)
        .setSmallIcon(android.R.drawable.stat_sys_download)
        .setContentTitle(title)
        .setContentText(getString(Res.string.export_background_progress, notice.percent))
        .setProgress(100, notice.percent, false)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .addAction(
          android.R.drawable.ic_menu_close_clear_cancel,
          getString(Res.string.export_background_cancel),
          WorkManager.getInstance(applicationContext).createCancelPendingIntent(id),
        ).build()
    return when {
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM -> {
        ForegroundInfo(NotificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
      }
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
        ForegroundInfo(NotificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
      }
      else -> {
        ForegroundInfo(NotificationId, notification)
      }
    }
  }
}
