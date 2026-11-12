package app.bekindrewind.feature.library.ui

import androidx.compose.ui.unit.IntSize
import app.bekindrewind.core.domain.export.FakeExportSession
import app.bekindrewind.core.domain.settings.AppSettings
import app.bekindrewind.core.domain.settings.FakeSettingsRepository
import app.bekindrewind.core.domain.tape.FakeTapeRepository
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.FakeVideoAccess
import app.bekindrewind.core.platform.media.FakeLabelPictures
import app.bekindrewind.core.platform.media.FakeVideoProber
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.core.platform.media.RecordedDateReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private val Length = 3.minutes
private val Shot = Instant.parse("2019-07-04T10:30:00Z")
private val Kept = Instant.parse("2020-01-01T00:00:00Z")
private val Playable =
  ProbeOutcome.Playable(VideoInfo(duration = Length, displaySize = IntSize(1920, 1080), frameRate = 30f))

private class CountingReader(
  private val dates: Map<VideoRef, Instant?> = emptyMap(),
  private val failing: Set<VideoRef> = emptySet(),
) : RecordedDateReader {
  val read = mutableListOf<VideoRef>()

  override suspend fun recordedAt(video: VideoRef): Instant? {
    read += video
    if (video in failing) error("unreadable")
    return dates[video]
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ShelfModelBackfillTest {
  private val dispatcher = StandardTestDispatcher()
  private val repository = FakeTapeRepository()
  private val settings = FakeSettingsRepository()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun TestScope.open(reader: RecordedDateReader) {
    ShelfModel(
      repository,
      FakeVideoProber(Playable),
      FakeLabelPictures(),
      FakeVideoAccess(),
      settings,
      FakeExportSession(),
      reader,
    )
    runCurrent()
  }

  private suspend fun recordedAt(video: VideoRef) =
    repository.tapes
      .first()
      .first { it.video == video }
      .recordedAt

  @Test
  fun init_withTheFlagUnset_storesDatesForTapesWithoutOneAndSetsTheFlag() =
    test {
      val first = VideoRef.File("1")
      val second = VideoRef.File("2")
      repository.add(first, Length)
      repository.add(second, Length)

      open(CountingReader(mapOf(first to Shot, second to Kept)))

      assertEquals(Shot, recordedAt(first))
      assertEquals(Kept, recordedAt(second))
      assertTrue(settings.settings.value.recordedDatesRead)
    }

  @Test
  fun init_beforeTheStoredSettingsAreRead_goesByTheStoredFlag() =
    test {
      settings.unread = AppSettings(recordedDatesRead = true)
      val video = VideoRef.File("1")
      repository.add(video, Length)
      val reader = CountingReader(mapOf(video to Shot))

      open(reader)

      assertTrue(reader.read.isEmpty())
    }

  @Test
  fun init_withTheFlagSet_doesNotCallTheReader() =
    test {
      settings.settings.value = AppSettings(recordedDatesRead = true)
      val video = VideoRef.File("1")
      repository.add(video, Length)
      val reader = CountingReader(mapOf(video to Shot))

      open(reader)

      assertTrue(reader.read.isEmpty())
      assertNull(recordedAt(video))
    }

  @Test
  fun init_withATapeThatAlreadyHasADate_leavesItAlone() =
    test {
      val dated = VideoRef.File("1")
      val bare = VideoRef.File("2")
      repository.add(dated, Length, Kept)
      repository.add(bare, Length)
      val reader = CountingReader(mapOf(dated to Shot, bare to Shot))

      open(reader)

      assertEquals(Kept, recordedAt(dated))
      assertEquals<List<VideoRef>>(listOf(bare), reader.read)
    }

  @Test
  fun init_whenTheReaderFailsForOneTape_stillReadsTheOthersAndSetsTheFlag() =
    test {
      val broken = VideoRef.File("1")
      val fine = VideoRef.File("2")
      repository.add(broken, Length)
      repository.add(fine, Length)

      open(CountingReader(mapOf(fine to Shot), failing = setOf(broken)))

      assertNull(recordedAt(broken))
      assertEquals(Shot, recordedAt(fine))
      assertTrue(settings.settings.value.recordedDatesRead)
    }

  @Test
  fun init_whenNoTapeHasADate_stillSetsTheFlag() =
    test {
      assertFalse(settings.settings.value.recordedDatesRead)

      open(CountingReader())

      assertTrue(settings.settings.value.recordedDatesRead)
    }
}
