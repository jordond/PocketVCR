package com.pocketvcr.core.data.tape

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.pocketvcr.core.data.tape.db.TapeDao
import com.pocketvcr.core.data.tape.db.TapeDatabase
import com.pocketvcr.core.data.tape.db.TapeEntity
import com.pocketvcr.core.data.tape.db.TapePartEntity
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.media.pictures.FakeLabelPictures
import com.pocketvcr.core.platform.media.pictures.FakePartPictures
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoIdentity
import com.pocketvcr.testing.SetClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class RoomTapeRepositoryDiscardTest {
  private val video = VideoRef.Kept("shared.mp4")
  private val access = FakeVideoAccess()
  private val labels = FakeLabelPictures()
  private val copies = FakeTapeCopies()

  // Holds the next put-back's write open until it is completed, and an add's once a test sets holdAdds.
  private val writing = CompletableDeferred<Unit>()
  private val written = CompletableDeferred<Unit>()
  private var holdAdds = false

  /**
   * Runs the repository's queries on the test's scheduler, so the test, not a thread of the
   * database's, decides what runs while a write is held open.
   */
  private fun TestScope.repository(database: TapeDatabase): RoomTapeRepository {
    val real = database.tapes()
    val holding =
      object : TapeDao by real {
        override suspend fun upsert(
          tape: TapeEntity,
          parts: List<TapePartEntity>,
        ) {
          if (holdAdds) {
            writing.complete(Unit)
            written.await()
          }
          real.upsert(tape, parts)
        }

        override suspend fun restore(
          tape: TapeEntity,
          parts: List<TapePartEntity>,
          mostOnShelf: Int?,
        ): Boolean {
          writing.complete(Unit)
          written.await()
          return real.restore(tape, parts, mostOnShelf)
        }
      }
    return RoomTapeRepository(
      holding,
      access,
      labels,
      FakePartPictures(),
      SetClock(Instant.fromEpochMilliseconds(1_700_000_000_000)),
      FakeVideoIdentity(),
      copies,
      VideosOnOffer(),
    )
  }

  @Test
  fun discard_whileATapeThatHoldsTheSameVideoIsPutBack_keepsWhatThatTapeNeeds() =
    runTest {
      val database =
        Room
          .inMemoryDatabaseBuilder<TapeDatabase>()
          .setDriver(BundledSQLiteDriver())
          .setQueryCoroutineContext(StandardTestDispatcher(testScheduler))
          .build()
      try {
        val repository = repository(database)
        val kept = repository.addVideo(video, 2.minutes)
        val other = repository.addVideo(video, 2.minutes, reuse = TapeReuse.Never)
        repository.remove(kept.id)
        repository.remove(other.id)

        val undo = launch { repository.restore(kept) }
        writing.await()
        val lapse = launch { repository.discard(other) }
        runCurrent()
        written.complete(Unit)
        undo.join()
        lapse.join()

        assertEquals(listOf(kept.id), repository.tapes.first().map { it.id })
        assertTrue(access.forgotten.isEmpty())
        assertTrue(copies.deleted.isEmpty())
        assertEquals(listOf(other.id), labels.deleted)
      } finally {
        database.close()
      }
    }

  @Test
  fun discard_whileATapeOfTheSameVideoIsAdded_keepsWhatTheNewTapeNeeds() =
    runTest {
      val database =
        Room
          .inMemoryDatabaseBuilder<TapeDatabase>()
          .setDriver(BundledSQLiteDriver())
          .setQueryCoroutineContext(StandardTestDispatcher(testScheduler))
          .build()
      try {
        val repository = repository(database)
        val gone = repository.addVideo(video, 2.minutes)
        repository.remove(gone.id)
        holdAdds = true

        val add = launch { repository.addVideo(video, 2.minutes, reuse = TapeReuse.Never) }
        writing.await()
        val discard = launch { repository.discard(gone) }
        runCurrent()
        written.complete(Unit)
        add.join()
        discard.join()

        assertEquals(1, repository.tapes.first().size)
        assertTrue(access.forgotten.isEmpty())
        assertTrue(copies.deleted.isEmpty())
      } finally {
        database.close()
      }
    }
}
