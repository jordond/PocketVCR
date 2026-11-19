package com.pocketvcr.feature.trim.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.CopyOutcome
import com.pocketvcr.core.domain.tape.FakePrepareParts
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.HeldCopy
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.tape
import com.pocketvcr.core.domain.trim.PartNumbering
import com.pocketvcr.core.domain.trim.TrimOpened
import com.pocketvcr.core.domain.trim.TrimStep
import com.pocketvcr.core.domain.trim.TrimStop
import com.pocketvcr.core.platform.background.FakeExportBackground
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.feature.library.domain.DefaultTapeAvailability
import com.pocketvcr.feature.library.domain.Gated
import com.pocketvcr.feature.library.domain.queueOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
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
  private val info = VideoInfo(4.minutes, IntSize(1920, 1080), frameRate = 30f)
  private val prober = FakeVideoProber(ProbeOutcome.Playable(info))
  private val prepare = FakePrepareParts()
  private val access = FakeVideoAccess()
  private val opening = DefaultTrimOpening(repository, prepare, prober, DefaultTapeAvailability(access))

  @Test
  fun open_tapeIsNotOnTheShelf_isNotOnTape() =
    runTest {
      val made = tape(First, length = 4.minutes)

      assertEquals(TrimOpened.NotOnTape, opening.open(made.id, made.parts.single().id) {})
    }

  @Test
  fun open_partIsNotOnTheTape_isNotOnTape() =
    runTest {
      val made = tape(First, length = 4.minutes)
      repository.restore(made)

      assertEquals(TrimOpened.NotOnTape, opening.open(made.id, PartId("nothing")) {})
    }

  @Test
  fun open_videoIsGone_stopsAsGoneAndNumbersItAmongAll() =
    runTest {
      val made = tape(First, Second, length = 4.minutes)
      repository.restore(made)
      access.gone = setOf(Second)
      val steps = mutableListOf<TrimStep>()

      val opened = opening.open(made.id, made.parts[1].id) { steps += it }

      assertEquals(TrimOpened.Stopped(TrimStop.Gone), opened)
      assertEquals(listOf<TrimStep>(TrimStep.Numbered(PartNumbering(2, 2, 4.minutes))), steps)
    }

  @Test
  fun open_videoIsNotReady_stopsAsNotReady() =
    runTest {
      val made = tape(First, length = 4.minutes)
      repository.restore(made.copy(parts = made.parts.map { it.copy(ready = false) }))

      assertEquals(TrimOpened.Stopped(TrimStop.NotReady), opening.open(made.id, made.parts.single().id) {})
    }

  @Test
  fun open_videoUnderTheShortestPart_stopsAsTooShort() =
    runTest {
      val made = tape(First, length = 1.seconds)
      repository.restore(made)
      prober.outcome = ProbeOutcome.Playable(info.copy(duration = 1.seconds))

      assertEquals(TrimOpened.Stopped(TrimStop.TooShort(1)), opening.open(made.id, made.parts.single().id) {})
    }

  @Test
  fun open_videoDoesNotPlay_stopsAsFailed() =
    runTest {
      val made = tape(First, length = 4.minutes)
      repository.restore(made)
      prober.outcome = ProbeOutcome.Unplayable(MediaError.Unreadable)

      assertEquals(
        TrimOpened.Stopped(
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

      val opened = assertIs<TrimOpened.Loaded>(opening.open(made.id, made.parts.single().id) { steps += it })

      assertEquals(held.file, opened.copy)
      assertTrue(prober.probed.isEmpty())
      assertTrue(prepare.copied.isEmpty())
      assertTrue(TrimStep.Shaped(1280f / 720f) in steps)
    }

  @Test
  fun open_noCopyIsHeld_makesOneAndReportsTheMakingButNotItsEnd() =
    runTest {
      val made = tape(First, length = 4.minutes)
      repository.restore(made)
      prepare.steps = { listOf(PrepareProgress.Copying(0.5f), PrepareProgress.Ready) }
      val steps = mutableListOf<TrimStep>()

      val opened = assertIs<TrimOpened.Loaded>(opening.open(made.id, made.parts.single().id) { steps += it })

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
        TrimOpened.Stopped(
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
        Gated(repository, onDone = {
          copies.store(it.video, info)
          prober.outcomes[copies.copyOf(it.video)] = ProbeOutcome.Playable(info.copy(displaySize = IntSize(1280, 720)))
        })
      gated.gated += part.id
      val prepare = queueOf(gated, repository, copies, prober, FakeExportBackground(), backgroundScope)
      val opening = DefaultTrimOpening(repository, prepare, prober, DefaultTapeAvailability(FakeVideoAccess()))
      runCurrent()
      val first = mutableListOf<TrimStep>()
      val second = mutableListOf<TrimStep>()
      var reopened: TrimOpened? = null
      val firstOpening = launch { opening.open(made.id, part.id) { first += it } }
      runCurrent()
      backgroundScope.launch { reopened = opening.open(made.id, part.id) { second += it } }
      runCurrent()

      firstOpening.cancel()
      runCurrent()
      assertTrue(gated.stopped.isEmpty(), "the second opening still waits for the copy")
      gated.gate.complete(Unit)
      runCurrent()

      assertIs<TrimOpened.Loaded>(reopened)
      assertEquals(1, gated.ran.size)
      val heard = TrimStep.Preparing(PrepareProgress.Copying(0.5f))
      assertTrue(heard in first)
      assertTrue(heard in second)
    }
}
