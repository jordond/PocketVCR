package com.pocketvcr.feature.library.data

import androidx.compose.ui.unit.IntSize
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.tape.DefaultTapeFrame
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartRestore
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.files.FakeVideoIdentity
import com.pocketvcr.core.platform.files.VideoAccess
import com.pocketvcr.core.platform.media.FakeLabelPictures
import com.pocketvcr.core.platform.media.FakePartPictures
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.core.platform.media.PartPictures
import com.pocketvcr.feature.library.data.db.TapeDao
import com.pocketvcr.feature.library.data.db.TapeDatabase
import com.pocketvcr.feature.library.data.db.TapeEntity
import com.pocketvcr.feature.library.data.db.TapePartEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val Length = 2.minutes

private object FixedClock : Clock {
  override fun now(): Instant = Instant.fromEpochMilliseconds(1_700_000_000_000)
}

private class Forgetting : VideoAccess {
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

class RoomTapePartsTest {
  private val database =
    Room
      .inMemoryDatabaseBuilder<TapeDatabase>()
      .setDriver(BundledSQLiteDriver())
      .build()
  private val access = Forgetting()
  private val labels = FakeLabelPictures()
  private val pictures = FakePartPictures()
  private val identity = FakeVideoIdentity()
  private val copies = FakeTapeCopies(identity)
  private val repository =
    RoomTapeRepository(database.tapes(), access, labels, pictures, FixedClock, identity, copies)

  private fun stamped(video: VideoRef) = copies.store(video, VideoInfo(Length, IntSize(1920, 1080), frameRate = 30f))

  @AfterTest
  fun tearDown() = database.close()

  private fun file(name: String) = VideoRef.Kept("$name.mp4")

  private suspend fun tapeOfThree(): Tape {
    val tape = repository.addVideo(file("a"), Length, frame = PictureRatio(9, 16))
    repository.addParts(tape.id, listOf("b", "c").map { NewPart(file(it), Length, recordedAt = null) })
    return repository.tape(tape.id).first()!!
  }

  private suspend fun Tape.videos() =
    repository
      .tape(id)
      .first()!!
      .parts
      .map { (it.video as VideoRef.Kept).name }

  @Test
  fun add_aTapeOfOne_hasOneReadyWholePartAndTheFrameItWasGiven() =
    runTest {
      val tape = repository.addVideo(file("a"), Length, frame = PictureRatio(9, 16))

      val stored = repository.tape(tape.id).first()!!

      assertEquals(PictureRatio(9, 16), stored.frame)
      assertEquals(listOf(true), stored.parts.map { it.ready })
      assertFalse(stored.parts.single().trimmed)
      assertEquals(Length, stored.parts.single().sourceLength)
    }

  @Test
  fun displaySize_ofEveryPart_roundTrips() =
    runTest {
      val tape = repository.addVideo(file("a"), Length, frame = PictureRatio(9, 16), displaySize = IntSize(1080, 1920))
      repository.addParts(
        tape.id,
        listOf(NewPart(file("b"), Length, null, IntSize(640, 360)), NewPart(file("c"), Length, null)),
      )

      val parts = repository.tape(tape.id).first()!!.parts

      assertEquals(listOf(IntSize(1080, 1920), IntSize(640, 360), null), parts.map { it.displaySize })
    }

  @Test
  fun setDisplaySize_storesTheSizeOfAPartThatHasNone() =
    runTest {
      val tape = repository.addVideo(file("a"), Length)
      val part = tape.parts.single().id

      repository.setDisplaySize(part, IntSize(1280, 720))

      assertEquals(
        IntSize(1280, 720),
        repository
          .tape(tape.id)
          .first()!!
          .parts
          .single()
          .displaySize,
      )
    }

  @Test
  fun setDisplaySize_ofAPartThatHasOne_keepsTheStoredSize() =
    runTest {
      val tape = repository.addVideo(file("a"), Length, displaySize = IntSize(1080, 1920))

      repository.setDisplaySize(tape.parts.single().id, IntSize(1280, 720))

      assertEquals(
        IntSize(1080, 1920),
        repository
          .tape(tape.id)
          .first()!!
          .parts
          .single()
          .displaySize,
      )
    }

