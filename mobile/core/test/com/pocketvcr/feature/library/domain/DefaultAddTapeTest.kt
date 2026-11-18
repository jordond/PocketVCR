package com.pocketvcr.feature.library.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.GuestLimits
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.DefaultTapeFrame
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.TapeReuse
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.domain.tape.runtime
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.FakeVideoIdentity
import com.pocketvcr.core.platform.files.PendingVideo
import com.pocketvcr.core.platform.media.FakeRecordedDateReader
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.ProbeOutcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class DefaultAddTapeTest {
  private val video = VideoRef.File("holiday.mp4")
  private val length = 3.minutes
  private val shot = Instant.fromEpochMilliseconds(1_600_000_000_000)
  private val repository = FakeTapeRepository()
  private val info = VideoInfo(duration = length, displaySize = IntSize(1920, 1080), frameRate = 30f)
  private val prober = FakeVideoProber(ProbeOutcome.Playable(info))
  private val reader = FakeRecordedDateReader(date = shot)
  private val identity = FakeVideoIdentity()
  private val downloads = FakeVideoDownloads()
  private val membership = FakeMembershipRepository()
  private val addTape = DefaultAddTape(repository, NewPartReader(prober, reader, downloads), identity, membership)

  private suspend fun fillAGuestsShelf() =
    repeat(GuestLimits.ShelfVideos) { repository.addVideo(VideoRef.File("tape-$it.mp4"), length, recordedAt = null) }

  @Test
  fun addTape_guestWithRoomOnTheShelf_addsTheTape() =
    runTest {
      repeat(
        GuestLimits.ShelfVideos - 1,
      ) { repository.addVideo(VideoRef.File("tape-$it.mp4"), length, recordedAt = null) }

      assertIs<AddTapeOutcome.Added>(addTape(video))
    }

  @Test
  fun addTape_guestWithAFullShelf_storesNothing() =
    runTest {
      fillAGuestsShelf()

      assertEquals(AddTapeOutcome.ShelfFull, addTape(video))
      assertEquals(GuestLimits.ShelfVideos, repository.current.size)
    }

  @Test
  fun addTape_guestWithAFullShelfAndAVideoAlreadyOnIt_isTheExistingTape() =
    runTest {
      fillAGuestsShelf()

      assertIs<AddTapeOutcome.Existing>(addTape(VideoRef.File("tape-0.mp4")))
    }

  @Test
  fun addTape_memberWithMoreThanAGuestsShelf_addsTheTape() =
    runTest {
      fillAGuestsShelf()
      membership.standing.value = Standing(hasCard = true)

      assertIs<AddTapeOutcome.Added>(addTape(video))
    }

  @Test
  fun addTape_videoNotOnTheDevice_storesItUnreadWithTheLengthItIsKnownBy() =
    runTest {
      downloads.pending[video] = PendingVideo(7.minutes)

      val added = assertIs<AddTapeOutcome.Added>(addTape(video))

      assertEquals(7.minutes, added.tape.parts.runtime())
      assertTrue(prober.probed.isEmpty())
    }

  @Test
  fun addTape_unreadableVideo_storesNothing() =
    runTest {
      prober.outcome = ProbeOutcome.Unplayable(MediaError.Unreadable)

      val outcome = addTape(video)

      assertEquals(AddTapeOutcome.Unreadable, outcome)
      assertTrue(repository.current.isEmpty())
    }

  @Test
  fun addTape_readableVideo_storesAndReturnsTheTape() =
    runTest {
      val added = assertIs<AddTapeOutcome.Added>(addTape(video))

      assertEquals(listOf(added.tape), repository.current)
      assertEquals(listOf(video), added.tape.parts.map { it.video })
      assertEquals(length, added.tape.parts.runtime())
      assertEquals(listOf(true), added.tape.parts.map { it.ready })
      assertEquals(PictureRatio(1920, 1080), added.tape.frame)
      assertEquals(shot, added.tape.recordedAt)
    }

  @Test
  fun addTape_videoAlreadyATape_returnsExisting() =
    runTest {
      val first = assertIs<AddTapeOutcome.Added>(addTape(video))

      val second = assertIs<AddTapeOutcome.Existing>(addTape(video))

      assertEquals(first.tape, second.tape)
      assertEquals(1, repository.current.size)
    }

  @Test
  fun addTape_sameVideoThroughAnotherUri_returnsExisting() =
    runTest {
      val picked = VideoRef.Uri("content://media/picker/0/com.android.providers.media.photopicker/media/7")
      val listed = VideoRef.Uri("content://media/external/video/media/7")
      identity.sameAs[listed] = picked
      val first = assertIs<AddTapeOutcome.Added>(addTape(picked))

      val second = assertIs<AddTapeOutcome.Existing>(addTape(listed))

      assertEquals(first.tape, second.tape)
      assertEquals(1, repository.current.size)
    }

  @Test
  fun addTape_videoAlreadyATapeAndNeverReuse_makesAnotherTape() =
    runTest {
      val first = assertIs<AddTapeOutcome.Added>(addTape(video))

      val second = assertIs<AddTapeOutcome.Added>(addTape(video, TapeReuse.Never))

      assertNotEquals(first.tape.id, second.tape.id)
      assertEquals(2, repository.current.size)
    }

  @Test
  fun addTape_videoOnTwoTapes_returnsTheNewestOfThem() =
    runTest {
      assertIs<AddTapeOutcome.Added>(addTape(video))
      val newer = assertIs<AddTapeOutcome.Added>(addTape(video, TapeReuse.Never))

      val again = assertIs<AddTapeOutcome.Existing>(addTape(video))

      assertEquals(newer.tape.id, again.tape.id)
    }

  @Test
  fun addTape_videoNotOnTheDeviceWhoseShapeIsKnown_getsThatFrameAtOnce() =
    runTest {
      downloads.pending[video] = PendingVideo(7.minutes, IntSize(1080, 1920))

      val added = assertIs<AddTapeOutcome.Added>(addTape(video))

      assertEquals(PictureRatio(1080, 1920), added.tape.frame)
      assertFalse(added.tape.frameProvisional)
      assertTrue(prober.probed.isEmpty())
    }

  @Test
  fun addTape_videoNotOnTheDeviceWhoseShapeIsNotKnown_getsAFrameThatIsSettledWhenTheVideoIsRead() =
    runTest {
      downloads.pending[video] = PendingVideo(7.minutes)

      val added = assertIs<AddTapeOutcome.Added>(addTape(video))
      assertEquals(DefaultTapeFrame, added.tape.frame)
      assertTrue(added.tape.frameProvisional)

      repository.setDisplaySize(
        added.tape.parts
          .single()
          .id,
        IntSize(1080, 1920),
      )

      assertEquals(PictureRatio(1080, 1920), repository.current.single().frame)
      assertFalse(repository.current.single().frameProvisional)
    }
}
