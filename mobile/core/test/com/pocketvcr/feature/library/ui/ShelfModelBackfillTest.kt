package com.pocketvcr.feature.library.ui

import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.tape.FakeAddTape
import com.pocketvcr.core.domain.tape.FakePrepareParts
import com.pocketvcr.core.domain.tape.FakeShelfNotices
import com.pocketvcr.core.domain.tape.FakeShelveVideo
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.files.FakeVideoLibrary
import com.pocketvcr.core.platform.media.FakeTapeLabels
import com.pocketvcr.core.platform.media.RecordedDateReader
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
      FakeShelveVideo(FakeAddTape()),
      FakeTapeLabels(),
      FakeVideoAccess(),
      settings,
      FakeExportSession(),
      reader,
      FakeVideoLibrary(),
      FakeMembershipRepository(),
      FakePrepareParts(),
      FakeShelfNotices(),
      backgroundScope,
    )
    runCurrent()
  }

  private suspend fun recordedAt(video: VideoRef) =
    repository.tapes
      .first()
      .first { tape -> tape.parts.first().video == video }
      .recordedAt

  private suspend fun partRecordedAt(video: VideoRef) =
    repository.tapes
      .first()
      .firstNotNullOf { tape -> tape.parts.firstOrNull { it.video == video } }
      .recordedAt

  @Test
  fun init_withTheFlagUnset_storesDatesForTapesWithoutOneAndSetsTheFlag() =
    test {
      val first = VideoRef.File("1")
      val second = VideoRef.File("2")
      repository.addVideo(first, Length)
      repository.addVideo(second, Length)

      open(CountingReader(mapOf(first to Shot, second to Kept)))

      assertEquals(Shot, recordedAt(first))
      assertEquals(Kept, recordedAt(second))
      assertTrue(settings.settings.value.recordedDatesRead)
    }

  @Test
  fun init_withTheFlagUnset_storesTheDateOnTheVideoItWasReadFrom() =
    test {
      val video = VideoRef.File("1")
      repository.addVideo(video, Length)

      open(CountingReader(mapOf(video to Shot)))

      assertEquals(Shot, partRecordedAt(video))
    }

  @Test
  fun init_withAFirstVideoThatHasADate_keepsTheVideosOwn() =
    test {
      val undated = VideoRef.File("1")
      val dated = VideoRef.File("2")
      val tape = repository.addVideo(undated, Length)
      repository.addParts(tape.id, listOf(NewPart(dated, Length, recordedAt = Kept)))
      repository.removePart(tape.id, tape.parts.first().id)

      open(CountingReader(mapOf(dated to Shot)))

      assertEquals(Kept, partRecordedAt(dated))
    }

  @Test
  fun init_beforeTheStoredSettingsAreRead_goesByTheStoredFlag() =
    test {
      settings.unread = AppSettings(recordedDatesRead = true)
      val video = VideoRef.File("1")
      repository.addVideo(video, Length)
      val reader = CountingReader(mapOf(video to Shot))

      open(reader)

      assertTrue(reader.read.isEmpty())
    }

  @Test
  fun init_withTheFlagSet_doesNotCallTheReader() =
    test {
      settings.settings.value = AppSettings(recordedDatesRead = true)
      val video = VideoRef.File("1")
      repository.addVideo(video, Length)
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
      repository.addVideo(dated, Length, Kept)
      repository.addVideo(bare, Length)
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
      repository.addVideo(broken, Length)
      repository.addVideo(fine, Length)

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
