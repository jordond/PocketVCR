package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.platform.media.ClipSpan
import dev.jordond.filmstrip.media.MediaSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class ClipCompositionTest {
  private val source = MediaSource.ofPath("/videos/a.mp4")
  private val factory = CompositionFactory()

  @Test
  fun clipOf_noSpan_isOneUntrimmedClipWithNoLook() {
    val composition = factory.clipOf(source)

    assertNull(composition.clips.single().trim)
    assertTrue(composition.effects.isEmpty())
    assertTrue(composition.audioEffects.isEmpty())
  }

  @Test
  fun clipOf_aSpan_isOneClipTrimmedToIt() {
    val clip = factory.clipOf(source, ClipSpan(2.seconds, 9.seconds)).clips.single()

    assertEquals(2.seconds, clip.trim?.start)
    assertEquals(9.seconds, clip.trim?.endExclusive)
  }
}
