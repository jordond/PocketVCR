package com.pocketvcr.core.data.tape

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.pocketvcr.core.data.tape.db.TapeDatabase
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.media.pictures.FakeLabelPictures
import com.pocketvcr.core.platform.media.pictures.FakePartPictures
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoIdentity
import com.pocketvcr.testing.SetClock
import kotlin.coroutines.CoroutineContext
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Runs a [RoomTapeRepository] over an in-memory [TapeDatabase], with fakes of everything else it
 * touches. A test calls [close] once it is done. Given [queries], the database runs its queries there,
 * such as on a test's scheduler, so virtual time decides what runs between them.
 */
internal class RoomTapeRig(
  val clock: Clock = SetClock(Instant.fromEpochMilliseconds(1_700_000_000_000)),
  val identity: FakeVideoIdentity = FakeVideoIdentity(),
  val copies: FakeTapeCopies = FakeTapeCopies(),
  queries: CoroutineContext? = null,
) {
  val database =
    Room
      .inMemoryDatabaseBuilder<TapeDatabase>()
      .setDriver(BundledSQLiteDriver())
      .apply { queries?.let(::setQueryCoroutineContext) }
      .build()
  val access = FakeVideoAccess()
  val labels = FakeLabelPictures()
  val pictures = FakePartPictures()
  val onOffer = VideosOnOffer()
  val repository = RoomTapeRepository(database.tapes(), access, labels, pictures, clock, identity, copies, onOffer)

  fun close() = database.close()
}
