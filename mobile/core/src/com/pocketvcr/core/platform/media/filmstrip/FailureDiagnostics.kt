package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.domain.crash.FailureDetail
import com.pocketvcr.core.domain.crash.FailureDetails
import com.pocketvcr.core.domain.crash.FailureTrigger
import dev.jordond.filmstrip.diagnostics.DiagnosticEvent
import dev.jordond.filmstrip.diagnostics.DiagnosticEvent.Detail

/** The error filmstrip names when the app went to the background, which the app does not report. */
private const val Backgrounded = "InterruptedByBackgrounding"

/** The key the failing backend is kept under, next to filmstrip's own keys. */
internal const val BackendKey = "backend"

/**
 * Keeps what filmstrip says about a playback or export failure in [details], for the report the app
 * sends next. Every other event, and a failure from going to the background, is ignored.
 */
internal fun FailureDetails.record(event: DiagnosticEvent) {
  if (event.name != DiagnosticEvent.FAILURE) return
  val detail = event.detail
  if (detail[Detail.ERROR] == Backgrounded) return
  val trigger =
    when (detail[Detail.STAGE]) {
      FailureTrigger.Playback.wireName -> FailureTrigger.Playback
      FailureTrigger.Export.wireName -> FailureTrigger.Export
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
