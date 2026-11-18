package com.pocketvcr.feature.library.data

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.domain.tape.tape
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.files.FakeVideoIdentity
import com.pocketvcr.core.platform.media.FakeLabelPictures
import com.pocketvcr.core.platform.media.FakePartPictures
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.feature.library.data.db.TapeDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private object WholeMillisecondClock : Clock {
  override fun now(): Instant = Instant.fromEpochMilliseconds(1_700_000_000_000)
}

class RoomTapeRepositoryIdentityTest {
  private val database =
    Room
      .inMemoryDatabaseBuilder<TapeDatabase>()
      .setDriver(BundledSQLiteDriver())
      .build()
  private val access = FakeVideoAccess()
  private val identity = FakeVideoIdentity()
  private val repository =
    RoomTapeRepository(
      database.tapes(),
      access,
      FakeLabelPictures(),
      FakePartPictures(),
      WholeMillisecondClock,
      identity,
      FakeTapeCopies(),
    )
  private val length = 2.minutes
  private val listed = VideoRef.Uri("content://media/external/video/media/42")
  private val picked = VideoRef.Uri("content://media/picker/0/com.android.providers.media.photopicker/media/42")

  init {
    identity.sameAs[picked] = listed
  }

  @AfterTest
  fun tearDown() = database.close()

  @Test
  fun add_ofTheSameVideoThroughAnotherUri_returnsTheTapeAlreadyOnShelf() =
    runTest {
      val first = repository.addVideo(listed, length)

      val again = repository.addVideo(picked, length)

      assertEquals(first, again)
      assertEquals(listOf(first), repository.tapes.first())
    }

  @Test
  fun restore_ofTheSameVideoThroughAnotherUri_putsTheTapeBackBesideTheOther() =
    runTest {
      val onShelf = repository.addVideo(listed, length)

      repository.restore(tape(picked, id = "other", name = "Other"))

      assertEquals(setOf(onShelf.id, TapeId("other")), repository.tapes.first().mapTo(mutableSetOf()) { it.id })
    }

  @Test
  fun discard_ofTheSameVideoThroughAnotherUri_keepsTheVideo() =
    runTest {
      val removed = repository.addVideo(picked, length)
      repository.remove(removed.id)
      repository.addVideo(listed, length)

      repository.discard(removed)

      assertEquals(emptyList(), access.forgotten)
    }
}
