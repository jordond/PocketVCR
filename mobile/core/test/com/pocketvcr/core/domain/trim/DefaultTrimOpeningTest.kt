package com.pocketvcr.core.domain.trim

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.domain.tape.prepare.FakePrepareParts
import com.pocketvcr.core.domain.tape.prepare.GatedPrepareVideo
import com.pocketvcr.core.domain.tape.prepare.queueOf
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.prepare.CopyOutcome
import com.pocketvcr.core.model.tape.prepare.HeldCopy
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.trim.PartNumbering
import com.pocketvcr.core.model.trim.TrimOpeningOutcome
import com.pocketvcr.core.model.trim.TrimStep
import com.pocketvcr.core.model.trim.TrimStop
import com.pocketvcr.core.platform.background.FakeBackgroundCovers
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.media.copies.held
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.testing.videoInfo
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val First = VideoRef.File("video-0.mp4")
private val Second = VideoRef.File("video-1.mp4")

internal class DefaultTrimOpeningTest {
  private val repository = FakeTapeRepository()
  private val copies = FakeTapeCopies()
  private val info = videoInfo(4.minutes)
  private val prober = FakeVideoProber(ProbeOutcome.Playable(info))
  private val prepare = FakePrepareParts()
  private val access = FakeVideoAccess()
  private val opening = DefaultTrimOpening(repository, prepare, prober, DefaultTapeAvailability(access, copies))

  @Test
  fun open_tapeIsNotOnTheShelf_isNotOnTape() =
    runTest {
      val made = tape(First, length = 4.minutes)

      assertEquals(TrimOpeningOutcome.NotOnTape, opening.open(made.id, made.parts.single().id) {})
    }

  @Test
  fun open_partIsNotOnTheTape_isNotOnTape() =
    runTest {
      val made = tape(First, length = 4.minutes)
      repository.restore(made)

      assertEquals(TrimOpeningOutcome.NotOnTape, opening.open(made.id, PartId("nothing")) {})
    }

  @Test
  fun open_videoIsGone_stopsAsGoneAndNumbersItAmongAll() =
    runTest {
      val made = tape(First, Second, length = 4.minutes)
      repository.restore(made)
      access.gone = setOf(Second)
      val steps = mutableListOf<TrimStep>()

      val opened = opening.open(made.id, made.parts[1].id) { steps += it }

      assertEquals(TrimOpeningOutcome.Stopped(TrimStop.Gone), opened)
      assertEquals(listOf<TrimStep>(TrimStep.Numbered(PartNumbering(2, 2, 4.minutes))), steps)
    }

  @Test
  fun open_videoIsGoneWithItsCopyHeld_loadsTheCopyAndMakesNothing() =
    runTest {
      val made = tape(First, Second, length = 4.minutes)
      repository.restore(made)
      access.gone = setOf(Second)
      copies.store(Second, info)
      prober.outcomes[Second] = ProbeOutcome.Unplayable(MediaError.Unreadable)
      val downloads = FakeVideoDownloads()
      prepare.holding = { part -> copies.held(part, prober, downloads) }

      val opened = assertIs<TrimOpeningOutcome.Loaded>(opening.open(made.id, made.parts[1].id) {})

      assertEquals(copies.copyOf(Second), opened.copy)
      assertEquals(4.minutes, opened.length)
      assertTrue(prepare.copied.isEmpty())
    }

  @Test
  fun open_videoIsNotReady_stopsAsNotReady() =
    runTest {
      val made = tape(First, length = 4.minutes)
      repository.restore(made.copy(parts = made.parts.map { it.copy(ready = false) }))

      assertEquals(TrimOpeningOutcome.Stopped(TrimStop.NotReady), opening.open(made.id, made.parts.single().id) {})
    }

  @Test
  fun open_videoUnderTheShortestPart_stopsAsTooShort() =
    runTest {
      val made = tape(First, length = 1.seconds)
      repository.restore(made)
      prober.outcome = ProbeOutcome.Playable(info.copy(duration = 1.seconds))

      assertEquals(
        TrimOpeningOutcome.Stopped(TrimStop.TooShort(1.seconds)),
        opening.open(made.id, made.parts.single().id) {},
      )
    }

