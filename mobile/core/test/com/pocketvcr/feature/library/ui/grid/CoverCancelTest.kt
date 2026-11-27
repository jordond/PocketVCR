package com.pocketvcr.feature.library.ui.grid

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.analytics.FakeUsageCounts
import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.background.BackgroundCover
import com.pocketvcr.core.domain.background.StoppedBy
import com.pocketvcr.core.domain.config.FakeRemoteConfigRepository
import com.pocketvcr.core.domain.config.FakeStoreDisplayRepository
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.tape.CopyRule
import com.pocketvcr.core.domain.tape.FakeFitParts
import com.pocketvcr.core.domain.tape.FakeShelveVideo
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PrepareVideo
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.background.FakeExportBackground
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.media.FakePartPictures
import com.pocketvcr.core.platform.media.FakeRecordedDateReader
import com.pocketvcr.core.platform.media.FakeTapeCopies
import com.pocketvcr.feature.config.domain.DefaultReadDisplay
import com.pocketvcr.feature.library.domain.DefaultAddTape
import com.pocketvcr.feature.library.domain.DefaultLibraryWatch
import com.pocketvcr.feature.library.domain.DefaultPartRemovals
import com.pocketvcr.feature.library.domain.DefaultTapeAvailability
import com.pocketvcr.feature.library.domain.DefaultTapeRemovals
import com.pocketvcr.feature.library.domain.NewPartReader
import com.pocketvcr.feature.library.domain.queueOf
import com.pocketvcr.feature.library.ui.ShelfModel
import com.pocketvcr.feature.library.ui.contents.TapeContentsModel
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import com.pocketvcr.ui.components.contents.RowKind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

/** Holds every copy while [holds], as a long video's copy is held, and makes it ready when not. */
private class LongCopies(
  private val repository: TapeRepository,
) : PrepareVideo {
  var holds = true

  override fun prepare(
    tape: TapeId,
    part: TapePart,
    rule: CopyRule,
    cover: BackgroundCover?,
  ): Flow<PrepareProgress> =
    flow {
      emit(PrepareProgress.Copying(0.5f))
      if (holds) awaitCancellation()
      repository.setReady(tape, part.id, true)
      emit(PrepareProgress.Ready)
    }
}

