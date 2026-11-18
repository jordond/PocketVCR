package com.pocketvcr.feature.library.data

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.files.FakeVideoIdentity
import com.pocketvcr.core.platform.media.FakeLabelPictures
import com.pocketvcr.core.platform.media.FakePartPictures
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.feature.library.data.db.TapeDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/** Spike 0.9: Room's generated code and the bundled SQLite run on iOS, not only compile. */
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
          clock = Clock.System,
          identity = FakeVideoIdentity(),
          copies = FakeTapeCopies(),
        )

      val tape = repository.addVideo(VideoRef.Uri("file:///tape.mov"), 2.minutes)
      repository.relabel(tape.id, "Renamed", tape.sleeve, SleeveStyle.Plain, emptyList())

      assertEquals(listOf<String?>("Renamed"), repository.tapes.first().map { it.name })
      database.close()
    }
}