  @Test
  fun setDisplaySize_ofAPartNotOnTheShelf_changesNothing() =
    runTest {
      val tape = repository.addVideo(file("a"), Length)

      repository.setDisplaySize(PartId("missing"), IntSize(1280, 720))

      assertNull(
        repository
          .tape(tape.id)
          .first()!!
          .parts
          .single()
          .displaySize,
      )
    }

  @Test
  fun addParts_appendsInOrderNotReadyAndKeepsAccess() =
    runTest {
      val tape = tapeOfThree()

      assertEquals(listOf("a.mp4", "b.mp4", "c.mp4"), tape.videos())
      assertEquals(listOf(true, false, false), tape.parts.map { it.ready })
    }

  @Test
  fun setTrim_thenTape_roundTripsTheTrimAndTheOrderOfParts() =
    runTest {
      val tape = tapeOfThree()
      val middle = tape.parts[1].id

      repository.setTrim(tape.id, middle, 10.seconds, 70.seconds)

      val parts = repository.tape(tape.id).first()!!.parts
      assertEquals(listOf(null, 10.seconds, null), parts.map { it.from })
      assertEquals(listOf(null, 70.seconds, null), parts.map { it.to })
      assertEquals(50.seconds + 10.seconds, parts[1].length)
    }

  @Test
  fun setTrim_toNull_clearsTheTrim() =
    runTest {
      val tape = tapeOfThree()
      val part = tape.parts[0].id
      repository.setTrim(tape.id, part, 10.seconds, 70.seconds)

      repository.setTrim(tape.id, part, null, null)

      assertFalse(
        repository
          .tape(tape.id)
          .first()!!
          .parts[0]
          .trimmed,
      )
    }

  @Test
  fun setReady_marksOnlyThatPart() =
    runTest {
      val tape = tapeOfThree()

      repository.setReady(tape.id, tape.parts[1].id, true)

      assertEquals(
        listOf(true, true, false),
        repository
          .tape(tape.id)
          .first()!!
          .parts
          .map { it.ready },
      )
    }

  @Test
  fun remove_aTape_takesItsPartsWithIt() =
    runTest {
      val tape = tapeOfThree()

      repository.remove(tape.id)

      assertTrue(database.tapes().partsOf(tape.id.value).isEmpty())
    }

  @Test
  fun tapes_aTapeWithOneBadPartRow_dropsThatPartAndKeepsTheTape() =
    runTest {
      val tape = tapeOfThree()
      database.tapes().upsertParts(
        listOf(
          TapePartEntity(
            id = "bad",
            tapeId = tape.id.value,
            position = 1,
            video = "not json",
            sourceLengthMillis = 1000,
            ready = true,
          ),
        ),
      )

      val stored = repository.tape(tape.id).first()!!

      assertEquals(listOf("a.mp4", "b.mp4", "c.mp4"), tape.videos())
      assertEquals(tape.parts, stored.parts)
    }

  @Test
  fun tapes_aTapeWhoseEveryPartIsBad_isDropped() =
    runTest {
      val good = repository.addVideo(file("a"), Length)
      database.tapes().upsert(
        TapeEntity(id = "bad", name = null, frame = "4:3", addedAt = 0),
        listOf(TapePartEntity("bad-part", "bad", 0, "not json", 1000, ready = true)),
      )

      assertEquals(listOf(good.id), repository.tapes.first().map { it.id })
    }

  @Test
  fun tapes_aTapeWithNoParts_isDropped() =
    runTest {
      database.tapes().upsert(TapeEntity(id = "empty", name = null, frame = "4:3", addedAt = 0), emptyList())

      assertEquals(emptyList(), repository.tapes.first())
    }

  @Test
  fun tape_withAFrameThatCannotBeRead_hasTheDefaultFrame() =
    runTest {
      val tape = repository.addVideo(file("a"), Length)
      database.tapes().upsertTape(
        database
          .tapes()
          .observe(tape.id.value)
          .first()!!
          .tape
          .copy(frame = "wide"),
      )

      assertEquals(DefaultTapeFrame, repository.tape(tape.id).first()?.frame)
    }

