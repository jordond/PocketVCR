package com.pocketvcr.core.domain.crash

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.model.crash.FailureTrigger
import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.media.VideoFormat
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.crash.CrashReporter
import com.pocketvcr.core.platform.crash.CrashReports
import com.pocketvcr.core.platform.crash.FailureDetails
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

private val Log = Logger.withTag("CannotPlayReports")

private const val SourceKey = "source"

/**
 * Names where a video came from without naming the video: the kind of reference, and for a content URI the app that
 * served it, such as `uri:com.android.providers.media.photopicker`.
 */
internal val VideoRef.source: String
  get() =
    when (this) {
      is VideoRef.File -> {
        "file"
      }
      is VideoRef.Kept -> {
        "kept"
      }
      is VideoRef.Asset -> {
        "asset"
      }
      is VideoRef.Uri -> {
        val scheme = uri.substringBefore("://", missingDelimiterValue = "")
        val authority = uri.substringAfter("://", missingDelimiterValue = "").substringBefore('/')
        if (scheme == "content") "uri:$authority" else "uri:$scheme"
      }
    }

/**
 * Reports a video picked for a tape that will not play, and sends it again when the user asks to.
 */
@Inject
internal class CannotPlayReports(
  private val reporter: CrashReporter,
  private val details: FailureDetails,
  private val reports: CrashReports,
  @IoDispatcher private val io: CoroutineDispatcher,
) {
  /**
   * False on desktop and web, which send no reports.
   */
  val canSend: Boolean get() = reports.available

  /**
   * Reports [error] while reports are on, and gives the failure for the dialog to send. Gives null for a video
   * that stopped for no fault of its own, as when the app went to the background.
   */
  fun noted(
    error: MediaError,
    format: VideoFormat?,
    video: VideoRef? = null,
  ): MediaFailure? {
    if (!error.isFault) return null
    val source = video?.source
    // The picture that would not load failed as playback in filmstrip.
    val detail = details.take(FailureTrigger.Playback)
    val failure =
      MediaFailure(
        error = error,
        trigger = FailureTrigger.Import,
        decoder = detail?.decoder,
        code = detail?.code,
        context =
          format?.context.orEmpty() + detail?.context.orEmpty() +
            listOfNotNull(
              source?.let { SourceKey to it },
            ),
      )
    // A breadcrumb too, for the report the user may send after it.
    Log.i {
      "A picked video can't be played: $error, from ${source ?: "unknown"}, ${format?.context ?: "format unread"}"
    }
    reporter.captureFailure(failure)
    return failure
  }

  suspend fun send(failure: MediaFailure) = withContext(io) { reports.sendReport(failure) }
}
