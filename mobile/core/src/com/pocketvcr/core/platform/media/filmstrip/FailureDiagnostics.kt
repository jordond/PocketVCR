package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.crash.FailureDetail
import com.pocketvcr.core.model.crash.FailureTrigger
import com.pocketvcr.core.platform.crash.FailureDetails
import dev.jordond.filmstrip.diagnostics.DiagnosticEvent
import dev.jordond.filmstrip.diagnostics.DiagnosticEvent.Detail

private const val Backgrounded = "InterruptedByBackgrounding"

private const val BackendKey = "backend"

/**
 * Ignores every other event, and a failure from going to the background.
 */
internal fun FailureDetails.record(event: DiagnosticEvent) {
  if (event.name != DiagnosticEvent.FAILURE) return
  val detail = event.detail
  if (detail[Detail.ERROR] == Backgrounded) return
  val trigger =
    when (detail[Detail.STAGE]) {
      FailureTrigger.Playback.wire -> FailureTrigger.Playback
      FailureTrigger.Export.wire -> FailureTrigger.Export
      else -> return
    }
  record(
    trigger,
    FailureDetail(
      decoder = detail[Detail.CODEC_NAME],
      code = detail[Detail.ERROR_NAME] ?: detail[Detail.ERROR_CODE],
      context = detail + (BackendKey to event.source),
    ),
  )
}
