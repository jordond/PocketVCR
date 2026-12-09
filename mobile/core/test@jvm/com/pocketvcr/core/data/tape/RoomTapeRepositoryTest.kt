package com.pocketvcr.core.data.tape

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.data.tape.db.TapeEntity
import com.pocketvcr.core.data.tape.db.TapePartEntity
import com.pocketvcr.core.data.tape.db.TapeWithParts
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.CropCentre
import com.pocketvcr.core.model.tape.DefaultTapeFrame
import com.pocketvcr.core.model.tape.LabelOrigin
import com.pocketvcr.core.model.tape.MostZoom
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.NoZoom
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeRestoreOutcome
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.asLabelOrigin
import com.pocketvcr.core.model.tape.frameOf
import com.pocketvcr.core.model.tape.labelOutdated
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.core.model.tape.video.VideoRef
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
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val Start = Instant.fromEpochMilliseconds(1_700_000_000_000)
private val Length = 2.minutes

// Moves on a second each time it is read, so tapes added in a row have an order.
private class SteppingClock : Clock {
  private var reads = 0

  override fun now(): Instant = Start + (reads++).seconds
}

class RoomTapeRepositoryTest {
  private val rig = RoomTapeRig(clock = SteppingClock())
  private val database = rig.database
  private val access = rig.access
  private val labels = rig.labels
  private val partPictures = rig.pictures
  private val kept = access.kept
  private val copies = rig.copies
  private val repository = rig.repository

  @AfterTest
  fun tearDown() = rig.close()

  @Test
  fun tapes_onAnEmptyShelf_isEmpty() =
    runTest {
      assertEquals(emptyList(), repository.tapes.first())
    }

