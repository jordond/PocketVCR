package app.bekindrewind.feature.library.data

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.VideoAccess
import app.bekindrewind.core.platform.media.FakeLabelPictures
import app.bekindrewind.feature.library.data.db.TapeDatabase
import app.bekindrewind.feature.library.data.db.TapeEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val Start = Instant.fromEpochMilliseconds(1_700_000_000_000)
private val Length = 2.minutes

/** A clock that moves on a second each time it is read, so tapes added in a row have an order. */
private class SteppingClock : Clock {
  private var reads = 0

  override fun now(): Instant = Start + (reads++).seconds
}

private class RecordingVideoAccess : VideoAccess {
  val kept = mutableListOf<VideoRef>()
  val forgotten = mutableListOf<VideoRef>()
  var spared: List<VideoRef>? = null

  override fun keep(video: VideoRef) {
    kept += video
  }

  override suspend fun forget(video: VideoRef) {
    forgotten += video
  }

  override suspend fun forgetAllExcept(videos: List<VideoRef>) {
    spared = videos
  }
}

class RoomTapeRepositoryTest {
  private val database =
    Room
      .inMemoryDatabaseBuilder<TapeDatabase>()
      .setDriver(BundledSQLiteDriver())
      .build()
  private val access = RecordingVideoAccess()
  private val labels = FakeLabelPictures()
  private val kept = access.kept
  private val repository = RoomTapeRepository(database.tapes(), access, labels, SteppingClock())

  @AfterTest
  fun tearDown() = database.close()

  @Test
  fun tapes_onAnEmptyShelf_isEmpty() =
    runTest {
      assertEquals(emptyList(), repository.tapes.first())
    }

  @Test
  fun add_storesTheTapeUnnamedAndReturnsIt() =
    runTest {
      val tape = repository.add(VideoRef.File("/videos/holiday.mp4"), Length)

      assertNull(tape.name)
      assertEquals(Length, tape.duration)
      assertEquals(Start, tape.addedAt)
      assertEquals(listOf(tape), repository.tapes.first())
    }

  @Test
  fun add_asksToKeepAccessToTheVideo() =
    runTest {
      repository.add(VideoRef.Uri("content://media/video/42"), Length)

      assertEquals(listOf<VideoRef>(VideoRef.Uri("content://media/video/42")), kept)
    }

  @Test
  fun add_keepsEitherKindOfVideoRef() =
    runTest {
      repository.add(VideoRef.File("/videos/a.mp4"), Length)
      repository.add(VideoRef.Uri("content://media/video/42"), Length)

      val videos = repository.tapes.first().map { it.video }

      assertEquals(listOf(VideoRef.Uri("content://media/video/42"), VideoRef.File("/videos/a.mp4")), videos)
    }

  @Test
  fun tapes_areNewestFirst() =
    runTest {
      val first = repository.add(VideoRef.File("1"), Length)
      val second = repository.add(VideoRef.File("2"), Length)
      val third = repository.add(VideoRef.File("3"), Length)

      assertEquals(listOf(third, second, first), repository.tapes.first())
    }

  @Test
  fun rename_changesTheNameAndNothingElse() =
    runTest {
      val tape = repository.add(VideoRef.File("1"), Length)

      repository.rename(tape.id, "Wedding")

      assertEquals(listOf(tape.copy(name = "Wedding")), repository.tapes.first())
    }

  @Test
  fun remove_takesOnlyThatTapeOffTheShelf() =
    runTest {
      val kept = repository.add(VideoRef.File("1"), Length)
      val removed = repository.add(VideoRef.File("2"), Length)

      repository.remove(removed.id)

      assertEquals(listOf(kept), repository.tapes.first())
    }

  @Test
  fun restore_afterRemove_putsTheTapeBackWhereItWas() =
    runTest {
      val older = repository.add(VideoRef.File("1"), Length)
      val newer = repository.add(VideoRef.File("2"), Length)
      repository.rename(older.id, "Wedding")
      val named = older.copy(name = "Wedding")
      repository.remove(older.id)

      repository.restore(named)

      assertEquals(listOf(newer, named), repository.tapes.first())
    }

  @Test
  fun tapes_withARowWhoseVideoCannotBeRead_leaveThatRowOut() =
    runTest {
      val good = repository.add(VideoRef.File("1"), Length)
      database.tapes().upsert(
        TapeEntity(id = "bad", name = "Bad", video = "not json", durationMillis = 0, addedAt = 0),
      )

      assertEquals(listOf(good), repository.tapes.first())
    }

  @Test
  fun discard_forgetsTheTapesVideo() =
    runTest {
      val tape = repository.add(VideoRef.Kept("a.mp4"), Length)
      repository.remove(tape.id)

      repository.discard(tape)

      assertEquals(listOf<VideoRef>(VideoRef.Kept("a.mp4")), access.forgotten)
      assertEquals(listOf(tape.id), labels.deleted)
    }

  @Test
  fun sweep_sparesTheVideosOfTheTapesOnTheShelf() =
    runTest {
      val kept = repository.add(VideoRef.Kept("a.mp4"), Length)
      val removed = repository.add(VideoRef.Kept("b.mp4"), Length)
      repository.remove(removed.id)

      repository.sweep()

      assertEquals(listOf<VideoRef>(VideoRef.Kept("a.mp4")), access.spared)
      assertEquals(setOf(kept.id), labels.spared)
    }
}
