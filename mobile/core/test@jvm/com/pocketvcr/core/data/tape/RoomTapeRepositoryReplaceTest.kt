package com.pocketvcr.core.data.tape

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartReplaceOutcome
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.ReplacedVideo
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.asLabelOrigin
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.testing.videoInfo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val Length = 2.minutes
private val FoundAt = Instant.parse("2026-06-01T10:00:00Z")

class RoomTapeRepositoryReplaceTest {
  private val rig = RoomTapeRig()
  private val repository = rig.repository
  private val copies = rig.copies
  private val access = rig.access

  private val gone = VideoRef.Uri("content://media/external/video/media/1")
  private val found = VideoRef.Uri("content://media/external/video/media/2")

  @AfterTest
  fun tearDown() = rig.close()

  private suspend fun tapeOf(vararg videos: VideoRef): Tape {
    val tape = repository.addVideo(videos.first(), Length, reuse = TapeReuse.Never)
    repository.addParts(tape.id, videos.drop(1).map { NewPart(it, Length, null) })
    return read(tape.id)
  }

  private suspend fun read(id: TapeId): Tape = repository.tape(id).first()!!

  private suspend fun replace(
    tape: Tape,
    part: TapePart,
    video: VideoRef = found,
    keepTrim: Boolean = true,
  ): PartReplaceOutcome =
    repository.replaceVideo(tape.id, part.id, video, Length + 1.seconds, IntSize(1080, 1920), FoundAt, keepTrim)

  @Test
  fun replaceVideo_storesTheNewVideoNotReadyAndKeepsTheRest() =
    runTest {
      val tape = tapeOf(gone)
      val part = tape.parts.single()
      repository.setTrim(tape.id, part.id, 5.seconds, 20.seconds)
      repository.setTurn(tape.id, part.id, PictureTurn(quarters = 2))
      repository.setCropAt(tape.id, part.id, 0.25f)

      val outcome = replace(tape, part)

      assertEquals(PartReplaceOutcome.Replaced, outcome)
      val stored = read(tape.id).parts.single()
      assertEquals(part.id, stored.id)
      assertEquals(found, stored.video)
      assertEquals(Length + 1.seconds, stored.sourceLength)
      assertEquals(IntSize(1080, 1920), stored.displaySize)
      assertEquals(FoundAt, stored.recordedAt)
      assertFalse(stored.ready)
      assertEquals(5.seconds, stored.from)
      assertEquals(20.seconds, stored.to)
      assertEquals(PictureTurn(quarters = 2), stored.turn)
      assertEquals(0.25f, stored.cropAt)
      assertTrue(part.id in rig.pictures.deleted)
    }

  @Test
  fun replaceVideo_notKeepingTheTrim_clearsIt() =
    runTest {
      val tape = tapeOf(gone)
      val part = tape.parts.single()
      repository.setTrim(tape.id, part.id, 5.seconds, 20.seconds)

      replace(tape, part, keepTrim = false)

      assertFalse(
        read(tape.id)
          .parts
          .single()
          .trimmed,
      )
    }

  @Test
  fun replaceVideo_keepsAccessToTheNewVideo() =
    runTest {
      val tape = tapeOf(gone)

      replace(tape, tape.parts.single())

      assertEquals(found, access.kept.last())
    }

  @Test
  fun replaceVideo_theOnlyCopyOfTheOldVideo_isDeleted() =
    runTest {
      val tape = tapeOf(gone, VideoRef.File("b.mp4"))
      copies.store(gone, videoInfo(Length))

      replace(tape, tape.parts.first())

      assertFalse(copies.has(gone))
      assertEquals(listOf<VideoRef>(gone), copies.deleted)
      assertEquals(listOf<VideoRef>(gone), access.forgotten)
    }

  @Test
  fun replaceVideo_aCopyAnotherTapeHolds_isKept() =
    runTest {
      val tape = tapeOf(gone, VideoRef.File("b.mp4"))
      tapeOf(gone, VideoRef.File("c.mp4"))
      copies.store(gone, videoInfo(Length))

      replace(tape, tape.parts.first())

      assertTrue(copies.has(gone))
      assertTrue(copies.deleted.isEmpty())
      assertTrue(access.forgotten.isEmpty())
    }