  @Test
  fun add_storesTheTapeUnnamedAndReturnsIt() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("/videos/holiday.mp4"), Length)

      assertNull(tape.name)
      assertEquals(Length, tape.parts.runtime())
      assertEquals(Start, tape.addedAt)
      assertEquals(listOf(tape), repository.tapes.first())
    }

  @Test
  fun add_asksToKeepAccessToTheVideo() =
    runTest {
      repository.addVideo(VideoRef.Uri("content://media/video/42"), Length)

      assertEquals(listOf<VideoRef>(VideoRef.Uri("content://media/video/42")), kept)
    }

  @Test
  fun add_keepsEitherKindOfVideoRef() =
    runTest {
      repository.addVideo(VideoRef.File("/videos/a.mp4"), Length)
      repository.addVideo(VideoRef.Uri("content://media/video/42"), Length)

      val videos = repository.tapes.first().map { it.parts.single().video }

      assertEquals(listOf(VideoRef.Uri("content://media/video/42"), VideoRef.File("/videos/a.mp4")), videos)
    }

  @Test
  fun tapes_areNewestFirst() =
    runTest {
      val first = repository.addVideo(VideoRef.File("1"), Length)
      val second = repository.addVideo(VideoRef.File("2"), Length)
      val third = repository.addVideo(VideoRef.File("3"), Length)

      assertEquals(listOf(third, second, first), repository.tapes.first())
    }

  @Test
  fun add_withALabel_storesItsNameAndSleeve() =
    runTest {
      val label = NewLabel(" Wedding ", Sleeve.InkSoft)

      val tape = repository.add(NewPart(VideoRef.File("1"), Length, null, null), label = label)

      assertEquals("Wedding", tape.name)
      assertEquals(Sleeve.InkSoft, tape.sleeve)
      assertEquals(listOf(tape), repository.tapes.first())
    }

  @Test
  fun add_withABlankName_leavesTheTapeDated() =
    runTest {
      val tape = repository.add(NewPart(VideoRef.File("1"), Length, null, null), label = NewLabel("  ", Sleeve.InkSoft))

      assertNull(tape.name)
      assertEquals(Sleeve.InkSoft, tape.sleeve)
    }

  @Test
  fun relabel_changesTheNameAndTheSleeveAndNothingElse() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)

      repository.relabel(tape.id, "Wedding", Sleeve.InkSoft, SleeveStyle.Plain, TapeCase.Sleeve, emptyList())

      assertEquals(listOf(tape.copy(name = "Wedding", sleeve = Sleeve.InkSoft)), repository.tapes.first())
    }

  @Test
  fun remove_takesOnlyThatTapeOffTheShelf() =
    runTest {
      val kept = repository.addVideo(VideoRef.File("1"), Length)
      val removed = repository.addVideo(VideoRef.File("2"), Length)

      repository.remove(removed.id)

      assertEquals(listOf(kept), repository.tapes.first())
    }

  @Test
  fun restore_afterRemove_putsTheTapeBackWhereItWas() =
    runTest {
      val older = repository.addVideo(VideoRef.File("1"), Length)
      val newer = repository.addVideo(VideoRef.File("2"), Length)
      repository.relabel(older.id, "Wedding", older.sleeve, SleeveStyle.Plain, TapeCase.Sleeve, emptyList())
      val named = older.copy(name = "Wedding")
      repository.remove(older.id)

      repository.restore(named)

      assertEquals(listOf(newer, named), repository.tapes.first())
    }

  @Test
  fun tapes_withATapeWhoseOnlyVideoCannotBeRead_leaveThatTapeOut() =
    runTest {
      val good = repository.addVideo(VideoRef.File("1"), Length)
      store("bad", video = "not json")

      assertEquals(listOf(good), repository.tapes.first())
    }

  @Test
  fun add_ofTheSameVideo_returnsTheTapeAlreadyOnTheShelf() =
    runTest {
      val first = repository.addVideo(VideoRef.Uri("content://media/video/42"), Length)

      val again = repository.addVideo(VideoRef.Uri("content://media/video/42"), 5.minutes)

      assertEquals(first, again)
      assertEquals(listOf(first), repository.tapes.first())
      assertEquals(1, kept.size)
    }

  @Test
  fun add_ofAKeptVideo_neverMatches() =
    runTest {
      val first = repository.addVideo(VideoRef.Kept("a.mp4"), Length)
      val second = repository.addVideo(VideoRef.Kept("a.mp4"), Length)

      assertNotEquals(first.id, second.id)
      assertEquals(2, repository.tapes.first().size)
    }

  @Test
  fun setLook_thenTape_roundTripsTheLook() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      val look =
        VhsLook(wear = 0.8f, tapeSpeed = TapeSpeed.EP, tracking = -0.5f, shape = PictureShape.FourByThree, seed = 7)
      assertNull(repository.tape(tape.id).first()?.look)

      repository.setLook(tape.id, look)

      assertEquals(look, repository.tape(tape.id).first()?.look)
    }

  @Test
  fun tape_withALookThatCannotBeRead_hasNoLook() =
    runTest {
      store("bad-json", look = "not json")
      store("bad-range", look = """{"wear":2.0}""")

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
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      assertNull(tape.lastPlayedAt)

      repository.markPlayed(tape.id)

      val played = repository.tape(tape.id).first()!!
      assertEquals(Start + 1.seconds, played.lastPlayedAt)
    }

  @Test
  fun relabel_withNullName_putsTheTapeBackToItsDate() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      repository.relabel(tape.id, "Wedding", tape.sleeve, SleeveStyle.Plain, TapeCase.Sleeve, emptyList())

      repository.relabel(tape.id, null, tape.sleeve, SleeveStyle.Plain, TapeCase.Sleeve, emptyList())

      assertNull(repository.tape(tape.id).first()!!.name)
    }

  @Test
  fun restore_ofATapeOfOneWhoseVideoIsOnAnotherTapeOfOne_putsItBackWithItsName() =
    runTest {
      val kept = repository.addVideo(VideoRef.File("1"), Length)
      val removed = repository.addVideo(VideoRef.File("1"), Length, reuse = TapeReuse.Never)
      repository.relabel(removed.id, "Other", removed.sleeve, SleeveStyle.Plain, TapeCase.Sleeve, emptyList())
      val named = removed.copy(name = "Other")
      repository.remove(removed.id)

      assertEquals(TapeRestoreOutcome.Restored, repository.restore(named))

      assertEquals(listOf(named, kept), repository.tapes.first())
    }

  @Test
  fun restore_whenTheShelfWouldHoldMoreThanTheMost_isShelfFullAndPutsNothingBack() =
    runTest {
      val removed = repository.addVideo(VideoRef.File("1"), Length)
      repository.remove(removed.id)
      repository.addVideo(VideoRef.File("2"), Length)
      repository.addVideo(VideoRef.File("3"), Length)

      assertEquals(TapeRestoreOutcome.ShelfFull, repository.restore(removed, mostOnShelf = 2))
      assertEquals(2, repository.tapes.first().size)

      assertEquals(TapeRestoreOutcome.Restored, repository.restore(removed, mostOnShelf = 3))
      assertEquals(3, repository.tapes.first().size)
    }

  @Test
  fun restore_withNoLimit_isNeverRefused() =
    runTest {
      val removed = repository.addVideo(VideoRef.File("1"), Length)
      repository.remove(removed.id)
      repeat(8) { repository.addVideo(VideoRef.File("more-$it"), Length) }

      assertEquals(TapeRestoreOutcome.Restored, repository.restore(removed))
    }

  @Test
  fun add_withNoFrame_isProvisionalUntilItsFirstVideoIsSized() =
    runTest {
      val tape = repository.add(NewPart(VideoRef.File("1"), Length, recordedAt = null))
      assertTrue(tape.frameProvisional)
      assertEquals(DefaultTapeFrame, tape.frame)

      repository.setDisplaySize(tape.parts.single().id, IntSize(1080, 1920))

      val settled = repository.tape(tape.id).first()!!
      assertEquals(PictureRatio(1080, 1920), settled.frame)
      assertFalse(settled.frameProvisional)
    }

  @Test
  fun setDisplaySize_ofAVideoThatIsNotFirst_leavesAProvisionalFrame() =
    runTest {
      val tape = repository.add(NewPart(VideoRef.File("1"), Length, recordedAt = null))
      val second = repository.addParts(tape.id, listOf(NewPart(VideoRef.File("2"), Length, null))).single()

      repository.setDisplaySize(second.id, IntSize(1080, 1920))

      val read = repository.tape(tape.id).first()!!
      assertEquals(DefaultTapeFrame, read.frame)
      assertTrue(read.frameProvisional)
    }

  @Test
  fun setDisplaySize_ofAnotherVideoWhenTheFirstHasASizeAlready_settlesTheProvisionalFrameFromTheFirst() =
    runTest {
      val tape =
        repository.add(
          NewPart(VideoRef.File("1"), Length, recordedAt = null, displaySize = IntSize(1080, 1920)),
        )
      val second = repository.addParts(tape.id, listOf(NewPart(VideoRef.File("2"), Length, null))).single()
      assertTrue(repository.tape(tape.id).first()!!.frameProvisional)

      repository.setDisplaySize(second.id, IntSize(640, 480))

      val settled = repository.tape(tape.id).first()!!
      assertEquals(PictureRatio(1080, 1920), settled.frame)
      assertFalse(settled.frameProvisional)
      assertEquals(IntSize(640, 480), settled.parts[1].displaySize)
    }

  @Test
  fun setSourceLength_storesWhatTheVideoMeasuredAndLeavesItsTrim() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      val part = tape.parts.single().id
      repository.setTrim(tape.id, part, from = 1.seconds, to = 3.seconds)

      repository.setSourceLength(part, Length - 1.seconds)

      val stored =
        repository
          .tape(tape.id)
          .first()!!
          .parts
          .single()
      assertEquals(Length - 1.seconds, stored.sourceLength)
      assertEquals(1.seconds, stored.from)
      assertEquals(3.seconds, stored.to)
    }

  @Test
  fun remove_saysTheTapeAndHowManyVideosTheShelfHeldWithIt() =
    runTest {
      val kept = repository.addVideo(VideoRef.File("1"), Length)
      repository.addParts(kept.id, listOf(NewPart(VideoRef.File("2"), Length, null)))
      val going = repository.addVideo(VideoRef.File("3"), Length)

      val removed = repository.remove(going.id)

      assertEquals(going.id, removed?.tape?.id)
      assertEquals(3, removed?.videosOnShelf)
      assertNull(repository.remove(going.id))
      assertEquals(listOf(kept.id), repository.tapes.first().map { it.id })
    }

  @Test
  fun setDisplaySize_onATapeWhoseFrameWasKnown_leavesTheFrame() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length, frame = PictureRatio(4, 3))

      repository.setDisplaySize(tape.parts.single().id, IntSize(1080, 1920))

      assertEquals(PictureRatio(4, 3), repository.tape(tape.id).first()!!.frame)
    }

  @Test
  fun settleFromFirstVideo_takesTheDateAndTheFrameOfTheVideoThatIsFirstNow() =
    runTest {
      val firstDay = Instant.fromEpochMilliseconds(1_600_000_000_000)
      val secondDay = Instant.fromEpochMilliseconds(1_650_000_000_000)
      val tape = repository.addVideo(VideoRef.File("1"), Length, firstDay, PictureRatio(16, 9))
      repository.addParts(tape.id, listOf(NewPart(VideoRef.File("2"), Length, secondDay, IntSize(1080, 1920))))
      repository.removePart(tape.id, tape.parts.single().id)

      repository.settleFromFirstVideo(tape.id)

      val settled = repository.tape(tape.id).first()!!
      assertEquals(secondDay, settled.recordedAt)
      assertEquals(PictureRatio(1080, 1920), settled.frame)
      assertFalse(settled.frameProvisional)
    }

  @Test
  fun settleFromFirstVideo_whoseShapeIsNotKnown_leavesTheFrameProvisional() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length, frame = PictureRatio(4, 3))
      repository.addParts(tape.id, listOf(NewPart(VideoRef.File("2"), Length, null)))
      repository.removePart(tape.id, tape.parts.single().id)

      repository.settleFromFirstVideo(tape.id)

      val settled = repository.tape(tape.id).first()!!
      assertEquals(DefaultTapeFrame, settled.frame)
      assertTrue(settled.frameProvisional)
      assertNull(settled.recordedAt)
    }

  @Test
  fun add_withRecordedAt_storesIt() =
    runTest {
      val recorded = Instant.fromEpochMilliseconds(1_600_000_000_000)

      val tape = repository.addVideo(VideoRef.File("1"), Length, recorded)

      assertEquals(recorded, repository.tape(tape.id).first()?.recordedAt)
      assertNull(repository.addVideo(VideoRef.File("2"), Length).recordedAt)
    }

  @Test
  fun add_severalTapes_givesNeighboursDifferentSleevesInRotation() =
    runTest {
      val sleeves = List(Sleeve.entries.size + 1) { repository.addVideo(VideoRef.File("$it"), Length).sleeve }

      assertEquals(Sleeve.entries + Sleeve.entries.first(), sleeves)
    }

  @Test
  fun setRecordedAt_storesItForThatTapeAndItsVideoOnly() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      val other = repository.addVideo(VideoRef.File("2"), Length)
      val recorded = Instant.fromEpochMilliseconds(1_600_000_000_000)

      repository.setRecordedAt(tape.id, tape.parts.single().id, recorded)

      val stored = repository.tape(tape.id).first()
      assertEquals(recorded, stored?.recordedAt)
      assertEquals(recorded, stored?.parts?.single()?.recordedAt)
      val untouched = repository.tape(other.id).first()
      assertNull(untouched?.recordedAt)
      assertNull(untouched?.parts?.single()?.recordedAt)
    }

  @Test
  fun setRecordedAt_onAVideoThatHasADate_keepsTheVideosOwnAndStoresTheTapes() =
    runTest {
      val recorded = Instant.fromEpochMilliseconds(1_600_000_000_000)
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      repository.addParts(tape.id, listOf(NewPart(VideoRef.File("2"), Length, recordedAt = recorded)))
      val dated = repository.tape(tape.id).first()!!.parts[1]

      repository.setRecordedAt(tape.id, dated.id, recorded + 1.seconds)

      val stored = repository.tape(tape.id).first()
      assertEquals(recorded + 1.seconds, stored?.recordedAt)
      assertEquals(recorded, stored?.parts?.get(1)?.recordedAt)
    }

  @Test
  fun relabel_changesThatTapesSleeveOnly() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      val other = repository.addVideo(VideoRef.File("2"), Length)

      repository.relabel(tape.id, tape.name, Sleeve.InkSoft, SleeveStyle.Plain, TapeCase.Sleeve, emptyList())

      assertEquals(Sleeve.InkSoft, repository.tape(tape.id).first()?.sleeve)
      assertEquals(other.sleeve, repository.tape(other.id).first()?.sleeve)
    }

  @Test
  fun toTape_withoutAStoredSleeve_givesTheSameSleeveEveryTime() {
    val row = entity("some-tape", look = null)

    assertEquals(row.toTape()?.sleeve, row.copy().toTape()?.sleeve)
    assertEquals(row.toTape()?.sleeve, row.copy(tape = row.tape.copy(sleeve = "Nonsense")).toTape()?.sleeve)
  }

  @Test
  fun toEntity_thenToTape_keepsSleeveAndRecordedAt() {
    val tape = newTape(NewPart(VideoRef.File("1"), Length, Start), DefaultTapeFrame, SteppingClock(), Sleeve.Yellow)

    val back = TapeWithParts(tape.toEntity(), tape.toPartEntities()).toTape()

    assertEquals(Sleeve.Yellow, back?.sleeve)
    assertEquals(Start, back?.recordedAt)
  }

  @Test
  fun setLabelOrigin_storesWhatThePictureWasTakenFromAndNothingElse() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      val origin = LabelOrigin(tape.parts.first().id, 1500.milliseconds)

      repository.setLabelOrigin(tape.id, origin)

      assertEquals(listOf(tape.copy(labelOrigin = origin)), repository.tapes.first())
    }

  @Test
  fun toEntity_thenToTape_keepsTheLabelOrigin() {
    val tape =
      newTape(NewPart(VideoRef.File("1"), Length, Start), DefaultTapeFrame, SteppingClock(), Sleeve.Yellow)
        .let { it.copy(labelOrigin = LabelOrigin(it.parts.first().id, 250.milliseconds)) }

    val back = TapeWithParts(tape.toEntity(), tape.toPartEntities()).toTape()

    assertEquals(tape.labelOrigin, back?.labelOrigin)
  }

  @Test
  fun toTape_rowWithALabelPartAndNoLabelStart_hasNoLabelOrigin() {
    val tape = newTape(NewPart(VideoRef.File("1"), Length, Start), DefaultTapeFrame, SteppingClock(), Sleeve.Yellow)
    val row = tape.toEntity().copy(labelPart = "part", labelFromMs = null)

    val back = TapeWithParts(row, tape.toPartEntities()).toTape()

    assertNull(back?.labelOrigin)
  }

  @Test
  fun relabel_withAStyleAndStickers_storesThem() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      val stickers = listOf(LabelSticker.JustMarried, LabelSticker.FirstDance)

      repository.relabel(tape.id, "Wedding", tape.sleeve, SleeveStyle.Wedding, TapeCase.Sleeve, stickers)

      assertEquals(
        listOf(tape.copy(name = "Wedding", sleeveStyle = SleeveStyle.Wedding, stickers = stickers)),
        repository.tapes.first(),
      )
    }

  @Test
  fun toTape_withAStyleOrAStickerThatIsNoLongerOne_fallsBackAndKeepsTheRest() {
    val base = entity("some-tape", look = null)
    val row = base.copy(tape = base.tape.copy(sleeveStyle = "Western", stickers = "Scary,Yeehaw,Boom,Uncut"))

    val tape = row.toTape()

    assertEquals(SleeveStyle.Plain, tape?.sleeveStyle)
    assertEquals(listOf(LabelSticker.Scary, LabelSticker.Boom), tape?.stickers)
  }

  @Test
  fun relabel_inTheClamshell_storesTheCaseAndKeepsTheStyle() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)

      repository.relabel(tape.id, null, tape.sleeve, SleeveStyle.Horror, TapeCase.Clamshell, emptyList())

      val back = repository.tapes.first().single()
      assertEquals(TapeCase.Clamshell, back.case)
      assertEquals(SleeveStyle.Horror, back.sleeveStyle)
    }

  @Test
  fun toTape_withNoCaseOrOneThatIsNoLongerOne_isInTheSleeve() {
    val base = entity("some-tape", look = null)

    assertEquals(TapeCase.Sleeve, base.toTape()?.case)
    assertEquals(TapeCase.Sleeve, base.copy(tape = base.tape.copy(tapeCase = "Jewel")).toTape()?.case)
  }

  @Test
  fun toEntity_aTapeInTheClamshell_comesBackInIt() {
    val tape =
      newTape(NewPart(VideoRef.File("1"), Length, Start), DefaultTapeFrame, SteppingClock(), Sleeve.Yellow)
        .copy(case = TapeCase.Clamshell)

    val back = TapeWithParts(tape.toEntity(), tape.toPartEntities()).toTape()

    assertEquals(TapeCase.Clamshell, back?.case)
  }

  private fun entity(
    id: String,
    look: String?,
    video: String = """{"type":"com.pocketvcr.core.domain.tape.VideoRef.File","path":"$id"}""",
  ) = TapeWithParts(
    tape = TapeEntity(id = id, name = null, frame = "4:3", addedAt = 0, look = look),
    parts =
      listOf(
        TapePartEntity(id = "$id-part", tapeId = id, position = 0, video = video, sourceLengthMillis = 0, ready = true),
      ),
  )

  private suspend fun store(
    id: String,
    look: String? = null,
    video: String = """{"type":"com.pocketvcr.core.domain.tape.VideoRef.File","path":"$id"}""",
  ) {
    val row = entity(id, look, video)
    database.tapes().upsert(row.tape, row.parts)
  }

  @Test
  fun remove_ofATapeWithNoVideoThatCanBeRead_deletesWhatWasKeptForItAndOffersNothing() =
    runTest {
      val good = repository.addVideo(VideoRef.File("1"), Length)
      store("bad", video = "not json")

      val removed = repository.remove(TapeId("bad"))

      assertNull(removed)
      assertEquals(listOf(TapeId("bad")), labels.deleted)
      assertNull(database.tapes().observe("bad").first())
      assertEquals(listOf(good), repository.tapes.first())
    }

  @Test
  fun discard_forgetsTheTapesVideo() =
    runTest {
      val tape = repository.addVideo(VideoRef.Kept("a.mp4"), Length)
      repository.remove(tape.id)

      repository.discard(tape)

      assertEquals(listOf<VideoRef>(VideoRef.Kept("a.mp4")), access.forgotten)
      assertEquals(listOf(tape.id), labels.deleted)
    }

  @Test
  fun discard_deletesTheTapesCopy() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      repository.remove(tape.id)

      repository.discard(tape)

      assertEquals(listOf<VideoRef>(VideoRef.File("1")), copies.deleted)
    }

  @Test
  fun discard_ofATapeWhoseVideoIsBackOnTheShelf_keepsTheVideo() =
    runTest {
      val removed = repository.addVideo(VideoRef.File("1"), Length)
      repository.remove(removed.id)
      repository.addVideo(VideoRef.File("1"), Length)

      repository.discard(removed)

      assertEquals(emptyList(), access.forgotten)
      assertEquals(listOf(removed.id), labels.deleted)
    }

  @Test
  fun clear_tapesWithLabels_removesRowsAndLabels() =
    runTest {
      repository.addVideo(VideoRef.Kept("a.mp4"), Length)
      repository.addVideo(VideoRef.Kept("b.mp4"), Length)

      repository.clear()

      assertEquals(emptyList(), repository.tapes.first())
      assertEquals(emptyList<VideoRef>(), access.spared)
      assertEquals(emptySet(), labels.spared)
    }

  @Test
  fun sweep_sparesTheVideosOfTheTapesOnTheShelf() =
    runTest {
      val kept = repository.addVideo(VideoRef.Kept("a.mp4"), Length)
      val removed = repository.addVideo(VideoRef.Kept("b.mp4"), Length)
      repository.remove(removed.id)

      repository.sweep()

      assertEquals(listOf<VideoRef>(VideoRef.Kept("a.mp4")), access.spared)
      assertEquals(setOf(kept.id), labels.spared)
      assertEquals(setOf(copies.keyOf(VideoRef.Kept("a.mp4"))), copies.spared)
    }

  private suspend fun turnedTape(sizes: List<IntSize>): Tape {
    val tape = repository.addVideo(VideoRef.File("0"), Length, frame = frameOf(sizes.first())!!, displaySize = sizes[0])
    val rest = sizes.drop(1).mapIndexed { index, size -> NewPart(VideoRef.File("${index + 1}"), Length, null, size) }
    if (rest.isNotEmpty()) repository.addParts(tape.id, rest)
    return repository.tape(tape.id).first()!!
  }

  @Test
  fun setTurn_storesTheTurnAndTheMirror() =
    runTest {
      val tape = turnedTape(listOf(IntSize(1920, 1080), IntSize(1920, 1080)))
      val turn = PictureTurn(quarters = 3, mirrored = true)

      repository.setTurn(tape.id, tape.parts[1].id, turn)

      val read = repository.tape(tape.id).first()!!
      assertEquals(listOf(PictureTurn.None, turn), read.parts.map { it.turn })
      assertEquals(IntSize(1080, 1920), read.parts[1].pictureSize)
      assertEquals(PictureRatio(1920, 1080), read.frame)
    }

  @Test
  fun setTurn_theFirstVideoOntoItsSideAndBack_turnsTheTapesFrameWithIt() =
    runTest {
      val tape = turnedTape(listOf(IntSize(1920, 1080), IntSize(1920, 1080)))
      val first = tape.parts.first().id

      repository.setTurn(tape.id, first, PictureTurn(quarters = 1))
      assertEquals(PictureRatio(1080, 1920), repository.tape(tape.id).first()!!.frame)

      repository.setTurn(tape.id, first, PictureTurn(quarters = 2))
      assertEquals(PictureRatio(1920, 1080), repository.tape(tape.id).first()!!.frame)
    }

  @Test
  fun setTurn_theFirstVideoOfATapeInAnotherFrame_leavesTheFrame() =
    runTest {
      val made = turnedTape(listOf(IntSize(1920, 1080), IntSize(640, 480)))
      repository.moveParts(made.id, made.parts.reversed().map { it.id })
      val tape = repository.tape(made.id).first()!!

      repository.setTurn(tape.id, tape.parts.first().id, PictureTurn(quarters = 1))

      assertEquals(PictureRatio(1920, 1080), repository.tape(tape.id).first()!!.frame)
    }

  @Test
  fun setTurn_deletesThePartsOldPicture() =
    runTest {
      val tape = turnedTape(listOf(IntSize(1920, 1080)))
      val part = tape.parts.single().id

      repository.setTurn(tape.id, part, PictureTurn(mirrored = true))

      assertTrue(part in partPictures.deleted)
    }

  @Test
  fun setLabelOrigin_storesTheTurnThePictureWasMadeAt() =
    runTest {
      val tape = turnedTape(listOf(IntSize(1920, 1080)))
      val turn = PictureTurn(quarters = 1, mirrored = true)
      repository.setTurn(tape.id, tape.parts.single().id, turn)
      val turned = repository.tape(tape.id).first()!!

      repository.setLabelOrigin(tape.id, turned.parts.single().asLabelOrigin())

      val read = repository.tape(tape.id).first()!!
      assertEquals(turn, read.labelOrigin?.turn)
      assertFalse(read.labelOutdated)
    }

  @Test
  fun setZoom_storesTheZoomAndWhereTheCutIsTakenFromBothWays() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      val part = tape.parts.single()
      assertEquals(NoZoom, part.zoom)
      assertEquals(CropCentre, part.cropAcross)

      repository.setZoom(tape.id, part.id, zoom = 9f, at = 0.25f, across = 0.75f)

      val stored =
        repository
          .tape(tape.id)
          .first()!!
          .parts
          .single()
      assertEquals(MostZoom, stored.zoom)
      assertEquals(0.25f, stored.cropAt)
      assertEquals(0.75f, stored.cropAcross)
    }

  @Test
  fun setCropAt_storesWhereTheVideosCropIsCutFrom() =
    runTest {
      val tape = repository.addVideo(VideoRef.File("1"), Length)
      val part = tape.parts.single().id
      assertEquals(CropCentre, tape.parts.single().cropAt)

      repository.setCropAt(tape.id, part, 0.25f)

      val stored =
        repository
          .tape(tape.id)
          .first()!!
          .parts
          .single()
      assertEquals(0.25f, stored.cropAt)
    }
}
