package com.pocketvcr.core.platform.media.copies

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.prepare.HeldCopy
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.core.platform.video.PendingVideo
import com.pocketvcr.testing.playable
import com.pocketvcr.testing.videoInfo
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val Video = VideoRef.Asset("in-icloud")
private val Stored = 3.minutes
private val CopySize = IntSize(1280, 720)

class FoundVideoTest {
  private val copies = FakeTapeCopies()
  private val prober = FakeVideoProber()
  private val downloads = FakeVideoDownloads()
  private val part = wholeVideo(PartId("part"), Video, Stored)
  private val copy = copies.copyOf(Video)

  private fun storeCopy(length: kotlin.time.Duration = Stored) {
    copies.store(Video, videoInfo(length))
    prober.outcomes[copy] = playable(length, CopySize)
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
      copies.store(Video, videoInfo(Stored))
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
      prober.outcomes[Video] = playable(now)
      storeCopy(length = now)

      val held = copies.held(part, prober, downloads)

      assertEquals(HeldCopy(copy, CopySize, now), held)
      assertEquals(now, held?.playing(part)?.part?.sourceLength)
    }

  @Test
  fun found_videoThatDoesNotReadWithItsCopyHeld_isTheCopyAtTheStoredLength() =
    runTest {
      storeCopy()

      val found = copies.found(part, prober, downloads)

      assertEquals(FoundVideo.Copied(HeldCopy(copy, CopySize, Stored)), found)
    }

  @Test
  fun found_videoThatDoesNotReadWithNoCopy_isUnread() =
    runTest {
      assertEquals(FoundVideo.Unread, copies.found(part, prober, downloads))
    }

  @Test
  fun found_videoThatDoesNotReadWhoseCopyIsOfAnotherLength_isUnread() =
    runTest {
      storeCopy(length = 2.minutes)

      assertEquals(FoundVideo.Unread, copies.found(part, prober, downloads))
    }
}