  @Test
  fun replaceVideo_aCopyATapeOnAnUndoOfferHolds_isKept() =
    runTest {
      val tape = tapeOf(gone, VideoRef.File("b.mp4"))
      val offered = tapeOf(gone, VideoRef.File("c.mp4"))
      repository.remove(offered.id, rig.onOffer::hold)
      copies.store(gone, videoInfo(Length))

      replace(tape, tape.parts.first())

      assertTrue(copies.has(gone))
      assertTrue(access.forgotten.isEmpty())
    }

  @Test
  fun replaceVideo_theFirstVideo_letsTheLabelBeTakenAgain() =
    runTest {
      val tape = tapeOf(gone, VideoRef.File("b.mp4"))
      repository.setLabelOrigin(tape.id, tape.parts.first().asLabelOrigin())

      replace(tape, tape.parts.first())

      assertNull(read(tape.id).labelOrigin)
      assertEquals(listOf(tape.id), rig.labels.setAside)
    }

  @Test
  fun replaceVideo_aLaterVideo_leavesTheLabel() =
    runTest {
      val tape = tapeOf(VideoRef.File("a.mp4"), gone)
      repository.setLabelOrigin(tape.id, tape.parts.first().asLabelOrigin())

      replace(tape, tape.parts[1])

      assertNotNull(read(tape.id).labelOrigin)
      assertTrue(rig.labels.setAside.isEmpty())
    }

  @Test
  fun replaceVideo_aVideoAnotherPartHolds_isAlreadyOnTapeAndChangesNothing() =
    runTest {
      val other = VideoRef.File("b.mp4")
      val tape = tapeOf(gone, other)

      val outcome = replace(tape, tape.parts.first(), video = other)

      assertEquals(PartReplaceOutcome.AlreadyOnTape, outcome)
      assertEquals(tape, read(tape.id))
    }

  @Test
  fun replaceVideo_aPartNotOnTheTape_isGone() =
    runTest {
      val tape = tapeOf(gone, VideoRef.File("b.mp4"))
      val part = tape.parts.first()
      repository.removePart(tape.id, part.id)

      assertEquals(PartReplaceOutcome.Gone, replace(tape, part))
    }

  private suspend fun replacedOnOffer(tape: Tape): ReplacedVideo {
    val part = tape.parts.first()
    repository
      .replaceVideo(tape.id, part.id, found, Length * 2, null, FoundAt, keepTrim = false, held = rig.onOffer::hold)
    return ReplacedVideo(tape.id, part, found, trimCleared = part.trimmed)
  }

  @Test
  fun putVideoBack_storesThePartAsItWasAndPutsTheLabelBack() =
    runTest {
      val made = tapeOf(gone)
      repository.setTrim(made.id, made.parts.single().id, 5.seconds, 20.seconds)
      val tape = read(made.id)
      val replaced = replacedOnOffer(tape)

      val outcome = repository.putVideoBack(replaced)

      assertEquals(PartReplaceOutcome.Replaced, outcome)
      assertEquals(tape.parts, read(tape.id).parts)
      assertEquals(listOf(tape.id), rig.labels.setAside)
      assertEquals(listOf(tape.id), rig.labels.putBack)
      assertEquals(listOf<VideoRef>(found), access.forgotten)
    }

  @Test
  fun putVideoBack_keepsATurnMadeSince() =
    runTest {
      val tape = tapeOf(gone)
      val replaced = replacedOnOffer(tape)
      repository.setTurn(tape.id, tape.parts.single().id, PictureTurn(quarters = 2))

      repository.putVideoBack(replaced)

      assertEquals(
        PictureTurn(quarters = 2),
        read(tape.id)
          .parts
          .single()
          .turn,
      )
    }

  @Test
  fun putVideoBack_whenThePartHoldsAnotherVideoByNow_isGone() =
    runTest {
      val tape = tapeOf(gone)
      val replaced = replacedOnOffer(tape)
      replace(tape, tape.parts.single(), VideoRef.File("other.mp4"))

      assertEquals(PartReplaceOutcome.Gone, repository.putVideoBack(replaced))
    }

  @Test
  fun discardReplaced_afterTheOffer_letsTheOldVideoAndLabelGo() =
    runTest {
      val tape = tapeOf(gone)
      val replaced = replacedOnOffer(tape)
      assertTrue(access.forgotten.isEmpty())
      rig.onOffer.release(listOf(gone))

      repository.discardReplaced(replaced)

      assertEquals(listOf<VideoRef>(gone), access.forgotten)
      assertEquals(listOf(tape.id), rig.labels.dropped)
    }
}