  @Test
  fun removePart_takesThePartOffAndClosesTheGap() =
    runTest {
      val tape = tapeOfThree()

      val removed = repository.removePart(tape.id, tape.parts[1].id)

      assertEquals(1, removed?.position)
      assertEquals(listOf("a.mp4", "c.mp4"), tape.videos())
      assertEquals(listOf(0, 1), database.tapes().partsOf(tape.id.value).map { it.position })
    }

  @Test
  fun removePart_theLastPart_changesNothing() =
    runTest {
      val tape = repository.addVideo(file("a"), Length)

      assertNull(repository.removePart(tape.id, tape.parts.single().id))
      assertEquals(listOf("a.mp4"), tape.videos())
    }

  @Test
  fun removePart_aPartNotOnTheTape_changesNothing() =
    runTest {
      val tape = tapeOfThree()

      assertNull(repository.removePart(tape.id, PartId("nope")))
      assertEquals(
        3,
        repository
          .tape(tape.id)
          .first()!!
          .parts.size,
      )
    }

  @Test
  fun restorePart_putsThePartBackAtItsPositionWithItsTrim() =
    runTest {
      val tape = tapeOfThree()
      repository.setTrim(tape.id, tape.parts[1].id, 10.seconds, 70.seconds)
      val removed = repository.removePart(tape.id, tape.parts[1].id)!!

      repository.restorePart(removed)

      val parts = repository.tape(tape.id).first()!!.parts
      assertEquals(listOf("a.mp4", "b.mp4", "c.mp4"), parts.map { (it.video as VideoRef.Kept).name })
      assertEquals(tape.parts[1].id, parts[1].id)
      assertEquals(10.seconds, parts[1].from)
      assertEquals(70.seconds, parts[1].to)
      assertEquals(listOf(0, 1, 2), database.tapes().partsOf(tape.id.value).map { it.position })
    }

  @Test
  fun restorePart_twice_putsItBackOnce() =
    runTest {
      val tape = tapeOfThree()
      val removed = repository.removePart(tape.id, tape.parts[0].id)!!

      repository.restorePart(removed)
      repository.restorePart(removed)

      assertEquals(
        3,
        repository
          .tape(tape.id)
          .first()!!
          .parts.size,
      )
    }

  @Test
  fun discardPart_forgetsItsVideoAndItsPictureUnlessAnotherTapeHoldsIt() =
    runTest {
      val tape = tapeOfThree()
      val other = repository.addVideo(file("b"), Length)
      val removedB = repository.removePart(tape.id, tape.parts[1].id)!!
      val removedC = repository.removePart(tape.id, tape.parts[2].id)!!

      repository.discardPart(removedB)
      repository.discardPart(removedC)

      assertEquals(listOf<VideoRef>(file("c")), access.forgotten)
      assertEquals(listOf<VideoRef>(file("c")), copies.deleted)
      assertEquals(listOf(removedB.part.id, removedC.part.id), pictures.deleted)
      assertEquals(
        listOf(other.id, tape.id).toSet(),
        repository.tapes
          .first()
          .map { it.id }
          .toSet(),
      )
    }

  @Test
  fun moveParts_reordersAndReturnsTheOrderBefore() =
    runTest {
      val tape = tapeOfThree()
      val (a, b, c) = tape.parts.map { it.id }

      val before = repository.moveParts(tape.id, listOf(c, a, b))

      assertEquals(listOf(a, b, c), before)
      assertEquals(listOf("c.mp4", "a.mp4", "b.mp4"), tape.videos())
    }

  @Test
  fun moveParts_givenTheOrderBefore_undoesTheMove() =
    runTest {
      val tape = tapeOfThree()
      val (a, b, c) = tape.parts.map { it.id }
      val before = repository.moveParts(tape.id, listOf(c, b, a))

      repository.moveParts(tape.id, before)

      assertEquals(listOf("a.mp4", "b.mp4", "c.mp4"), tape.videos())
    }

  @Test
  fun moveParts_anOrderThatIsNotThePartsOfTheTape_changesNothing() =
    runTest {
      val tape = tapeOfThree()
      val (a, b, c) = tape.parts.map { it.id }

      val before = repository.moveParts(tape.id, listOf(a, b, PartId("nope")))
      repository.moveParts(tape.id, listOf(a, b))
      repository.moveParts(tape.id, listOf(a, a, b))

      assertEquals(listOf(a, b, c), before)
      assertEquals(listOf("a.mp4", "b.mp4", "c.mp4"), tape.videos())
    }

