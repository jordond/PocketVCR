package app.bekindrewind.feature.library.domain

import androidx.compose.ui.unit.IntSize
import app.bekindrewind.core.domain.tape.AddTapeOutcome
import app.bekindrewind.core.domain.tape.FakeTapeRepository
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.FakeVideoDownloads
import app.bekindrewind.core.platform.files.FakeVideoIdentity
import app.bekindrewind.core.platform.files.PendingVideo
import app.bekindrewind.core.platform.media.FakeRecordedDateReader
import app.bekindrewind.core.platform.media.FakeVideoProber
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.ProbeOutcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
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
  private val addTape = DefaultAddTape(repository, prober, reader, identity, downloads)

  @Test
  fun addTape_videoNotOnTheDevice_storesItUnreadWithTheLengthItIsKnownBy() =
    runTest {
      downloads.pending[video] = PendingVideo(7.minutes)

      val added = assertIs<AddTapeOutcome.Added>(addTape(video))

      assertEquals(7.minutes, added.tape.duration)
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
      assertEquals(video, added.tape.video)
      assertEquals(length, added.tape.duration)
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
}
