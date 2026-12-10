package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.crash.FailureDetail
import com.pocketvcr.core.model.crash.FailureTrigger
import com.pocketvcr.core.platform.crash.FailureDetails
import dev.jordond.filmstrip.diagnostics.DiagnosticEvent
import dev.jordond.filmstrip.testing.testDiagnosticEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FailureDiagnosticsTest {
  private val details = FailureDetails()

  private fun failure(vararg detail: Pair<String, String>) =
    testDiagnosticEvent("media3", DiagnosticEvent.FAILURE, mapOf(*detail))

  @Test
  fun record_media3Failure_keepsTheCodecAndTheCodeName() {
    details.record(
      failure(
        "stage" to "playback",
        "error" to "DecoderUnavailable",
        "codecName" to "c2.android.hevc.decoder",
        "errorCode" to "4001",
        "errorName" to "ERROR_CODE_DECODER_INIT_FAILED",
      ),
    )

    assertEquals(
      FailureDetail(
        decoder = "c2.android.hevc.decoder",
        code = "ERROR_CODE_DECODER_INIT_FAILED",
        context =
          mapOf(
            "stage" to "playback",
            "error" to "DecoderUnavailable",
            "codecName" to "c2.android.hevc.decoder",
            "errorCode" to "4001",
            "errorName" to "ERROR_CODE_DECODER_INIT_FAILED",
            "backend" to "media3",
          ),
      ),
      details.take(FailureTrigger.Playback),
    )
  }

  @Test
  fun record_appleFailure_fallsBackOnTheNumericCode() {
    details.record(
      failure(
        "stage" to "export",
        "error" to "Underlying",
        "errorCode" to "-11800",
        "errorDomain" to "AVFoundationErrorDomain",
      ),
    )

    val detail = details.take(FailureTrigger.Export)
    assertEquals("-11800", detail?.code)
    assertNull(detail?.decoder)
  }

  @Test
  fun record_backgrounded_isNotKept() {
    details.record(failure("stage" to "export", "error" to "InterruptedByBackgrounding"))

    assertNull(details.take(FailureTrigger.Export))
  }

  @Test
  fun record_otherEvents_areIgnored() {
    details.record(testDiagnosticEvent("ffmpeg", DiagnosticEvent.INVOCATION, mapOf("stage" to "export")))

    assertNull(details.take(FailureTrigger.Export))
  }
}
