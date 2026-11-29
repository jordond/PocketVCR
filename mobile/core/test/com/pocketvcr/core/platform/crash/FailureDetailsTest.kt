package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.model.crash.FailureDetail
import com.pocketvcr.core.model.crash.FailureTrigger
import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.media.MediaError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class FailureDetailsTest {
  private val time = TestTimeSource()
  private val details = FailureDetails(time, freshFor = 5.seconds)
  private val codec =
    FailureDetail(
      "c2.android.hevc.decoder",
      "ERROR_CODE_DECODER_INIT_FAILED",
      mapOf("inputMime" to "video/hevc"),
    )

  @Test
  fun take_givesTheDetailOnce() {
    details.record(FailureTrigger.Playback, codec)

    assertEquals(codec, details.take(FailureTrigger.Playback))
    assertNull(details.take(FailureTrigger.Playback))
  }

  @Test
  fun take_keepsPlaybackAndExportApart() {
    details.record(FailureTrigger.Export, codec)

    assertNull(details.take(FailureTrigger.Playback))
    assertEquals(codec, details.take(FailureTrigger.Export))
  }

  @Test
  fun take_dropsADetailThatHasGoneStale() {
    details.record(FailureTrigger.Playback, codec)
    time += 6.seconds

    assertNull(details.take(FailureTrigger.Playback))
  }

  @Test
  fun detailedReporter_sendsTheFailureWithWhatFilmstripSaid() {
    val reporter = FakeCrashReporter()
    details.record(FailureTrigger.Playback, codec)

    DetailedCrashReporter(
      reporter,
      details,
    ).captureFailure(MediaFailure(MediaError.Unsupported, FailureTrigger.Playback))

    assertEquals(
      listOf(
        MediaFailure(
          MediaError.Unsupported,
          FailureTrigger.Playback,
          decoder = "c2.android.hevc.decoder",
          code = "ERROR_CODE_DECODER_INIT_FAILED",
          context = mapOf("inputMime" to "video/hevc"),
        ),
      ),
      reporter.failures,
    )
  }

  @Test
  fun detailedReporter_sendsTheFailureAsItIsWhenFilmstripSaidNothing() {
    val reporter = FakeCrashReporter()

    DetailedCrashReporter(reporter, details).captureFailure(MediaFailure(MediaError.NoSpace, FailureTrigger.Export))

    assertEquals(listOf(MediaFailure(MediaError.NoSpace, FailureTrigger.Export)), reporter.failures)
  }
}
