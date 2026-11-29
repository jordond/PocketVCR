package com.pocketvcr.core.platform.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pocketvcr.core.model.background.StoppedBy

/**
 * The notification's Cancel action, the only way the user stops the work from the notification.
 */
class ExportCancelReceiver : BroadcastReceiver() {
  override fun onReceive(
    context: Context,
    intent: Intent,
  ) {
    AndroidPlatformCover.notice.value
      ?.cancel
      ?.invoke(StoppedBy.User)
  }
}