  @Test
  fun open_videoDoesNotPlay_stopsAsFailed() =
    runTest {
      val made = tape(First, length = 4.minutes)
      repository.restore(made)
      prober.outcome = ProbeOutcome.Unplayable(MediaError.Unreadable)

      assertEquals(
        TrimOpeningOutcome.Stopped(
          TrimStop.Failed(MediaError.Unreadable),
        ),
        opening.open(made.id, made.parts.single().id) {
        },
      )
    }

  @Test
  fun open_copyIsHeld_takesItsMeasureWithoutProbingOrMaking() =
    runTest {
      val made = tape(First, length = 4.minutes)
      repository.restore(made)
      val held = HeldCopy(VideoRef.File("held.mp4"), IntSize(1280, 720), 4.minutes)
      prepare.holding = { held }
      val steps = mutableListOf<TrimStep>()

      val opened = assertIs<TrimOpeningOutcome.Loaded>(opening.open(made.id, made.parts.single().id) { steps += it })

      assertEquals(held.file, opened.copy)
      assertTrue(prober.probed.isEmpty())
      assertTrue(prepare.copied.isEmpty())
      assertContains(steps, TrimStep.Shaped(1280f / 720f))
    }

  @Test
  fun open_noCopyIsHeld_makesOneAndReportsTheMakingButNotItsEnd() =
    runTest {
      val made = tape(First, length = 4.minutes)
      repository.restore(made)
      prepare.steps = { listOf(PrepareProgress.Copying(0.5f), PrepareProgress.Ready) }
      val steps = mutableListOf<TrimStep>()

      val opened = assertIs<TrimOpeningOutcome.Loaded>(opening.open(made.id, made.parts.single().id) { steps += it })

      assertEquals((prepare.copyResult as CopyOutcome.Prepared).copy, opened.copy)
      assertEquals(
        listOf<TrimStep>(
          TrimStep.Preparing(PrepareProgress.Waiting),
          TrimStep.Preparing(PrepareProgress.Copying(0.5f)),
        ),
        steps.filterIsInstance<TrimStep.Preparing>(),
      )
    }

  @Test
  fun open_copyCannotBeMade_stopsAsFailed() =
    runTest {
      val made = tape(First, length = 4.minutes)
      repository.restore(made)
      prepare.copyResult = CopyOutcome.Failed(MediaError.Unreadable)

      assertEquals(
        TrimOpeningOutcome.Stopped(
          TrimStop.Failed(MediaError.Unreadable),
        ),
        opening.open(made.id, made.parts.single().id) {
        },
      )
    }

  @Test
  fun open_whileTheFirstOpeningsCopyIsBeingMade_joinsThatMakingAndLeavingTheFirstDoesNotStopIt() =
    runTest {
      val made = tape(First, length = 4.minutes)
      repository.restore(made)
      val part = made.parts.single()
      val gated =
        GatedPrepareVideo(repository, onDone = {
          copies.store(it.video, info)
          prober.outcomes[copies.copyOf(it.video)] = ProbeOutcome.Playable(info.copy(displaySize = IntSize(1280, 720)))
        })
      gated.gated += part.id
      val prepare = queueOf(gated, repository, copies, prober, FakeBackgroundCovers(), backgroundScope)
      val opening = DefaultTrimOpening(repository, prepare, prober, DefaultTapeAvailability(FakeVideoAccess(), copies))
      runCurrent()
      val first = mutableListOf<TrimStep>()
      val second = mutableListOf<TrimStep>()
      var reopened: TrimOpeningOutcome? = null
      val firstOpening = launch { opening.open(made.id, part.id) { first += it } }
      runCurrent()
      backgroundScope.launch { reopened = opening.open(made.id, part.id) { second += it } }
      runCurrent()

      firstOpening.cancel()
      runCurrent()
      assertTrue(gated.stopped.isEmpty(), "the second opening still waits for the copy")
      gated.gate.complete(Unit)
      runCurrent()

      assertIs<TrimOpeningOutcome.Loaded>(reopened)
      assertEquals(1, gated.ran.size)
      val heard = TrimStep.Preparing(PrepareProgress.Copying(0.5f))
      assertContains(first, heard)
      assertContains(second, heard)
    }
}
