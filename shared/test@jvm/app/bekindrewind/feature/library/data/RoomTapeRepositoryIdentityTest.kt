package app.bekindrewind.feature.library.data

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.FakeVideoAccess
import app.bekindrewind.core.platform.files.FakeVideoIdentity
import app.bekindrewind.core.platform.media.FakeLabelPictures
import app.bekindrewind.core.platform.media.FakeTapeCopies
import app.bekindrewind.feature.library.data.db.TapeDatabase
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
    RoomTapeRepository(database.tapes(), access, FakeLabelPictures(), WholeMillisecondClock, identity, FakeTapeCopies())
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
      val first = repository.add(listed, length)

      val again = repository.add(picked, length)

      assertEquals(first, again)
      assertEquals(listOf(first), repository.tapes.first())
    }

  @Test
  fun restore_ofTheSameVideoThroughAnotherUri_doesNothing() =
    runTest {
      val onShelf = repository.add(listed, length)

      repository.restore(onShelf.copy(video = picked, name = "Other"))

      assertEquals(listOf(onShelf), repository.tapes.first())
    }

  @Test
  fun discard_ofTheSameVideoThroughAnotherUri_keepsTheVideo() =
    runTest {
      val removed = repository.add(picked, length)
      repository.remove(removed.id)
      repository.add(listed, length)

      repository.discard(removed)

      assertEquals(emptyList(), access.forgotten)
    }
}
