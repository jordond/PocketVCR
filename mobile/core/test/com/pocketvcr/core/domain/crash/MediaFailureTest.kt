package com.pocketvcr.core.domain.crash

import com.pocketvcr.core.model.crash.FailureTrigger
import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.crash.releaseName
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.platform.crash.FakeCrashReporter
import com.pocketvcr.core.platform.crash.mediaFingerprint
import com.pocketvcr.core.platform.crash.toEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MediaFailureTest {
  @Test
  fun toEvent_playbackWithDecoder_tagsTheKindTriggerAndDecoder() {
    val event =
      MediaFailure(MediaError.Unsupported, FailureTrigger.Playback, decoder = "c2.android.hevc.decoder", code = "-38")
        .toEvent()

    assertEquals("Playback failed: Unsupported", event.message)
    assertEquals(
      mapOf(
        "media.error" to "Unsupported",
        "trigger" to "playback",
        "media.decoder" to "c2.android.hevc.decoder",
        "media.code" to "-38",
      ),
      event.tags,
    )
  }

  @Test
  fun toEvent_unknown_carriesItsDetailScrubbed() {
    val event = MediaFailure(MediaError.Unknown("cannot open /sdcard/Movies/ours.mp4"), FailureTrigger.Export).toEvent()

    assertEquals("Export failed: Unknown: cannot open <file>.mp4", event.message)
    assertEquals(mapOf("media.error" to "Unknown", "trigger" to "export"), event.tags)
  }

  @Test
  fun toEvent_context_isSentScrubbed() {
    val event =
      MediaFailure(
        MediaError.Unsupported,
        FailureTrigger.Export,
        context = mapOf("inputMime" to "video/hevc", "causes" to "open failed: /storage/emulated/0/DCIM/clip.mov"),
      ).toEvent()

    assertEquals(mapOf("inputMime" to "video/hevc", "causes" to "open failed: <file>.mov"), event.context)
  }

  @Test
  fun mediaFingerprint_groupsByKindDecoderCodeAndCause() {
    val tags =
      MediaFailure(
        MediaError.Unreadable,
        FailureTrigger.Playback,
        decoder = "dav1d",
        code = "7001",
        context = mapOf("causes" to "tx6: Error processing video frames\nuja:  @UNSET\nTimeoutException"),
      ).toEvent().tags

    assertEquals(listOf("media", "Unreadable", "dav1d", "7001", "TimeoutException"), mediaFingerprint(tags))
  }

  @Test
  fun mediaFingerprint_withoutDetail_groupsUnderNone() {
    val tags = MediaFailure(MediaError.NoSpace, FailureTrigger.Export).toEvent().tags

    assertEquals(listOf("media", "NoSpace", "none", "none", "none"), mediaFingerprint(tags))
  }

  @Test
  fun mediaFingerprint_unknownWithoutCauses_groupsByTheExceptionItNames() {
    val tags =
      MediaFailure(MediaError.Unknown("java.lang.IllegalArgumentException"), FailureTrigger.Playback).toEvent().tags

    assertEquals(listOf("media", "Unknown", "none", "none", "IllegalArgumentException"), mediaFingerprint(tags))
  }

  @Test
  fun mediaFingerprint_anotherEvent_isNull() {
    assertNull(mediaFingerprint(mapOf("log.tag" to "Player")))
  }

  @Test
  fun releaseName_versionAndBuild() {
    assertEquals("com.pocketvcr@1.2.0+42", releaseName("1.2.0", "42"))
    assertEquals("com.pocketvcr@1.2.0", releaseName("1.2.0", null))
    assertEquals("com.pocketvcr@unknown", releaseName(null, null))
  }

  @Test
  fun reportFailure_aFault_isCaptured() {
    val reporter = FakeCrashReporter()

    reporter.reportFailure(MediaError.Unsupported, FailureTrigger.Playback)

    assertEquals(listOf(MediaFailure(MediaError.Unsupported, FailureTrigger.Playback)), reporter.failures)
  }

  @Test
  fun reportFailure_interruptedOrBusy_isNotAFault() {
    val reporter = FakeCrashReporter()

    reporter.reportFailure(MediaError.Interrupted, FailureTrigger.Export)
    reporter.reportFailure(MediaError.Busy, FailureTrigger.Export)

    assertEquals(emptyList(), reporter.failures)
  }
}
