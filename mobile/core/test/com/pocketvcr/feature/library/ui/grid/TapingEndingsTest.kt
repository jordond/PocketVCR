package com.pocketvcr.feature.library.ui.grid

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PrepareVideo
import com.pocketvcr.core.domain.tape.RemovedPart
import com.pocketvcr.core.domain.tape.ShelfNotice
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.background.BackgroundCover
import com.pocketvcr.core.platform.background.FakeExportBackground
import com.pocketvcr.core.platform.background.StoppedBy
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.feature.library.domain.queueOf
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Fails the videos in [unreadable], holds the ones in [long] as a long video's copy is held, waits
 * for [gate] before each when one is set, and makes the rest ready.
 */
private class SomeUnreadable(
  private val repository: TapeRepository,
) : PrepareVideo {
  val unreadable = mutableSetOf<VideoRef>()
  val long = mutableSetOf<VideoRef>()
  var gate: CompletableDeferred<Unit>? = null

  override fun prepare(
    tape: TapeId,
    part: TapePart,
    rule: CopyRule,
    cover: BackgroundCover?,
  ): Flow<PrepareProgress> =
    flow {
      emit(PrepareProgress.Copying(0.5f))
      gate?.await()
      if (part.video in long) awaitCancellation()
      if (part.video in unreadable) {
        emit(PrepareProgress.Failed(MediaError.Unreadable))
      } else {
        repository.setReady(tape, part.id, true)
        emit(PrepareProgress.Ready)
      }
    }
}

