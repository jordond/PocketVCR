package com.pocketvcr.core.platform.media

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.tape.HeldCopy
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.wholeVideo
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.PendingVideo
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val Video = VideoRef.Asset("in-icloud")
private val Stored = 3.minutes
private val CopySize = IntSize(1280, 720)

class HeldCopyTest {
  private val copies = FakeTapeCopies()
  private val prober = FakeVideoProber()
  private val downloads = FakeVideoDownloads()
  private val part = wholeVideo(PartId("part"), Video, Stored)
  private val copy = copies.copyOf(Video)

  private fun storeCopy(length: kotlin.time.Duration = Stored) {
    copies.store(Video, VideoInfo(length, IntSize(1920, 1080), 30f))
    prober.outcomes[copy] = ProbeOutcome.Playable(VideoInfo(length, CopySize, 30f))
  }

  @Test
  fun held_videoThatIsNotOnTheDevice_isTheCopyAtTheStoredLengthAndTheVideoIsNeverRead() =
    runTest {
      storeCopy()
      downloads.pending[Video] = PendingVideo(Stored)

      val held = copies.held(part, prober, downloads)

      assertEquals(HeldCopy(copy, CopySize, Stored), held)
      assertEquals(listOf(copy), prober.probed)
    }

  @Test
  fun held_videoThatIsNotOnTheDeviceWithNoCopy_isNull() =
    runTest {
      downloads.pending[Video] = PendingVideo(Stored)

      assertNull(copies.held(part, prober, downloads))
      assertEquals(emptyList(), prober.probed)
    }

  @Test
  fun held_videoThatIsNotOnTheDeviceWhoseCopyDoesNotPlay_isNull() =
    runTest {
      copies.store(Video, VideoInfo(Stored, IntSize(1920, 1080), 30f))
      downloads.pending[Video] = PendingVideo(Stored)

      assertNull(copies.held(part, prober, downloads))
    }

  @Test
  fun held_videoThatIsNotOnTheDeviceWhoseCopyIsOfAnotherLength_isNull() =
    runTest {
      storeCopy(length = 2.minutes)
      downloads.pending[Video] = PendingVideo(Stored)

      assertNull(copies.held(part, prober, downloads))
    }

  @Test
  fun held_videoOnTheDevice_isMeasuredAndTheCopyIsHeldToThatLength() =
    runTest {
      val now = Stored - 30.seconds
      prober.outcomes[Video] = ProbeOutcome.Playable(VideoInfo(now, IntSize(1920, 1080), 30f))
      storeCopy(length = now)

      val held = copies.held(part, prober, downloads)

      assertEquals(HeldCopy(copy, CopySize, now), held)
      assertEquals(now, held?.playing(part)?.part?.sourceLength)
    }
}
