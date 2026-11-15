package com.pocketvcr.feature.library.data

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.FakeVideoIdentity
import com.pocketvcr.core.platform.files.VideoAccess
import com.pocketvcr.core.platform.media.FakeLabelPictures
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.feature.library.data.db.TapeDatabase
import com.pocketvcr.feature.library.data.db.TapeEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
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
  private val copies = FakeTapeCopies()
  private val repository =
    RoomTapeRepository(database.tapes(), access, labels, SteppingClock(), FakeVideoIdentity(), copies)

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
  fun relabel_changesTheNameAndTheSleeveAndNothingElse() =
    runTest {
      val tape = repository.add(VideoRef.File("1"), Length)

      repository.relabel(tape.id, "Wedding", Sleeve.InkSoft, SleeveStyle.Plain, emptyList())

      assertEquals(listOf(tape.copy(name = "Wedding", sleeve = Sleeve.InkSoft)), repository.tapes.first())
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
      repository.relabel(older.id, "Wedding", older.sleeve, SleeveStyle.Plain, emptyList())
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
  fun add_ofTheSameVideo_returnsTheTapeAlreadyOnTheShelf() =
    runTest {
      val first = repository.add(VideoRef.Uri("content://media/video/42"), Length)

      val again = repository.add(VideoRef.Uri("content://media/video/42"), 5.minutes)

      assertEquals(first, again)
      assertEquals(listOf(first), repository.tapes.first())
      assertEquals(1, kept.size)
    }

  @Test
  fun add_ofAKeptVideo_neverMatches() =
    runTest {
      val first = repository.add(VideoRef.Kept("a.mp4"), Length)
      val second = repository.add(VideoRef.Kept("a.mp4"), Length)

      assertNotEquals(first.id, second.id)
      assertEquals(2, repository.tapes.first().size)
    }

  @Test
  fun setLook_thenTape_roundTripsTheLook() =
    runTest {
      val tape = repository.add(VideoRef.File("1"), Length)
      val look =
        VhsLook(wear = 0.8f, tapeSpeed = TapeSpeed.EP, tracking = -0.5f, shape = PictureShape.FourByThree, seed = 7)
      assertNull(repository.tape(tape.id).first()?.look)

      repository.setLook(tape.id, look)

      assertEquals(look, repository.tape(tape.id).first()?.look)
    }

  @Test
  fun tape_withALookThatCannotBeRead_hasNoLook() =
    runTest {
      database.tapes().upsert(entity("bad-json", look = "not json"))
      database.tapes().upsert(entity("bad-range", look = """{"wear":2.0}"""))

      assertNull(repository.tape(TapeId("bad-json")).first()?.look)
      assertNull(repository.tape(TapeId("bad-range")).first()?.look)
      assertEquals(2, repository.tapes.first().size)
    }

  @Test
  fun tape_ofAnIdNotOnTheShelf_isNull() =
    runTest {
      assertNull(repository.tape(TapeId("missing")).first())
    }

  @Test
  fun markPlayed_stampsTheTime() =
    runTest {
      val tape = repository.add(VideoRef.File("1"), Length)
      assertNull(tape.lastPlayedAt)

      repository.markPlayed(tape.id)

      val played = repository.tape(tape.id).first()!!
      assertEquals(Start + 1.seconds, played.lastPlayedAt)
    }

  @Test
  fun relabel_withNullName_putsTheTapeBackToItsDate() =
    runTest {
      val tape = repository.add(VideoRef.File("1"), Length)
      repository.relabel(tape.id, "Wedding", tape.sleeve, SleeveStyle.Plain, emptyList())

      repository.relabel(tape.id, null, tape.sleeve, SleeveStyle.Plain, emptyList())

      assertNull(repository.tape(tape.id).first()!!.name)
    }

  @Test
  fun restore_ofATapeWhoseVideoIsAlreadyOnTheShelf_doesNothing() =
    runTest {
      val onShelf = repository.add(VideoRef.File("1"), Length)

      repository.restore(onShelf.copy(id = TapeId("other"), name = "Other"))

      assertEquals(listOf(onShelf), repository.tapes.first())
    }

  @Test
  fun database_openedFromVersionOne_keepsItsTapesAtVersionFour() =
    runTest {
      val file = File.createTempFile("tapes", ".db")
      val video = """{"type":"com.pocketvcr.core.domain.tape.VideoRef.File","path":"/old.mp4"}"""
      val connection = BundledSQLiteDriver().open(file.absolutePath)
      try {
        connection.execSQL(
          "CREATE TABLE IF NOT EXISTS `tape` (`id` TEXT NOT NULL, `name` TEXT, `video` TEXT NOT NULL, " +
            "`durationMillis` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        connection.execSQL("INSERT INTO tape VALUES ('old', 'Old', '$video', 1000, 5)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL(
          "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'f753d20fe1fdb804dc204c8d7539acf7')",
        )
        connection.execSQL("PRAGMA user_version = 1")
      } finally {
        connection.close()
      }
      val migrated =
        Room
          .databaseBuilder<TapeDatabase>(name = file.absolutePath)
          .setDriver(BundledSQLiteDriver())
          .build()

      val tapes =
        RoomTapeRepository(
          migrated.tapes(),
          access,
          labels,
          SteppingClock(),
          FakeVideoIdentity(),
          copies,
        ).tapes.first()
      migrated.close()
      file.delete()

      assertEquals(listOf(TapeId("old")), tapes.map { it.id })
      assertEquals("Old", tapes.single().name)
      assertNull(tapes.single().look)
      assertNull(tapes.single().lastPlayedAt)
    }

  @Test
  fun add_withRecordedAt_storesIt() =
    runTest {
      val recorded = Instant.fromEpochMilliseconds(1_600_000_000_000)

      val tape = repository.add(VideoRef.File("1"), Length, recorded)

      assertEquals(recorded, repository.tape(tape.id).first()?.recordedAt)
      assertNull(repository.add(VideoRef.File("2"), Length).recordedAt)
    }

  @Test
  fun add_severalTapes_givesNeighboursDifferentSleevesInRotation() =
    runTest {
      val sleeves = List(5) { repository.add(VideoRef.File("$it"), Length).sleeve }

      assertEquals(Sleeve.entries + Sleeve.entries.first(), sleeves)
    }

  @Test
  fun setRecordedAt_storesItForThatTapeOnly() =
    runTest {
      val tape = repository.add(VideoRef.File("1"), Length)
      val other = repository.add(VideoRef.File("2"), Length)
      val recorded = Instant.fromEpochMilliseconds(1_600_000_000_000)

      repository.setRecordedAt(tape.id, recorded)

      assertEquals(recorded, repository.tape(tape.id).first()?.recordedAt)
      assertNull(repository.tape(other.id).first()?.recordedAt)
    }

  @Test
  fun relabel_changesThatTapesSleeveOnly() =
    runTest {
      val tape = repository.add(VideoRef.File("1"), Length)
      val other = repository.add(VideoRef.File("2"), Length)

      repository.relabel(tape.id, tape.name, Sleeve.InkSoft, SleeveStyle.Plain, emptyList())

      assertEquals(Sleeve.InkSoft, repository.tape(tape.id).first()?.sleeve)
      assertEquals(other.sleeve, repository.tape(other.id).first()?.sleeve)
    }

  @Test
  fun toTape_withoutAStoredSleeve_givesTheSameSleeveEveryTime() {
    val row = entity("some-tape", look = null)

    assertEquals(row.toTape()?.sleeve, row.copy().toTape()?.sleeve)
    assertEquals(row.toTape()?.sleeve, row.copy(sleeve = "Nonsense").toTape()?.sleeve)
  }

  @Test
  fun toEntity_thenToTape_keepsSleeveAndRecordedAt() {
    val tape = newTape(VideoRef.File("1"), Length, SteppingClock(), Sleeve.Yellow, Start)

    val back = tape.toEntity().toTape()

    assertEquals(Sleeve.Yellow, back?.sleeve)
    assertEquals(Start, back?.recordedAt)
  }

  @Test
  fun database_openedFromVersionTwo_keepsItsTapesAtVersionFour() =
    runTest {
      val file = File.createTempFile("tapes", ".db")
      val video = """{"type":"com.pocketvcr.core.domain.tape.VideoRef.File","path":"/old.mp4"}"""
      val connection = BundledSQLiteDriver().open(file.absolutePath)
      try {
        connection.execSQL(
          "CREATE TABLE IF NOT EXISTS `tape` (`id` TEXT NOT NULL, `name` TEXT, `video` TEXT NOT NULL, " +
            "`durationMillis` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `look` TEXT, `lastPlayedAt` INTEGER, " +
            "`ejectedRewound` INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(`id`))",
        )
        connection.execSQL("INSERT INTO tape VALUES ('old', 'Old', '$video', 1000, 5, NULL, NULL, 1)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL(
          "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '4496ad1f3cda6e3f2042ed3bb5a5d679')",
        )
        connection.execSQL("PRAGMA user_version = 2")
      } finally {
        connection.close()
      }
      val migrated =
        Room
          .databaseBuilder<TapeDatabase>(name = file.absolutePath)
          .setDriver(BundledSQLiteDriver())
          .build()

      val tapes =
        RoomTapeRepository(
          migrated.tapes(),
          access,
          labels,
          SteppingClock(),
          FakeVideoIdentity(),
          copies,
        ).tapes.first()
      migrated.close()
      file.delete()

      assertEquals(listOf(TapeId("old")), tapes.map { it.id })
      assertEquals("Old", tapes.single().name)
      assertNull(tapes.single().recordedAt)
      assertEquals(Sleeve.stableFor(TapeId("old")), tapes.single().sleeve)
    }

  @Test
  fun database_openedFromVersionThree_keepsItsTapesWithoutTheRewoundColumn() =
    runTest {
      val file = File.createTempFile("tapes", ".db")
      val video = """{"type":"com.pocketvcr.core.domain.tape.VideoRef.File","path":"/old.mp4"}"""
      val connection = BundledSQLiteDriver().open(file.absolutePath)
      try {
        connection.execSQL(
          "CREATE TABLE IF NOT EXISTS `tape` (`id` TEXT NOT NULL, `name` TEXT, `video` TEXT NOT NULL, " +
            "`durationMillis` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `look` TEXT, `lastPlayedAt` INTEGER, " +
            "`sleeve` TEXT, `recordedAt` INTEGER, `ejectedRewound` INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(`id`))",
        )
        connection.execSQL("INSERT INTO tape VALUES ('old', 'Old', '$video', 1000, 5, NULL, 7, 'Magenta', NULL, 0)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL(
          "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '2e8cc7eeae5ff5c889a982b5ce6567b6')",
        )
        connection.execSQL("PRAGMA user_version = 3")
      } finally {
        connection.close()
      }
      val migrated =
        Room
          .databaseBuilder<TapeDatabase>(name = file.absolutePath)
          .setDriver(BundledSQLiteDriver())
          .build()

      val tapes =
        RoomTapeRepository(
          migrated.tapes(),
          access,
          labels,
          SteppingClock(),
          FakeVideoIdentity(),
          copies,
        ).tapes.first()
      migrated.close()
      file.delete()

      assertEquals(listOf(TapeId("old")), tapes.map { it.id })
      assertEquals(Sleeve.Magenta, tapes.single().sleeve)
      assertEquals(Instant.fromEpochMilliseconds(7), tapes.single().lastPlayedAt)
    }

  @Test
  fun database_openedFromVersionFour_keepsItsTapesWithAPlainSleeveAndNoStickers() =
    runTest {
      val file = File.createTempFile("tapes", ".db")
      val video = """{"type":"com.pocketvcr.core.domain.tape.VideoRef.File","path":"/old.mp4"}"""
      val connection = BundledSQLiteDriver().open(file.absolutePath)
      try {
        connection.execSQL(
          "CREATE TABLE IF NOT EXISTS `tape` (`id` TEXT NOT NULL, `name` TEXT, `video` TEXT NOT NULL, " +
            "`durationMillis` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `look` TEXT, `lastPlayedAt` INTEGER, " +
            "`sleeve` TEXT, `recordedAt` INTEGER, PRIMARY KEY(`id`))",
        )
        connection.execSQL("INSERT INTO tape VALUES ('old', 'Old', '$video', 1000, 5, NULL, 7, 'Teal', NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL(
          "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'acb9deccae964e82fb82e6b2fe9cc85f')",
        )
        connection.execSQL("PRAGMA user_version = 4")
      } finally {
        connection.close()
      }
      val migrated =
        Room
          .databaseBuilder<TapeDatabase>(name = file.absolutePath)
          .setDriver(BundledSQLiteDriver())
          .build()
      val migratedRepository =
        RoomTapeRepository(migrated.tapes(), access, labels, SteppingClock(), FakeVideoIdentity(), copies)

      val before = migratedRepository.tapes.first().single()
      migratedRepository.relabel(before.id, "Old", Sleeve.Teal, SleeveStyle.Horror, listOf(LabelSticker.Scary))
      val after = migratedRepository.tapes.first().single()
      migrated.close()
      file.delete()

      assertEquals(Sleeve.Teal, before.sleeve)
      assertEquals(SleeveStyle.Plain, before.sleeveStyle)
      assertEquals(emptyList(), before.stickers)
      assertEquals(SleeveStyle.Horror, after.sleeveStyle)
      assertEquals(listOf(LabelSticker.Scary), after.stickers)
    }

  @Test
  fun relabel_withAStyleAndStickers_storesThem() =
    runTest {
      val tape = repository.add(VideoRef.File("1"), Length)
      val stickers = listOf(LabelSticker.JustMarried, LabelSticker.FirstDance)

      repository.relabel(tape.id, "Wedding", tape.sleeve, SleeveStyle.Wedding, stickers)

      assertEquals(
        listOf(tape.copy(name = "Wedding", sleeveStyle = SleeveStyle.Wedding, stickers = stickers)),
        repository.tapes.first(),
      )
    }

  @Test
  fun toTape_withAStyleOrAStickerThatIsNoLongerOne_fallsBackAndKeepsTheRest() {
    val row = entity("some-tape", look = null).copy(sleeveStyle = "Western", stickers = "Scary,Yeehaw,Boom,Uncut")

    val tape = row.toTape()

    assertEquals(SleeveStyle.Plain, tape?.sleeveStyle)
    assertEquals(listOf(LabelSticker.Scary, LabelSticker.Boom), tape?.stickers)
  }

  private fun entity(
    id: String,
    look: String?,
  ) = TapeEntity(
    id = id,
    name = null,
    video = """{"type":"com.pocketvcr.core.domain.tape.VideoRef.File","path":"$id"}""",
    durationMillis = 0,
    addedAt = 0,
    look = look,
  )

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
  fun discard_deletesTheTapesCopy() =
    runTest {
      val tape = repository.add(VideoRef.File("1"), Length)
      repository.remove(tape.id)

      repository.discard(tape)

      assertEquals(listOf(tape.id), copies.deleted)
    }

  @Test
  fun discard_ofATapeWhoseVideoIsBackOnTheShelf_keepsTheVideo() =
    runTest {
      val removed = repository.add(VideoRef.File("1"), Length)
      repository.remove(removed.id)
      repository.add(VideoRef.File("1"), Length)

      repository.discard(removed)

      assertEquals(emptyList(), access.forgotten)
      assertEquals(listOf(removed.id), labels.deleted)
    }

  @Test
  fun clear_tapesWithLabels_removesRowsAndLabels() =
    runTest {
      repository.add(VideoRef.Kept("a.mp4"), Length)
      repository.add(VideoRef.Kept("b.mp4"), Length)

      repository.clear()

      assertEquals(emptyList(), repository.tapes.first())
      assertEquals(emptyList<VideoRef>(), access.spared)
      assertEquals(emptySet(), labels.spared)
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
      assertEquals(setOf(kept.id), copies.spared)
    }
}
