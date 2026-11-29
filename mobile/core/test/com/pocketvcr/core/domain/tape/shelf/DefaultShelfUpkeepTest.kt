package com.pocketvcr.core.domain.tape.shelf

import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.metadata.RecordedDateReader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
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

class DefaultShelfUpkeepTest {
  private val repository = FakeTapeRepository()
  private val settings = FakeSettingsRepository()

  private fun test(body: suspend TestScope.() -> Unit) = runTest { body() }

  private fun TestScope.upkeep(reader: RecordedDateReader) =
    DefaultShelfUpkeep(repository, settings, reader, backgroundScope)

  private fun TestScope.open(reader: RecordedDateReader) {
    upkeep(reader).start()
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
  fun start_always_sweepsWhatRemovedTapesLeftBehind() =
    test {
      open(CountingReader())

      assertEquals(1, repository.sweeps)
    }

  @Test
  fun start_calledAgain_doesNotSweepOrReadAgain() =
    test {
      val video = VideoRef.File("1")
      repository.addVideo(video, Length)
      val reader = CountingReader(mapOf(video to Shot))
      val upkeep = upkeep(reader)

      upkeep.start()
      runCurrent()
      settings.settings.value = AppSettings()
      upkeep.start()
      runCurrent()

      assertEquals(1, repository.sweeps)
      assertEquals<List<VideoRef>>(listOf(video), reader.read)
    }

  @Test
  fun start_withTheFlagUnset_storesDatesForTapesWithoutOneAndSetsTheFlag() =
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
  fun start_withTheFlagUnset_storesTheDateOnTheVideoItWasReadFrom() =
    test {
      val video = VideoRef.File("1")
      repository.addVideo(video, Length)

      open(CountingReader(mapOf(video to Shot)))

      assertEquals(Shot, partRecordedAt(video))
    }

  @Test
  fun start_withAFirstVideoThatHasADate_keepsTheVideosOwn() =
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
  fun start_beforeTheStoredSettingsAreRead_goesByTheStoredFlag() =
    test {
      settings.unread = AppSettings(recordedDatesRead = true)
      val video = VideoRef.File("1")
      repository.addVideo(video, Length)
      val reader = CountingReader(mapOf(video to Shot))

      open(reader)

      assertTrue(reader.read.isEmpty())
    }

  @Test
  fun start_withTheFlagSet_doesNotCallTheReader() =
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
  fun start_withATapeThatAlreadyHasADate_leavesItAlone() =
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
  fun start_whenTheReaderFailsForOneTape_stillReadsTheOthersAndSetsTheFlag() =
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
  fun start_whenNoTapeHasADate_stillSetsTheFlag() =
    test {
      assertFalse(settings.settings.value.recordedDatesRead)

      open(CountingReader())

      assertTrue(settings.settings.value.recordedDatesRead)
    }
}