  @Test
  fun sweep_keepsEveryPartsVideoOfEveryTape() =
    runTest {
      val tape = tapeOfThree()
      val removed = repository.addVideo(file("z"), Length)
      repository.remove(removed.id)

      repository.sweep()

      assertEquals(listOf<VideoRef>(file("a"), file("b"), file("c")), access.spared)
      assertEquals(tape.parts.map { it.id }.toSet(), pictures.spared)
      assertEquals(setOf(tape.id), labels.spared)
      assertEquals(setOf("a", "b", "c").map { copies.keyOf(file(it)) }.toSet(), copies.spared)
    }

  @Test
  fun discard_ofATapeOfThreeKeptVideos_forgetsAllThree() =
    runTest {
      val tape = tapeOfThree()
      repository.remove(tape.id)

      repository.discard(tape)

      assertEquals(listOf<VideoRef>(file("a"), file("b"), file("c")), access.forgotten)
      assertEquals(listOf<VideoRef>(file("a"), file("b"), file("c")), copies.deleted)
      assertEquals(tape.parts.map { it.id }, pictures.deleted)
    }

  private fun plain(name: String) = VideoRef.File("$name.mp4")

  private suspend fun twoTapesHolding(name: String): Pair<Tape, Tape> {
    val one = repository.addVideo(plain(name), Length)
    val two = repository.addVideo(plain("other"), Length)
    repository.addParts(two.id, listOf(NewPart(plain(name), Length, null)))
    return repository.tape(one.id).first()!! to repository.tape(two.id).first()!!
  }

  @Test
  fun discard_ofATapeWhoseVideoAnotherTapeHolds_keepsTheVideosCopy() =
    runTest {
      val (one, two) = twoTapesHolding("shared")
      stamped(plain("shared"))
      repository.remove(one.id)

      repository.discard(one)

      assertTrue(copies.has(plain("shared")))
      assertEquals(emptyList(), copies.deleted)
      repository.remove(two.id)
      repository.discard(two)
      assertFalse(copies.has(plain("shared")))
    }

  @Test
  fun restore_ofATapeAfterItsSharedVideoWasDiscarded_keepsTheCopyForTheOtherTape() =
    runTest {
      val (one, two) = twoTapesHolding("shared")
      stamped(plain("shared"))
      repository.remove(one.id)
      repository.discard(one)

      repository.restore(one)
      repository.remove(two.id)
      repository.discard(two)

      assertTrue(copies.has(plain("shared")))
      repository.remove(one.id)
      repository.discard(one)
      assertFalse(copies.has(plain("shared")))
    }

  @Test
  fun discardPart_ofAVideoAnotherTapeHolds_keepsTheCopyUntilTheLastPartGoes() =
    runTest {
      val (one, two) = twoTapesHolding("shared")
      stamped(plain("shared"))
      val first = repository.removePart(two.id, two.parts[1].id)!!

      repository.discardPart(first)

      assertTrue(copies.has(plain("shared")))
      repository.remove(one.id)
      repository.discard(one)
      assertFalse(copies.has(plain("shared")))
    }

  @Test
  fun discardPart_ofTheLastPartHoldingAVideo_deletesItsCopy() =
    runTest {
      val tape = tapeOfThree()
      stamped(file("b"))
      val removed = repository.removePart(tape.id, tape.parts[1].id)!!

      repository.discardPart(removed)

      assertFalse(copies.has(file("b")))
    }

  @Test
  fun sweep_keepsTheCopyOfAVideoOnTwoTapesAndDeletesTheRest() =
    runTest {
      val (one, two) = twoTapesHolding("shared")
      stamped(plain("shared"))
      stamped(plain("gone"))
      repository.remove(one.id)

      repository.sweep()

      assertTrue(copies.has(plain("shared")))
      assertFalse(copies.has(plain("gone")))
      assertEquals(setOf(plain("shared"), plain("other")).map(copies::keyOf).toSet(), copies.spared)
      assertEquals(
        two.id,
        repository.tapes
          .first()
          .single()
          .id,
      )
    }

