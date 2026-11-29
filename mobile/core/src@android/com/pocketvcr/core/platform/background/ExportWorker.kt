package com.pocketvcr.core.platform.background

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.pocketvcr.core.model.background.BackgroundJob
import com.pocketvcr.core.model.background.StoppedBy
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_background_cancel
import com.pocketvcr.resources.export_background_channel
import com.pocketvcr.resources.export_background_progress
import com.pocketvcr.resources.export_background_title
import com.pocketvcr.resources.export_background_title_unnamed
import com.pocketvcr.resources.prepare_background_count
import com.pocketvcr.resources.prepare_background_title
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.takeWhile
import org.jetbrains.compose.resources.getString

private const val ChannelId = "export"
private const val NotificationId = 8401

/**
 * Keeps the process in the foreground and shows progress while an export runs in the app's session. The
 * user's Cancel is [ExportCancelReceiver]'s, so a stop here is the system's and does not undo what the user did.
 */
internal class ExportWorker(
  context: Context,
  params: WorkerParameters,
) : CoroutineWorker(context, params) {
  override suspend fun getForegroundInfo(): ForegroundInfo =
    info(
      AndroidPlatformCover.notice.value
        ?: ExportNotice(name = "", job = BackgroundJob.Export, fraction = 0f, cancel = {}),
    )

  override suspend fun doWork(): Result {
    val first = AndroidPlatformCover.notice.value ?: return Result.success()
    try {
      AndroidPlatformCover.notice
        .takeWhile { it != null }
        .filterNotNull()
        .distinctUntilChangedBy { listOf(it.percent, it.job, it.name, it.step) }
        .collect { setForeground(info(it)) }
    } catch (stopped: CancellationException) {
      val running = AndroidPlatformCover.notice.value
      if (shouldCancelExport(first.token, running?.token)) running?.cancel?.invoke(StoppedBy.System)
      throw stopped
    }
    return Result.success()
  }

  private suspend fun info(notice: ExportNotice): ForegroundInfo {
    val manager = applicationContext.getSystemService(NotificationManager::class.java)
    val channelName = getString(Res.string.export_background_channel)
    manager.createNotificationChannel(NotificationChannel(ChannelId, channelName, NotificationManager.IMPORTANCE_LOW))
    val title =
      if (notice.job == BackgroundJob.Prepare) {
        getString(Res.string.prepare_background_title)
      } else if (notice.name.isBlank()) {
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
        .setSubText(
          notice.step?.takeIf { it.of > 1 }?.let { getString(Res.string.prepare_background_count, it.index, it.of) },
        ).setOngoing(true)
        .setOnlyAlertOnce(true)
        .addAction(
          android.R.drawable.ic_menu_close_clear_cancel,
          getString(Res.string.export_background_cancel),
          PendingIntent.getBroadcast(
            applicationContext,
            0,
            Intent(applicationContext, ExportCancelReceiver::class.java).setPackage(applicationContext.packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
          ),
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
