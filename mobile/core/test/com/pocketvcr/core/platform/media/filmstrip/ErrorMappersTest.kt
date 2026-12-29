package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.media.MediaError
import dev.jordond.filmstrip.FilmstripError
import dev.jordond.filmstrip.player.PlaybackError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val Released = "Codec exception: c2.qti.avc.encoder: Released by resource manager"

private const val FlushAfterRelease =
  "error from player 0: Unexpected runtime error: flush() is valid only at Executing states; currently at Released state"

private const val CallAfterRelease =
  "Codec exception: c2.unisoc.mp3.decoder: Invalid to call at Released state; only valid in executing state"

class ErrorMappersTest {
  @Test
  fun playback_decoderReclaimed_isInterrupted() {
    assertEquals(MediaError.Interrupted, PlaybackError.Underlying(4006, "Decoder failed").toMediaError())
    assertEquals(MediaError.Interrupted, PlaybackError.Underlying(1000, Released).toMediaError())
  }

  @Test
  fun export_encoderReclaimed_isInterrupted() {
    assertEquals(MediaError.Interrupted, FilmstripError.Underlying(4002, Released).toMediaError())
  }

  @Test
  fun playback_codecCalledAfterRelease_isInterrupted() {
    assertEquals(MediaError.Interrupted, PlaybackError.Underlying(1004, FlushAfterRelease).toMediaError())
  }

  @Test
  fun export_decoderCalledAfterRelease_isInterrupted() {
    val rejected = FilmstripError.DecoderRejectedInput("c2.unisoc.mp3.decoder", CallAfterRelease)
    assertEquals(MediaError.Interrupted, rejected.toMediaError())
  }

  @Test
  fun export_decoderRejectedInput_isUnsupported() {
    val rejected = FilmstripError.DecoderRejectedInput("c2.unisoc.mp3.decoder", "Codec exception: bad input")
    assertEquals(MediaError.Unsupported, rejected.toMediaError())
  }

  @Test
  fun export_destinationFolderGone_isNoSpace() {
    val gone = FilmstripError.Underlying(7000, "The destination's parent directory does not exist.")
    assertEquals(MediaError.NoSpace, gone.toMediaError())
  }

  @Test
  fun playback_frameProcessingFailed_mayClearOnReload() {
    assertTrue(PlaybackError.Underlying(7001, "Error processing video frames:  @UNSET").mayClearOnReload)
  }

  @Test
  fun playback_unexpectedRuntimeError_mayClearOnReload() {
    assertTrue(PlaybackError.Underlying(1000, "error from player 0: Unexpected runtime error").mayClearOnReload)
  }

  @Test
  fun playback_anotherPlatformError_isReported() {
    assertFalse(PlaybackError.Underlying(2000, "broken").mayClearOnReload)
  }

  @Test
  fun anotherPlatformError_isUnknown() {
    assertEquals(MediaError.Unknown("broken"), PlaybackError.Underlying(7001, "broken").toMediaError())
    assertEquals(MediaError.Unknown("broken"), FilmstripError.Underlying(7001, "broken").toMediaError())
  }
}