/**
 * How a taping of several ends when videos cannot be made ready (screens.md section 4): none made
 * ready is an ending of its own, which is neither a stop nor a tape. The Models run on the
 * real queue, where a tape that goes takes its entries with it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class TapingEndingsTest : VideoGridTestBase() {
  private val info = VideoInfo(1.minutes, IntSize(1920, 1080), frameRate = 30f)
  private val background = FakeExportBackground()
  private val foreground = FakeAppForeground()
  private val copies = FakeTapeCopies()
  private val making = SomeUnreadable(repository)

  /** Holds the taking off of the part of [heldOff] until it is completed, when one is set. */
  private var heldOff: Pair<VideoRef, CompletableDeferred<Unit>>? = null

  private val queueRepository =
    object : TapeRepository by repository {
      override suspend fun removePart(
        tape: TapeId,
        part: PartId,
      ): RemovedPart? {
        heldOff?.let { (video, gate) ->
          val parts = repository.current.single { it.id == tape }.parts
          if (parts.any { it.id == part && it.video == video }) gate.await()
        }
        return repository.removePart(tape, part)
      }
    }

  private fun TestScope.queue(): PrepareParts =
    queueOf(making, queueRepository, copies, prober, background, backgroundScope, foreground = foreground).also {
      foreground.arrive()
      runCurrent()
    }

  private fun video(index: Int) = fake.videos[index].video

  private suspend fun readyTape(vararg indices: Int): Tape {
    val tape = tapeOfVideos(*indices)
    tape.parts.forEach {
      repository.setReady(tape.id, it.id, true)
      copies.store(it.video, info)
    }
    return repository.current.single { it.id == tape.id }
  }

  private fun TestScope.putOnOneTape(
    grid: VideoGridModel,
    vararg indices: Int,
  ) {
    grid.startSelecting()
    pick(grid, *indices)
    grid.confirm()
    runCurrent()
  }

  private fun TestScope.addTo(
    grid: VideoGridModel,
    tape: TapeId,
    vararg indices: Int,
  ) {
    grid.addTo(tape)
    runCurrent()
    pick(grid, *indices)
    grid.confirm()
    runCurrent()
  }

  private fun TestScope.stopOnTheCover(by: StoppedBy) {
    background.cancel!!.invoke(by)
    runCurrent()
  }

  @Test
  fun taping_everyVideoOfANewTapeFails_saysSoOnTheGridOnceAndShelvesNothing() =
    test {
      making.unreadable += listOf(video(1), video(2))
      val grid = model(queue = queue())
      val events = eventsOf(grid)

      putOnOneTape(grid, 1, 2)

      assertEquals(listOf<Event>(Event.AllFailed), events)
      assertTrue(repository.current.isEmpty())
      val state = grid.state.value
      assertNull(state.taping)
      assertNull(state.sleeve)
      assertNull(grid.card)
      assertTrue(state.selecting)
      assertEquals(listOf(id(1), id(2)), state.picked)
      assertTrue(notices.posted.isEmpty())
    }

  @Test
  fun taping_everyVideoOfANewTapeFailsAfterKeepBrowsing_leavesTheShelfTheWordOnce() =
    test {
      making.unreadable += listOf(video(1), video(2))
      making.gate = CompletableDeferred()
      val grid = model(queue = queue())
      val events = eventsOf(grid)
      putOnOneTape(grid, 1, 2)
      grid.keepBrowsing()
      runCurrent()

      making.gate!!.complete(Unit)
      runCurrent()

      assertEquals(emptyList(), events)
      assertTrue(repository.current.isEmpty())
      assertEquals(listOf(ShelfNotice.NoneCouldBePlayed), notices.posted)
    }

  @Test
  fun taping_someVideosOfANewTapeFail_shelvesTheTapeOfTheRestToPlay() =
    test {
      making.unreadable += video(2)
      val grid = model(queue = queue())
      val events = eventsOf(grid)

      putOnOneTape(grid, 1, 2, 3)

      val tape = repository.current.single()
      assertEquals(listOf<Event>(Event.Taped(tape.id)), events)
      assertEquals(listOf(video(1), video(3)), tape.parts.map { it.video })
      assertTrue(notices.posted.isEmpty())
    }

  @Test
  fun taping_aVideoOfANewTapeFailsWhileOthersAreMade_countsItAsLeftOffOnTheCard() =
    test {
      making.unreadable += video(1)
      making.long += video(2)
      val grid = model(queue = queue())

      putOnOneTape(grid, 1, 2, 3)

      assertEquals(
        1,
        grid.state.value.taping
          ?.leftOff,
      )
    }

  @Test
  fun taping_everyVideoAddedToATapeFails_saysSoOnTheGridAndLeavesTheTapeAsItWas() =
    test {
      val tape = readyTape(0, 3)
      making.unreadable += listOf(video(5), video(6))
      val grid = model(queue = queue())
      val events = eventsOf(grid)

      addTo(grid, tape.id, 5, 6)

      assertEquals(listOf<Event>(Event.AllFailed), events)
      assertEquals(tape, repository.current.single())
      assertNull(grid.state.value.taping)
      assertEquals(listOf(id(5), id(6)), grid.state.value.picked)
      assertTrue(notices.posted.isEmpty())
    }

  @Test
  fun taping_someVideosAddedToATapeFail_closesBackWithTheRestOnTheTape() =
    test {
      val tape = readyTape(0, 3)
      making.unreadable += video(5)
      val grid = model(queue = queue())
      val events = eventsOf(grid)

      addTo(grid, tape.id, 5, 6)

      assertEquals(listOf<Event>(Event.Leave), events)
      assertEquals(
        listOf(video(0), video(3), video(6)),
        repository.current
          .single()
          .parts
          .map { it.video },
      )
    }

  @Test
  fun coverCancel_whileTheLastVideoOfANewTapeThatFailedIsTakenOff_saysNoneCouldBePlayedAndLeavesNoTape() =
    test {
      making.unreadable += listOf(video(1), video(2))
      val takingOff = CompletableDeferred<Unit>()
      heldOff = video(2) to takingOff
      val grid = model(queue = queue())
      val events = eventsOf(grid)
      putOnOneTape(grid, 1, 2)

      stopOnTheCover(StoppedBy.User)
      takingOff.complete(Unit)
      runCurrent()

      assertEquals(listOf<Event>(Event.AllFailed), events)
      assertTrue(repository.current.isEmpty())
      assertTrue(notices.posted.isEmpty())
    }

  @Test
  fun coverCancel_onANewTapeAfterAVideoFailed_shelvesTheTapeOfTheRestStoppedAndSaysNothing() =
    test {
      making.unreadable += video(1)
      making.long += video(2)
      val grid = model(queue = queue())
      val events = eventsOf(grid)
      putOnOneTape(grid, 1, 2, 3)

      stopOnTheCover(StoppedBy.User)

      val tape = repository.current.single()
      assertEquals(listOf<Event>(Event.Shelved(tape.id)), events)
      assertEquals(listOf(video(2), video(3)), tape.parts.map { it.video })
      assertNull(grid.state.value.taping)
      assertTrue(notices.posted.isEmpty())
    }

  @Test
  fun systemStop_onAnAddToATapeAfterAVideoFailed_closesBackWithTheRestOnTheTape() =
    test {
      val tape = readyTape(0, 3)
      making.unreadable += video(5)
      making.long += video(6)
      val grid = model(queue = queue())
      val events = eventsOf(grid)
      addTo(grid, tape.id, 5, 6)
      foreground.leave()

      stopOnTheCover(StoppedBy.System)

      assertEquals(listOf<Event>(Event.Leave), events)
      assertEquals(
        listOf(video(0), video(3), video(6)),
        repository.current
          .single()
          .parts
          .map { it.video },
      )
      assertTrue(notices.posted.isEmpty())
    }

  @Test
  fun cancel_onTheCardAfterAVideoFailed_putsTheTapeBackAndSaysOnlyThatItWasCancelled() =
    test {
      making.unreadable += video(1)
      making.long += video(2)
      val grid = model(queue = queue())
      val events = eventsOf(grid)
      putOnOneTape(grid, 1, 2, 3)

      grid.cancelTaping()
      runCurrent()

      assertEquals(listOf<Event>(Event.Cancelled), events)
      assertTrue(repository.current.isEmpty())
      assertTrue(notices.posted.isEmpty())
    }
}
