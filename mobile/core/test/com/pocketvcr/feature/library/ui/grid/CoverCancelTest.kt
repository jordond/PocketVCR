package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.data.analytics.FakeUsageCounts
import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.data.config.FakeRemoteConfigRepository
import com.pocketvcr.core.data.config.FakeStoreDisplayRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideosOnOffer
import com.pocketvcr.core.domain.config.DefaultReadDisplay
import com.pocketvcr.core.domain.crash.CannotPlayReports
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.library.DefaultLibraryWatch
import com.pocketvcr.core.domain.tape.FakeReplaceVideo
import com.pocketvcr.core.domain.tape.add.DefaultAddTape
import com.pocketvcr.core.domain.tape.add.DefaultPartRemovals
import com.pocketvcr.core.domain.tape.add.FakeShelveVideo
import com.pocketvcr.core.domain.tape.add.NewPartReader
import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.domain.tape.play.FakeFitParts
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.domain.tape.prepare.PrepareVideo
import com.pocketvcr.core.domain.tape.prepare.queueOf
import com.pocketvcr.core.domain.tape.shelf.DefaultTapeRemovals
import com.pocketvcr.core.domain.trim.DefaultTrimOpening
import com.pocketvcr.core.model.background.StoppedBy
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.background.BackgroundCover
import com.pocketvcr.core.platform.background.FakeBackgroundCovers
import com.pocketvcr.core.platform.background.FakeBackgroundCovers.Event.Begin
import com.pocketvcr.core.platform.crash.FailureDetails
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.media.metadata.FakeRecordedDateReader
import com.pocketvcr.core.platform.media.pictures.FakePartPictures
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.feature.library.ui.contents.TapeContentsModel
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import com.pocketvcr.feature.library.ui.shelf.LabelPictureCache
import com.pocketvcr.feature.library.ui.shelf.ShelfAdds
import com.pocketvcr.feature.library.ui.shelf.ShelfLosses
import com.pocketvcr.feature.library.ui.shelf.ShelfModel
import com.pocketvcr.feature.library.ui.shelf.ShelfStorePresence
import com.pocketvcr.testing.videoInfo
import com.pocketvcr.ui.contents.RowKind
import kotlinx.coroutines.Dispatchers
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
 * Runs the Models on the real queue.
 */
internal class CoverCancelTest : VideoGridTestBase() {
  private val info = videoInfo(1.minutes)
  private val background = FakeBackgroundCovers()
  private val foreground = FakeAppForeground()
  private val copies = FakeTapeCopies()
  private val long = LongCopies(repository)

  private fun TestScope.queue(): PrepareParts =
    queueOf(long, repository, copies, prober, background, backgroundScope, foreground = foreground).also {
      foreground.arrive()
      runCurrent()
    }

  // Ready with copies, so an add makes only what it brings.
  private suspend fun readyTape(vararg indices: Int): Tape {
    val tape = tapeOfVideos(*indices)
    tape.parts.forEach {
      repository.setReady(tape.id, it.id, true)
      copies.store(it.video, info)
    }
    return current(tape.id)
  }

  private fun current(id: TapeId): Tape = repository.current.single { it.id == id }

  private fun TestScope.shelf(queue: PrepareParts): ShelfModel {
    val shelveVideo =
      FakeShelveVideo(
        DefaultAddTape(
          repository,
          NewPartReader(prober, FakeRecordedDateReader(), downloads),
          identity,
          membership,
          FakeSettingsRepository(),
        ),
      )
    val watch = DefaultLibraryWatch(fake)
    val readDisplay =
      DefaultReadDisplay(FakeRemoteConfigRepository(), FakeStoreDisplayRepository(), membership, Clock.System)
    return ShelfModel(
      repository,
      FakeSettingsRepository(),
      FakeExportSession(),
      membership,
      queue,
      notices,
      DefaultTapeRemovals(repository, backgroundScope, VideosOnOffer()),
      FakeUsageCounts(available = false),
      NoAnalytics,
      ShelfAdds(shelveVideo, watch, NoAnalytics),
      { scope -> LabelPictureCache(scope, labels) },
      {
        scope,
        sayFailed,
        ->
        ShelfStorePresence(scope, sayFailed, readDisplay, FakeStoreDisplayRepository(), NoAnalytics)
      },
      { scope, tapes -> ShelfLosses(scope, tapes, DefaultTapeAvailability(FakeVideoAccess(), copies), watch) },
      CannotPlayReports(reporter, FailureDetails(), crashReports, Dispatchers.Unconfined),
      FakeReplaceVideo(),
    ).also { runCurrent() }
  }

  private fun TestScope.list(
    queue: PrepareParts,
    tape: TapeId,
  ): TapeContentsModel =
    TapeContentsModel(
      tape,
      repository,
      DefaultTapeAvailability(FakeVideoAccess(), copies),
      FakeFitParts(),
      queue,
      FakePartPictures(),
      labels,
      DefaultPartRemovals(repository, queue, backgroundScope, VideosOnOffer()),
      NoAnalytics,
      DefaultTrimOpening(repository, queue, FakeVideoProber(), DefaultTapeAvailability(FakeVideoAccess(), copies)),
      TapePlayerFactory { FakeTapePlayer() },
      FakeReplaceVideo(),
    ).also { runCurrent() }

  private fun TestScope.cancelOnTheCover() {
    foreground.leave()
    background.cancel!!.invoke(StoppedBy.User)
    runCurrent()
  }

  private fun TestScope.addTwoTo(
    grid: VideoGridModel,
    tape: TapeId,
  ) {
    runCurrent()
    pick(grid, 5, 6)
    confirmAndTape(grid)
    runCurrent()
  }

  private fun TestScope.putThreeOnOneTape(grid: VideoGridModel): TapeId {
    grid.startSelecting()
    pick(grid, 1, 2, 3)
    confirmAndTape(grid)
    runCurrent()
    return repository.current.single().id
  }

  @Test
  fun coverCancel_afterKeepBrowsingOnAnAddToATape_keepsTheVideosWhichTheListSaysWereStopped() =
    test {
      val tape = readyTape(0, 3, 4)
      val queue = queue()
      val grid = model(queue = queue, addTo = tape.id)
      addTwoTo(grid, tape.id)
      grid.keepBrowsing()
      runCurrent()

      cancelOnTheCover()

      val kept = current(tape.id)
      assertEquals(5, kept.parts.size)
      val summary =
        shelf(queue)
          .state.value.summaries
          .getValue(kept.id)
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
      val summary =
        shelf.state.value.summaries
          .getValue(kept.id)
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
      val grid = model(queue = queue, addTo = tape.id)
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
          .summaries
          .getValue(current(tape).id)
          .ready,
      )
      assertEquals(1, background.events.count { it is Begin })
    }

  @Test
  fun coverCancel_whileTheCardOfAnAddToATapeIsUp_leavesTheGridWithTheVideosOnTheTape() =
    test {
      val tape = readyTape(0, 3, 4)
      val queue = queue()
      val grid = model(queue = queue, addTo = tape.id)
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
      val grid = model(queue = queue, addTo = tape.id)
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
