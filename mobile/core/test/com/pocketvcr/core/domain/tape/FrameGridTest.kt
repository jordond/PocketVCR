package com.pocketvcr.core.domain.tape

import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import com.pocketvcr.core.platform.video.FakeVideoIdentity
import com.pocketvcr.core.platform.video.matchKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

class FrameGridTest {
  @Test
  fun length_ofA301FrameSource_is301Frames() {
    val source = wholeVideo(PartId("p"), VideoRef.File("a"), 10_033.milliseconds)

    assertEquals(301L, FrameGrid.frameCount(source.length))
  }

  @Test
  fun floor_ofAGridValue_isThatValue() {
    for (frame in 1L..10_000L) {
      val onGrid = FrameGrid.snap((frame * 1_000_000_000L / 30).nanoseconds)

      assertEquals(onGrid, FrameGrid.floor(onGrid))
      assertEquals(frame, FrameGrid.frameCount(FrameGrid.floor(onGrid)))
    }
  }

  @Test
  fun floor_ofALengthTruncatedToWholeMilliseconds_keepsTheFrame() {
    for (frame in 1L..10_000L) {
      val stored = (frame * 1000 / 30).milliseconds

      assertEquals(frame, FrameGrid.frameCount(FrameGrid.floor(stored)))
    }
  }

  @Test
  fun floor_ofALengthHalfAFrameOver_staysFloored() {
    val over = 10.seconds + 16.milliseconds

    assertEquals(300L, FrameGrid.frameCount(FrameGrid.floor(over)))
  }

  @Test
  fun matchKey_ofAVideoWithAKey_isItsKey() {
    val identity = FakeVideoIdentity()

    assertNotNull(identity.matchKey(VideoRef.File("a")))
    assertEquals(identity.matchKey(VideoRef.File("a")), identity.matchKey(VideoRef.File("a")))
  }

  @Test
  fun matchKey_ofAKeptCopy_isNull() {
    assertNull(FakeVideoIdentity().matchKey(VideoRef.Kept("a.mp4")))
  }
}