/**
 * Which Cancel undoes an add: the taping card's own, while the card is up. The cover's
 * Cancel keeps the videos and the tape, whether the card was let go or is still up, and the grid,
 * the shelf and the list say so. The Models run on the real queue.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class CoverCancelTest : VideoGridTestBase() {
  private val info = VideoInfo(1.minutes, IntSize(1920, 1080), frameRate = 30f)
  private val background = FakeExportBackground()
  private val foreground = FakeAppForeground()
  private val copies = FakeTapeCopies()
  private val long = LongCopies(repository)

  private fun TestScope.queue(): PrepareParts =
    queueOf(long, repository, copies, prober, background, backgroundScope, foreground = foreground).also {
      foreground.arrive()
      runCurrent()
    }

  /** A tape whose videos are ready and have their copies, so an add makes only what it brings. */
  private suspend fun readyTape(vararg indices: Int): Tape {
    val tape = tapeOfVideos(*indices)
    tape.parts.forEach {
      repository.setReady(tape.id, it.id, true)
      copies.store(it.video, info)
    }
    return current(tape.id)
  }

  private fun current(id: TapeId): Tape = repository.current.single { it.id == id }

  private fun TestScope.shelf(queue: PrepareParts): ShelfModel =
    ShelfModel(
      repository,
      FakeShelveVideo(
        DefaultAddTape(repository, NewPartReader(prober, FakeRecordedDateReader(), downloads), identity, membership),
      ),
      labels,
      DefaultTapeAvailability(FakeVideoAccess()),
      FakeSettingsRepository(),
      FakeExportSession(),
      DefaultLibraryWatch(fake),
      membership,
      queue,
      notices,
      DefaultTapeRemovals(repository, backgroundScope),
      DefaultReadDisplay(FakeRemoteConfigRepository(), FakeStoreDisplayRepository(), membership, Clock.System),
      FakeStoreDisplayRepository(),
      FakeUsageCounts(available = false),
      NoAnalytics,
    ).also { runCurrent() }

  private fun TestScope.list(
    queue: PrepareParts,
    tape: TapeId,
  ): TapeContentsModel =
    TapeContentsModel(
      repository,
      DefaultTapeAvailability(FakeVideoAccess()),
      FakeFitParts(),
      queue,
      FakePartPictures(),
      membership,
      labels,
      DefaultPartRemovals(repository, queue, backgroundScope),
      NoAnalytics,
    ).also {
      it.open(tape)
      runCurrent()
    }

  private fun TestScope.cancelOnTheCover() {
    foreground.leave()
    background.cancel!!.invoke(StoppedBy.User)
    runCurrent()
  }

  private fun TestScope.addTwoTo(
    grid: VideoGridModel,
    tape: TapeId,
  ) {
    grid.addTo(tape)
    runCurrent()
    pick(grid, 5, 6)
    grid.confirm()
    runCurrent()
  }

  private fun TestScope.putThreeOnOneTape(grid: VideoGridModel): TapeId {
    grid.startSelecting()
    pick(grid, 1, 2, 3)
    grid.confirm()
    runCurrent()
    return repository.current.single().id
  }

  @Test
  fun coverCancel_afterKeepBrowsingOnAnAddToATape_keepsTheVideosWhichTheListSaysWereStopped() =
    test {
      val tape = readyTape(0, 3, 4)
      val queue = queue()
      val grid = model(queue = queue)
      addTwoTo(grid, tape.id)
      grid.keepBrowsing()
      runCurrent()

      cancelOnTheCover()

      val kept = current(tape.id)
      assertEquals(5, kept.parts.size)
      val summary = shelf(queue).state.value.summaryOf(kept)
      assertEquals(5 to 3, summary.videos to summary.ready)
      val rows = list(queue, tape.id).state.value.rows
      assertEquals(List(3) { RowKind.Plays } + List(2) { RowKind.Stopped }, rows.map { it.kind })
      assertTrue(rows.takeLast(2).all { it.canRetry })
    }

  @Test
  fun coverCancel_afterKeepBrowsingOnANewTape_keepsTheTapeOnTheShelfWithItsVideosStopped() =
    test {
      val queue = queue()
      val grid = model(queue = queue)
      val tape = putThreeOnOneTape(grid)
      grid.keepBrowsing()
      runCurrent()

      cancelOnTheCover()

      val shelf = shelf(queue)
      val kept =
        shelf.state.value.tapes
          .single()
      assertEquals(tape, kept.id)
      val summary = shelf.state.value.summaryOf(kept)
      assertEquals(3 to 0, summary.videos to summary.ready)
      assertEquals(
        List(3) { RowKind.Stopped },
        list(queue, tape)
          .state.value.rows
          .map { it.kind },
      )
    }

  @Test
  fun tryAgain_onAVideoTheCoversCancelStopped_makesItReadyAndLeavesTheOtherStopped() =
    test {
      val tape = readyTape(0, 3, 4)
      val queue = queue()
      val grid = model(queue = queue)
      addTwoTo(grid, tape.id)
      grid.keepBrowsing()
      runCurrent()
      cancelOnTheCover()
      val list = list(queue, tape.id)
      long.holds = false

      list.retry(current(tape.id).parts[3].id)
      runCurrent()

      assertEquals(
        List(4) { RowKind.Plays } + RowKind.Stopped,
        list.state.value.rows
          .map { it.kind },
      )
    }

  @Test
  fun arrive_afterTheCoversCancel_takesUpTheVideosItStopped() =
    test {
      val queue = queue()
      val grid = model(queue = queue)
      val tape = putThreeOnOneTape(grid)
      grid.keepBrowsing()
      runCurrent()
      cancelOnTheCover()
      long.holds = false

      foreground.arrive()
      runCurrent()

      assertTrue(current(tape).parts.all { it.ready })
      assertTrue(queue.parts.value.isEmpty())
    }

  @Test
  fun coverCancel_whileTheCardOfANewTapeIsUp_shelvesTheTapeStoppedAndNothingPlaysIt() =
    test {
      val queue = queue()
      val grid = model(queue = queue)
      val events = eventsOf(grid)
      val tape = putThreeOnOneTape(grid)

      cancelOnTheCover()

      assertEquals(listOf<Event>(Event.Shelved(tape)), events)
      assertNull(grid.state.value.taping)
      assertEquals(emptyList(), grid.state.value.picked)
      assertEquals(3, current(tape).parts.size)
      assertEquals(List(3) { PrepareProgress.Stopped }, queue.parts.value.map { it.progress })
      val shelf = shelf(queue)
      val played = mutableListOf<ShelfModel.Event>()
      backgroundScope.launch { shelf.events.collect { played += it } }
      runCurrent()
      assertEquals(
        listOf(tape),
        shelf.state.value.tapes
          .map { it.id },
      )
      assertNull(shelf.state.value.incoming)
      assertEquals(emptyList(), played)
      assertEquals(
        0,
        shelf.state.value
          .summaryOf(current(tape))
          .ready,
      )
      assertEquals(1, background.events.count { it.startsWith("begin") })
    }

  @Test
  fun coverCancel_whileTheCardOfAnAddToATapeIsUp_leavesTheGridWithTheVideosOnTheTape() =
    test {
      val tape = readyTape(0, 3, 4)
      val queue = queue()
      val grid = model(queue = queue)
      val events = eventsOf(grid)
      addTwoTo(grid, tape.id)

      cancelOnTheCover()

      assertEquals(listOf<Event>(Event.Leave), events)
      assertNull(grid.state.value.taping)
      assertEquals(5, current(tape.id).parts.size)
      assertEquals(List(2) { PrepareProgress.Stopped }, queue.parts.value.map { it.progress })
    }

  @Test
  fun cancel_onTheCardOfAnAddToATape_putsTheTapeBackAsItWas() =
    test {
      val tape = readyTape(0, 3, 4)
      val queue = queue()
      val grid = model(queue = queue)
      val events = eventsOf(grid)
      addTwoTo(grid, tape.id)

      grid.cancelTaping()
      runCurrent()

      assertEquals(listOf<Event>(Event.Cancelled), events)
      assertEquals(tape.parts.map { it.id }, current(tape.id).parts.map { it.id })
      assertTrue(queue.parts.value.isEmpty())
    }

  @Test
  fun cancel_onTheCardOfANewTape_takesTheTapeOffTheShelf() =
    test {
      val queue = queue()
      val grid = model(queue = queue)
      val events = eventsOf(grid)
      putThreeOnOneTape(grid)

      grid.cancelTaping()
      runCurrent()

      assertEquals(listOf<Event>(Event.Cancelled), events)
      assertTrue(repository.current.isEmpty())
      assertTrue(queue.parts.value.isEmpty())
    }
}
