package com.pocketvcr.ui.cannotplay

import co.touchlab.kermit.Logger
import com.pocketvcr.core.domain.crash.CannotPlayReports
import com.pocketvcr.core.ktx.launchReporting
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.media.VideoFormat
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.CoroutineScope

private val Log = Logger.withTag("CannotPlayPrompt")

/**
 * Runs a Model's [CannotPlayDialog]: puts it up through [show] for a picked video that will not play, sends the report
 * the user asks for and calls [sent] once it went.
 */
internal class CannotPlayPrompt(
  private val reports: CannotPlayReports,
  private val scope: CoroutineScope,
  private val shown: () -> CannotPlay?,
  private val show: (CannotPlay?) -> Unit,
  private val sent: () -> Unit,
) {
  /**
   * False where no report can be sent, so the dialog does not offer one.
   */
  val canSend: Boolean get() = reports.canSend

  /**
   * Reports [error] and puts up the dialog, unless one is up already. Gives false for an error that is no fault of the
   * video's, which says nothing.
   */
  fun failed(
    error: MediaError,
    format: VideoFormat? = null,
    video: VideoRef? = null,
  ): Boolean {
    val failure = reports.noted(error, format, video) ?: return false
    if (shown() == null) show(CannotPlay(failure, format))
    return true
  }

  fun send() {
    val current = shown() ?: return
    show(null)
    scope.launchReporting(Log, "Could not send a report on a video that can't be played") {
      reports.send(current.failure)
      sent()
    }
  }

  fun dismiss() = show(null)
}