  @Test
  fun discard_ofATapeWhoseVideoAnotherTapeStillHolds_keepsThatOne() =
    runTest {
      val tape = tapeOfThree()
      val other = repository.addVideo(file("b"), Length)
      repository.addParts(other.id, listOf(NewPart(file("q"), Length, null)))
      repository.remove(tape.id)

      repository.discard(tape)

      assertEquals(listOf<VideoRef>(file("a"), file("c")), access.forgotten)
    }

  @Test
  fun restore_ofATapeOfThree_restoresAllThreeInOrderWithTheirTrims() =
    runTest {
      val tape = tapeOfThree()
      repository.setTrim(tape.id, tape.parts[2].id, 5.seconds, null)
      val trimmed = repository.tape(tape.id).first()!!
      repository.remove(tape.id)

      repository.restore(trimmed)

      assertEquals(listOf(trimmed), repository.tapes.first())
    }

  @Test
  fun add_ofAVideoThatIsOneOfSeveralOnATape_makesANewTape() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      repository.addParts(tape.id, listOf(NewPart(VideoRef.File("2"), Length, null)))

      val again = repository.addVideo(VideoRef.File("1"), Length)

      assertTrue(again.id != tape.id)
      assertEquals(2, repository.tapes.first().size)
    }

  @Test
  fun add_ofTheOnlyVideoOnATape_returnsThatTape() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)

      assertEquals(tape, repository.addVideo(VideoRef.File("1"), 5.minutes))
    }

  @Test
  fun database_openedAtALaterVersion_startsAgainInsteadOfFailing() =
    runTest {
      val file = File.createTempFile("tapes", ".db")
      val connection = BundledSQLiteDriver().open(file.absolutePath)
      try {
        connection.execSQL("CREATE TABLE tape (id TEXT NOT NULL, PRIMARY KEY(id))")
        connection.execSQL("INSERT INTO tape VALUES ('from-the-future')")
        connection.execSQL("PRAGMA user_version = 5")
      } finally {
        connection.close()
      }
      val reopened =
        Room
          .databaseBuilder<TapeDatabase>(name = file.absolutePath)
          .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
          .setDriver(BundledSQLiteDriver())
          .build()

      val tapes =
        RoomTapeRepository(
          reopened.tapes(),
          access,
          labels,
          pictures,
          FixedClock,
          FakeVideoIdentity(),
          copies,
        ).tapes.first()
      reopened.close()
      file.delete()

      assertEquals(emptyList(), tapes)
    }

  private suspend fun addBadPart(
    tape: Tape,
    position: Int,
  ) = database.tapes().upsertParts(
    listOf(TapePartEntity("bad-$position", tape.id.value, position, "not json", 1000, ready = true)),
  )

  @Test
  fun addParts_toATapeThatIsGone_storesNothingAndKeepsNothing() =
    runTest {
      val tape = repository.addVideo(file("a"), Length)
      repository.remove(tape.id)
      access.kept.clear()

      val parts = repository.addParts(tape.id, listOf(NewPart(file("b"), Length, null)))

      assertEquals(emptyList(), parts)
      assertEquals(emptyList(), access.kept)
      assertEquals(emptyList(), repository.tapes.first())
    }

  @Test
  fun addParts_toATape_keepsOnlyWhatWasStored() =
    runTest {
      val tape = repository.addVideo(file("a"), Length)
      access.kept.clear()

      repository.addParts(tape.id, listOf(NewPart(file("b"), Length, null), NewPart(file("c"), Length, null)))

      assertEquals(listOf<VideoRef>(file("b"), file("c")), access.kept)
      assertEquals(listOf(0, 1, 2), database.tapes().partsOf(tape.id.value).map { it.position })
    }

  @Test
  fun restorePart_afterTheTapeWasRemoved_isTapeGone() =
    runTest {
      val tape = tapeOfThree()
      val removed = repository.removePart(tape.id, tape.parts[1].id)!!
      repository.remove(tape.id)

      assertEquals(PartRestore.TapeGone, repository.restorePart(removed))
      assertEquals(emptyList(), repository.tapes.first())
    }

  @Test
  fun restorePart_afterTheTapeTookTheVideoAgain_isAlreadyOnTape() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("a.mp4"), Length)
      repository.addParts(tape.id, listOf(NewPart(VideoRef.File("b.mp4"), Length, null)))
      val both = repository.tape(tape.id).first()!!
      val removed = repository.removePart(tape.id, both.parts[1].id)!!
      repository.addParts(tape.id, listOf(NewPart(VideoRef.File("b.mp4"), Length, null)))

      assertEquals(PartRestore.AlreadyOnTape, repository.restorePart(removed))
      assertEquals(
        2,
        repository
          .tape(tape.id)
          .first()!!
          .parts.size,
      )
    }

  @Test
  fun restorePart_afterTheTapeFilledUp_isTapeFull() =
    runTest {
      val tape = repository.addVideo(file("0"), Length)
      repository.addParts(tape.id, (1 until TapeLimits.MostVideos).map { NewPart(file("$it"), Length, null) })
      val full = repository.tape(tape.id).first()!!
      val removed = repository.removePart(tape.id, full.parts[3].id)!!
      repository.addParts(tape.id, listOf(NewPart(file("extra"), Length, null)))

      assertEquals(PartRestore.TapeFull, repository.restorePart(removed))
      assertEquals(
        TapeLimits.MostVideos,
        repository
          .tape(tape.id)
          .first()!!
          .parts.size,
      )
    }

  @Test
  fun restorePart_whenThereIsRoom_isRestored() =
    runTest {
      val tape = tapeOfThree()
      val removed = repository.removePart(tape.id, tape.parts[1].id)!!

      assertEquals(PartRestore.Restored, repository.restorePart(removed))
    }

  @Test
  fun moveParts_withAnUnreadablePartRowPresent_stillMovesTheReadableOnes() =
    runTest {
      val tape = tapeOfThree()
      addBadPart(tape, 3)
      val (a, b, c) = tape.parts.map { it.id }

      val before = repository.moveParts(tape.id, listOf(c, b, a))

      assertEquals(listOf(a, b, c), before)
      assertEquals(listOf("c.mp4", "b.mp4", "a.mp4"), tape.videos())
      assertEquals(3, database.tapes().partsOf(tape.id.value).size)
    }

  @Test
  fun removePart_withAnUnreadablePartRowPresent_keepsTheLastReadablePart() =
    runTest {
      val tape = repository.addVideo(file("a"), Length)
      addBadPart(tape, 1)

      assertNull(repository.removePart(tape.id, tape.parts.single().id))
      assertEquals(listOf("a.mp4"), tape.videos())
    }

  @Test
  fun tapes_aTapeLeftWithOnlyUnreadableParts_isDeletedWithThem() =
    runTest {
      val tape = repository.addVideo(file("a"), Length)
      database.tapes().deletePart(
        tape.parts
          .single()
          .id.value,
      )
      addBadPart(tape, 0)

      assertEquals(emptyList(), repository.tapes.first())
      assertEquals(0, database.tapes().tapeCount(tape.id.value))
    }

  @Test
  fun setTrim_oneFrameOffTheGrid_isReadBackOnTheGrid() =
    runTest {
      val tape = tapeOfThree()
      val part = tape.parts[0].id

      repository.setTrim(tape.id, part, 10.seconds + 33.milliseconds, 70.seconds)

      assertEquals(
        10_033_333_333L.nanoseconds,
        repository
          .tape(tape.id)
          .first()!!
          .parts[0]
          .from,
      )
    }

  @Test
  fun setTrim_deletesThePartsStoredPicture() =
    runTest {
      val tape = tapeOfThree()

      repository.setTrim(tape.id, tape.parts[1].id, 10.seconds, null)

      assertEquals(listOf(tape.parts[1].id), pictures.deleted)
    }

  private fun fileVideo(name: String) = VideoRef.File("$name.mp4")

  @Test
  fun addParts_ofAVideoThatWasRestoredMeanwhile_storesItOnce() =
    runTest {
      val tape = repository.addVideo(fileVideo("a"), Length)
      repository.addParts(tape.id, listOf(NewPart(fileVideo("b"), Length, null)))
      val removed =
        repository.removePart(
          tape.id,
          repository
            .tape(tape.id)
            .first()!!
            .parts[1]
            .id,
        )!!
      repository.restorePart(removed)

      val stored = repository.addParts(tape.id, listOf(NewPart(fileVideo("b"), Length, null)))

      assertEquals(emptyList(), stored)
      assertEquals(
        2,
        repository
          .tape(tape.id)
          .first()!!
          .parts.size,
      )
    }

  @Test
  fun restorePart_afterAnAddThatTookTheVideo_isAlreadyOnTape() =
    runTest {
      val tape = repository.addVideo(fileVideo("a"), Length)
      repository.addParts(tape.id, listOf(NewPart(fileVideo("b"), Length, null)))
      val removed =
        repository.removePart(
          tape.id,
          repository
            .tape(tape.id)
            .first()!!
            .parts[1]
            .id,
        )!!
      val stored = repository.addParts(tape.id, listOf(NewPart(fileVideo("b"), Length, null)))

      assertEquals(1, stored.size)
      assertEquals(PartRestore.AlreadyOnTape, repository.restorePart(removed))
      assertEquals(
        2,
        repository
          .tape(tape.id)
          .first()!!
          .parts.size,
      )
    }

  @Test
  fun addParts_atTheCapMeanwhile_storesOnlyWhatStillFits() =
    runTest {
      val tape = repository.addVideo(fileVideo("0"), Length)
      repository.addParts(tape.id, (1 until TapeLimits.MostVideos - 1).map { NewPart(fileVideo("$it"), Length, null) })
      val removed =
        repository.removePart(
          tape.id,
          repository
            .tape(tape.id)
            .first()!!
            .parts[2]
            .id,
        )!!
      repository.restorePart(removed)

      val stored = repository.addParts(tape.id, listOf("x", "y", "z").map { NewPart(fileVideo(it), Length, null) })

      assertEquals(listOf(fileVideo("x")), stored.map { it.video })
      assertEquals(
        TapeLimits.MostVideos,
        repository
          .tape(tape.id)
          .first()!!
          .parts.size,
      )
    }

  @Test
  fun addParts_withTheSameVideoTwice_storesItOnce() =
    runTest {
      val tape = repository.addVideo(fileVideo("a"), Length)

      val stored = repository.addParts(tape.id, listOf("b", "b").map { NewPart(fileVideo(it), Length, null) })

      assertEquals(1, stored.size)
    }

  @Test
  fun restorePart_afterTheTapeShrank_goesToTheEndOfWhatIsThere() =
    runTest {
      val tape = tapeOfThree()
      val last = repository.removePart(tape.id, tape.parts[2].id)!!
      val middle = repository.removePart(tape.id, tape.parts[1].id)!!

      assertEquals(PartRestore.Restored, repository.restorePart(last))

      assertEquals(listOf("a.mp4", "c.mp4"), tape.videos())
      assertEquals(PartRestore.Restored, repository.restorePart(middle))
      assertEquals(listOf("a.mp4", "b.mp4", "c.mp4"), tape.videos())
    }

  @Test
  fun tapes_whenDeletingAnUnreadableRowFails_stillEmitsTheReadableParts() =
    runTest {
      val failing =
        object : TapeDao by database.tapes() {
          override suspend fun discardUnreadable(ids: List<String>) = throw IllegalStateException("disk")
        }
      val other =
        RoomTapeRepository(failing, access, labels, pictures, FixedClock, FakeVideoIdentity(), copies)
      val tape = tapeOfThree()
      addBadPart(tape, 3)

      val read = other.tape(tape.id).first()

      assertEquals(3, read?.parts?.size)
    }

  @Test
  fun restorePart_whenTheShelfHoldsTheMost_isShelfFullAndPutsNothingBack() =
    runTest {
      val tape = tapeOfThree()
      val removed = repository.removePart(tape.id, tape.parts[1].id)!!
      repository.addVideo(file("other"), Length)

      assertEquals(PartRestore.ShelfFull, repository.restorePart(removed, mostOnShelf = 3))
      assertEquals(
        2,
        repository
          .tape(tape.id)
          .first()!!
          .parts.size,
      )

      assertEquals(PartRestore.Restored, repository.restorePart(removed, mostOnShelf = 4))
    }
}
