package com.pocketvcr.core.data.tape

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.pocketvcr.core.data.tape.db.TapeDatabase
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.media.pictures.FakeLabelPictures
import com.pocketvcr.core.platform.media.pictures.FakePartPictures
import com.pocketvcr.core.platform.video.FakeVideoIdentity
import com.pocketvcr.testing.SetClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Checks that Room's generated code and the bundled SQLite run on iOS, not only compile.
 */
class RoomOnIosTest {
  @Test
  fun add_thenRead_roundTripsThroughSqlite() =
    runTest {
      val database =
        Room
          .inMemoryDatabaseBuilder<TapeDatabase>()
          .setDriver(BundledSQLiteDriver())
          .build()
      val repository =
        RoomTapeRepository(
          database.tapes(),
          access = {},
          labels = FakeLabelPictures(),
          partPictures = FakePartPictures(),
          clock = SetClock(Instant.fromEpochMilliseconds(1_700_000_000_000)),
          identity = FakeVideoIdentity(),
          copies = FakeTapeCopies(),
          onOffer = VideosOnOffer(),
        )

      val tape = repository.addVideo(VideoRef.Uri("file:///tape.mov"), 2.minutes)
      repository.relabel(tape.id, "Renamed", tape.sleeve, SleeveStyle.Plain, TapeCase.Sleeve, emptyList())

      assertEquals(listOf<String?>("Renamed"), repository.tapes.first().map { it.name })
      database.close()
    }
}
