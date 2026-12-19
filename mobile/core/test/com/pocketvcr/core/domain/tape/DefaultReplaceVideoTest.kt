package com.pocketvcr.core.domain.tape

import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.tape.add.NewPartReader
import com.pocketvcr.core.domain.tape.prepare.FakePrepareParts
import com.pocketvcr.core.domain.tape.sleeve.FakeTapeLabels
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.ReplaceVideoOutcome
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.metadata.FakeRecordedDateReader
import com.pocketvcr.core.platform.media.pictures.FakePartPictures
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.core.platform.video.FakeVideoIdentity
import com.pocketvcr.testing.playable
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class DefaultReplaceVideoTest {
  private val length = 2.minutes
  private val repository = FakeTapeRepository()
  private val prober = FakeVideoProber(playable(length))
  private val prepare = FakePrepareParts()
  private val labels = FakeTapeLabels()
  private val pictures = FakePartPictures()
  private val replace =
    DefaultReplaceVideo(
      repository,
      NewPartReader(prober, FakeRecordedDateReader(), FakeVideoDownloads()),
      FakeVideoIdentity(),
      prepare,
      labels,
      pictures,
    )

  private val gone = VideoRef.File("gone.mp4")
  private val found = VideoRef.File("found.mp4")

  private suspend fun tapeOf(vararg videos: VideoRef): Tape {
    val tape = repository.addVideo(videos.first(), length)
    repository.addParts(tape.id, videos.drop(1).map { NewPart(it, length, null) })
    return current(tape.id)
  }

  private fun current(id: TapeId): Tape = repository.current.single { it.id == id }

  private fun Tape.partOf(video: VideoRef): TapePart = parts.single { it.video == video }

  private suspend fun trimmed(tape: Tape) {
    val part = tape.parts.single()
    repository.setTrim(tape.id, part.id, 10.seconds, 50.seconds)
    repository.setTurn(tape.id, part.id, PictureTurn(quarters = 1))
  }

  private fun lengthFound(found: Duration) {
    prober.outcome = playable(found)
  }

  @Test
  fun replace_aLengthWithinASecond_keepsTheTrimAndTheTurn() =
    runTest {
      val tape = tapeOf(gone)
      trimmed(tape)
      lengthFound(length + 900.milliseconds)

      val outcome = replace(tape.id, tape.parts.single().id, found)

      assertEquals(ReplaceVideoOutcome.Replaced(trimCleared = false), outcome)
      val part = current(tape.id).parts.single()
      assertEquals(found, part.video)
      assertEquals(length + 900.milliseconds, part.sourceLength)
      assertEquals(10.seconds, part.from)
      assertEquals(50.seconds, part.to)
      assertEquals(PictureTurn(quarters = 1), part.turn)
    }

  @Test
  fun replace_anotherLength_clearsTheTrimAndSaysSo() =
    runTest {
      val tape = tapeOf(gone)
      trimmed(tape)
      lengthFound(length + 2.seconds)

      val outcome = replace(tape.id, tape.parts.single().id, found)

      assertEquals(ReplaceVideoOutcome.Replaced(trimCleared = true), outcome)
      val part = current(tape.id).parts.single()
      assertFalse(part.trimmed)
      assertEquals(PictureTurn(quarters = 1), part.turn)
    }

  @Test
  fun replace_anUntrimmedPartOfAnotherLength_hasNoTrimToClear() =
    runTest {
      val tape = tapeOf(gone)
      lengthFound(5.minutes)

      val outcome = replace(tape.id, tape.parts.single().id, found)

      assertEquals(ReplaceVideoOutcome.Replaced(trimCleared = false), outcome)
      assertEquals(5.minutes, current(tape.id).parts.single().sourceLength)
    }

  @Test
  fun replace_storesThePartNotReadyAndHandsItToTheQueue() =
    runTest {
      val tape = tapeOf(gone)
      val part = tape.parts.single().id

      replace(tape.id, part, found)

      assertFalse(current(tape.id).parts.single().ready)
      assertEquals(listOf(part), prepare.retried)
      assertEquals(listOf(part), pictures.made)
    }

  @Test
  fun replace_theFirstVideo_takesTheLabelAgain() =
    runTest {
      val tape = tapeOf(gone, VideoRef.File("b.mp4"))

      replace(tape.id, tape.partOf(gone).id, found)

      assertEquals(listOf(tape.id), labels.made)
    }

  @Test
  fun replace_aLaterVideo_leavesTheLabel() =
    runTest {
      val tape = tapeOf(VideoRef.File("a.mp4"), gone)

      replace(tape.id, tape.partOf(gone).id, found)

      assertTrue(labels.made.isEmpty())
      assertEquals(found, current(tape.id).parts[1].video)
    }

  @Test
  fun replace_aVideoAnotherPartHolds_isRefusedAndChangesNothing() =
    runTest {
      val other = VideoRef.File("b.mp4")
      val tape = tapeOf(gone, other)

      val outcome = replace(tape.id, tape.partOf(gone).id, other)

      assertEquals(ReplaceVideoOutcome.AlreadyOnTape, outcome)
      assertEquals(tape, current(tape.id))
      assertTrue(prober.probed.isEmpty())
    }

  @Test
  fun replace_aVideoThatCannotBeRead_isRefusedAndChangesNothing() =
    runTest {
      val tape = tapeOf(gone)
      prober.outcomes[found] = ProbeOutcome.Unplayable(MediaError.Unreadable)

      val outcome = replace(tape.id, tape.parts.single().id, found)

      assertEquals(ReplaceVideoOutcome.Unreadable, outcome)
      assertEquals(tape, current(tape.id))
      assertTrue(prepare.retried.isEmpty())
    }

  @Test
  fun replace_onATapeThatIsGone_isGone() =
    runTest {
      val tape = tapeOf(gone)
      repository.remove(tape.id)

      assertEquals(ReplaceVideoOutcome.Gone, replace(tape.id, tape.parts.single().id, found))
    }
}
