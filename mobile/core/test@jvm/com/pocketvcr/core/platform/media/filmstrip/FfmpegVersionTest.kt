package com.pocketvcr.core.platform.media.filmstrip

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FfmpegVersionTest {
  private fun first(line: String) = "$line\nbuilt with gcc 14\nconfiguration: --enable-gpl"

  @Test
  fun versionProblem_aReleaseAtOrAboveTheMinimum_isNone() {
    assertNull(ffmpegVersionProblem(first("ffmpeg version 9.0.2 Copyright (c) 2000-2025 the FFmpeg developers")))
    assertNull(ffmpegVersionProblem(first("ffmpeg version n8.1.3-35-gf1acb0a266-20251115 Copyright")))
    assertNull(ffmpegVersionProblem(first("ffmpeg version 8.0")))
  }

  @Test
  fun versionProblem_aBuildOfMaster_isNewEnough() {
    assertNull(ffmpegVersionProblem(first("ffmpeg version N-128227-gabcdef1234-20260301 Copyright")))
  }

  @Test
  fun versionProblem_aReleaseBelowTheMinimum_saysSo() {
    assertEquals(
      "ffmpeg 6.1 is older than the 8.0 filmstrip needs",
      ffmpegVersionProblem(first("ffmpeg version 6.1.1-3ubuntu5 Copyright")),
    )
  }

  @Test
  fun versionProblem_aStringItDoesNotKnow_isNamed() {
    assertEquals(
      "version not recognised: git-2026-01-01-abc",
      ffmpegVersionProblem(first("ffmpeg version git-2026-01-01-abc")),
    )
    assertEquals("version not recognised: hello", ffmpegVersionProblem("hello\nworld"))
  }

  @Test
  fun versionProblem_noOutput_isNotOnPath() {
    assertEquals("ffmpeg is not on PATH, so nothing is rendered", ffmpegVersionProblem(null))
  }

  private fun golden(line: String) = goldenFfmpegProblem(ffmpegVersionOf(first(line)))

  @Test
  fun goldenFfmpegProblem_thePinnedReleaseFromHomebrewOrCi_isNone() {
    assertNull(golden("ffmpeg version 9.0.2 Copyright (c) 2000-2025 the FFmpeg developers"))
    assertNull(golden("ffmpeg version n9.0.2-39-g7adfbe40dc-20251201 Copyright (c) 2000-2025"))
  }

  @Test
  fun goldenFfmpegProblem_anotherRelease_namesItAndThePinnedOne() {
    assertEquals("ffmpeg 9.1 is not the 9.0.2 the goldens were rendered by", golden("ffmpeg version 9.1 Copyright"))
    assertEquals(
      "ffmpeg 9.0.20 is not the 9.0.2 the goldens were rendered by",
      golden("ffmpeg version n9.0.20-1-gabcdef1234 Copyright"),
    )
    assertEquals(
      "ffmpeg 19.0.2 is not the 9.0.2 the goldens were rendered by",
      golden("ffmpeg version 19.0.2 Copyright"),
    )
    assertEquals(
      "ffmpeg 9.0.2.1 is not the 9.0.2 the goldens were rendered by",
      golden("ffmpeg version 9.0.2.1 Copyright"),
    )
  }

  @Test
  fun goldenFfmpegProblem_aBuildOfMasterOrNoVersion_isNamed() {
    assertEquals(
      "ffmpeg N-128227-gabcdef1234 is not the 9.0.2 the goldens were rendered by",
      golden("ffmpeg version N-128227-gabcdef1234 Copyright"),
    )
    assertEquals("no ffmpeg version could be read", goldenFfmpegProblem(ffmpegVersionOf("hello")))
  }
}
