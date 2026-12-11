package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.media.MediaError
import dev.jordond.filmstrip.FilmstripError
import dev.jordond.filmstrip.player.PlaybackError
import kotlin.test.Test
import kotlin.test.assertEquals

private const val Released = "Codec exception: c2.qti.avc.encoder: Released by resource manager"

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
  fun anotherPlatformError_isUnknown() {
    assertEquals(MediaError.Unknown("broken"), PlaybackError.Underlying(7001, "broken").toMediaError())
    assertEquals(MediaError.Unknown("broken"), FilmstripError.Underlying(7001, "broken").toMediaError())
  }
}
