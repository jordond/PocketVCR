package com.pocketvcr.feature.library.ui.grid

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.library.DeviceVideo
import com.pocketvcr.core.domain.library.DeviceVideoId
import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.library.PagePhase
import com.pocketvcr.core.domain.library.VideoPage
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.AddTape
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.FakeAddTape
import com.pocketvcr.core.domain.tape.FakeShelfNotices
import com.pocketvcr.core.domain.tape.FakeShelveVideo
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.Sleeve
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeReuse
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.domain.tape.tape
import com.pocketvcr.core.platform.files.ChangeSettle
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.FakeVideoIdentity
import com.pocketvcr.core.platform.files.FakeVideoLibrary
import com.pocketvcr.core.platform.files.PendingVideo
import com.pocketvcr.core.platform.files.VideoLibrary
import com.pocketvcr.core.platform.media.FakeDeviceThumbnails
import com.pocketvcr.core.platform.media.FakeRecordedDateReader
import com.pocketvcr.core.platform.media.FakeTapeLabels
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.FakeVideoThumbnailer
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.feature.library.domain.DefaultAddParts
import com.pocketvcr.feature.library.domain.DefaultAddPicked
import com.pocketvcr.feature.library.domain.DefaultLeftOffReader
import com.pocketvcr.feature.library.domain.DefaultPickedTaping
import com.pocketvcr.feature.library.domain.DefaultVideoPager
import com.pocketvcr.feature.library.domain.NewPartReader
import com.pocketvcr.feature.library.domain.tapeCounter
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private class ScriptedVideoLibrary(
  private val base: FakeVideoLibrary,
) : VideoLibrary by base {
  var failure: Throwable? = null
  var hold: CompletableDeferred<Unit>? = null

  /** The offset of every [page] call as it starts. */
  val started = mutableListOf<Int>()

  override suspend fun page(
    offset: Int,
    size: Int,
  ): VideoPage {
    started += offset
    hold?.await()
    failure?.let { throw it }
    return base.page(offset, size)
  }
}

private class HeldAddTape(
  private val outcome: AddTapeOutcome,
) : AddTape {
  val gate = CompletableDeferred<Unit>()
  val added = mutableListOf<VideoRef>()

  override suspend fun invoke(
    video: VideoRef,
    reuse: TapeReuse,
  ): AddTapeOutcome {
    added += video
    gate.await()
    return outcome
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal class VideoGridModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val fake = FakeVideoLibrary()
  private val library = ScriptedVideoLibrary(fake)
  private val repository = FakeTapeRepository()
  private val added =
    tape(VideoRef.Uri("content://videos/0"), id = "new", sleeve = Sleeve.next(0))
  private val addTape = FakeAddTape { AddTapeOutcome.Added(added) }
  private val thumbnails = FakeDeviceThumbnails()
  private val downloads = FakeVideoDownloads()
  private val identity = FakeVideoIdentity()
  private val membership = FakeMembershipRepository()
  private val prober = FakeVideoProber(ProbeOutcome.Playable(VideoInfo(1.minutes, IntSize(1920, 1080), 30f)))
  private val dates = FakeRecordedDateReader()
  private val prepare = ScriptedPrepareParts(repository)
  private val notices = FakeShelfNotices()
  private val addParts =
    DefaultAddParts(repository, NewPartReader(prober, dates, downloads), identity, membership)

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun TestScope.model(adding: AddTape = addTape): VideoGridModel =
    VideoGridModel(
      DefaultVideoPager(library),
      repository,
      FakeShelveVideo(adding),
      thumbnails,
      identity,
      downloads,
      DefaultPickedTaping(
        DefaultAddPicked(adding, addParts, prepare, repository),
        prepare,
        notices,
        backgroundScope,
        tapeCounter(repository, backgroundScope),
      ),
      notices,
      DefaultLeftOffReader(prober, dates, downloads, FakeVideoThumbnailer()),
      membership,
      FakeTapeLabels(),
    ).also {
      runCurrent()
    }

  private suspend fun TestScope.libraryChanged() {
    fake.change()
    advanceTimeBy(ChangeSettle + 1.milliseconds)
    runCurrent()
  }

  private fun TestScope.eventsOf(model: VideoGridModel): List<Event> {
    val events = mutableListOf<Event>()
    backgroundScope.launch { model.events.collect { events += it } }
    return events
  }

  private fun videos(count: Int) =
    List(
      count,
    ) { DeviceVideo(DeviceVideoId("v$it"), VideoRef.Uri("content://videos/$it"), 1.minutes, recordedAt = null) }

  @Test
  fun inCloud_isTrueOnlyForAVideoThatIsPending() =
    test {
      val inCloud = videos(2)[0].video
      val onDevice = videos(2)[1].video
      downloads.pending[inCloud] = PendingVideo(1.minutes)
      val model = model()

      assertTrue(model.inCloud(inCloud))
      assertFalse(model.inCloud(onDevice))
    }

  @Test
  fun load_fullAccess_showsFirstPage() =
    test {
      fake.videos = videos(5)

      val model = model()

      assertEquals(VideoGridContent.Videos, model.state.value.content)
      assertEquals(fake.videos, model.state.value.videos)
      assertEquals(listOf(0 to DefaultVideoPager.PageSize), fake.requests)
    }

  @Test
  fun load_noVideos_showsEmpty() =
    test {
      val model = model()

      assertEquals(VideoGridContent.Empty, model.state.value.content)
    }

  @Test
  fun load_libraryThrows_showsFailedAndRetryLoads() =
    test {
      fake.videos = videos(2)
      library.failure = IllegalStateException("store")
      val model = model()
      assertEquals(VideoGridContent.Failed, model.state.value.content)

      library.failure = null
      model.retry()
      runCurrent()

      assertEquals(VideoGridContent.Videos, model.state.value.content)
    }

  @Test
  fun load_slowerThan300ms_showsSpinner() =
    test {
      fake.videos = videos(2)
      library.hold = CompletableDeferred()
      val model = model()
      assertEquals(VideoGridContent.Blank, model.state.value.content)

      advanceTimeBy(DefaultVideoPager.SpinnerDelay + 1.milliseconds)
      assertEquals(VideoGridContent.Spinner, model.state.value.content)

      library.hold?.complete(Unit)
      runCurrent()
      assertEquals(VideoGridContent.Videos, model.state.value.content)
    }

  @Test
  fun open_videoOnShelf_playsExistingTape() =
    test {
      fake.videos = videos(3)
      val tape = repository.addVideo(fake.videos[1].video, 1.minutes)
      val model = model()
      val events = eventsOf(model)

      model.open(DeviceVideoId("v1"))
      runCurrent()

      assertEquals(mapOf(DeviceVideoId("v1") to tape.id), model.state.value.onShelf)
      assertEquals(listOf<Event>(Event.Play(tape.id)), events)
      assertTrue(addTape.added.isEmpty())
    }

  @Test
  fun open_videoThatIsOnlyOnATapeOfSeveral_hasNoOnShelfMark() =
    test {
      fake.videos = videos(3)
      val tape = repository.addVideo(fake.videos[0].video, 1.minutes)
      repository.addParts(tape.id, listOf(NewPart(fake.videos[1].video, 1.minutes, null)))
      val model = model()

      runCurrent()

      assertEquals(emptyMap(), model.state.value.onShelf)
    }

  @Test
  fun open_videoPickedEarlierThroughThePicker_playsThatTape() =
    test {
      fake.videos = videos(3)
      val picked = VideoRef.Uri("content://picked/1")
      identity.sameAs[picked] = fake.videos[1].video
      val tape = repository.addVideo(picked, 1.minutes)
      val model = model()
      val events = eventsOf(model)

      model.open(DeviceVideoId("v1"))
      runCurrent()

      assertEquals(mapOf(DeviceVideoId("v1") to tape.id), model.state.value.onShelf)
      assertEquals(listOf<Event>(Event.Play(tape.id)), events)
      assertTrue(addTape.added.isEmpty())
    }

  @Test
  fun open_newVideo_addsTapeAndSendsItToTheShelf() =
    test {
      fake.videos = videos(3)
      val model = model()
      val events = eventsOf(model)

      assertTrue(model.open(DeviceVideoId("v0")))
      assertEquals(DeviceVideoId("v0"), model.state.value.opening)
      runCurrent()

      assertEquals(listOf(fake.videos[0].video), addTape.added)
      assertEquals(listOf<Event>(Event.Taped(added.id)), events)
    }

  @Test
  fun nextSleeve_followsTheNumberOfTapesOnTheShelf() =
    test {
      val model = model()
      assertEquals(Sleeve.next(0), model.state.value.nextSleeve)

      repository.addVideo(VideoRef.Uri("content://videos/9"), 1.minutes)
      runCurrent()

      assertEquals(Sleeve.next(1), model.state.value.nextSleeve)
    }

  @Test
  fun open_unreadableVideo_emitsUnreadable() =
    test {
      fake.videos = videos(3)
      val model = model(FakeAddTape())
      val events = eventsOf(model)

      model.open(DeviceVideoId("v0"))
      runCurrent()

      assertEquals(listOf<Event>(Event.Unreadable), events)
      assertNull(model.state.value.opening)
    }

  @Test
  fun open_whileAnotherIsOpening_isIgnored() =
    test {
      fake.videos = videos(3)
      val model = model()

      model.open(DeviceVideoId("v0"))
      model.open(DeviceVideoId("v1"))
      runCurrent()

      assertEquals(listOf(fake.videos[0].video), addTape.added)
    }

  @Test
  fun nearEnd_morePagesLeft_appendsNextPage() =
    test {
      fake.videos = videos(650)
      val model = model()

      model.nearEnd()
      runCurrent()

      assertEquals(600, model.state.value.videos.size)
      assertEquals(650, model.state.value.total)
      assertEquals(listOf(0 to 300, 300 to 300), fake.requests)
    }

  @Test
  fun nearEnd_twiceForSameOffset_requestsOnce() =
    test {
      fake.videos = videos(650)
      val model = model()

      model.nearEnd()
      model.nearEnd()
      runCurrent()

      assertEquals(1, fake.requests.count { it.first == 300 })
    }

  @Test
  fun nearEnd_allLoaded_requestsNothing() =
    test {
      fake.videos = videos(5)
      val model = model()

      model.nearEnd()
      runCurrent()

      assertEquals(1, fake.requests.size)
    }

  @Test
  fun resume_accessRevoked_showsRefused() =
    test {
      fake.videos = videos(5)
      val model = model()

      fake.access = LibraryAccess.PickerOnly
      model.resume()
      runCurrent()

      assertEquals(PagePhase.Loaded, model.state.value.phase)
      assertEquals(VideoGridContent.Refused, model.state.value.content)
      assertTrue(
        model.state.value.videos
          .isEmpty(),
      )
    }

  @Test
  fun changes_selectionGrew_reloadsLoadedPages() =
    test {
      fake.videos = videos(650)
      val model = model()
      model.nearEnd()
      runCurrent()
      fake.requests.clear()

      fake.videos = videos(700)
      libraryChanged()

      assertEquals(listOf(0 to 300, 300 to 300), fake.requests)
      assertEquals(600, model.state.value.videos.size)
      assertEquals(700, model.state.value.total)
    }

  @Test
  fun content_limitedAccess_showsTheSharedRow() =
    test {
      fake.access = LibraryAccess.Limited
      fake.videos = videos(2)

      val model = model()

      assertTrue(model.state.value.showsSharedRow)
      fake.access = LibraryAccess.Full
      model.resume()
      runCurrent()
      assertFalse(model.state.value.showsSharedRow)
    }

  @Test
  fun nearEnd_pageRepeatsAVideo_keepsOneCell() =
    test {
      fake.videos = videos(650).toMutableList().also { it[300] = it[0] }
      val model = model()

      model.nearEnd()
      runCurrent()

      val ids =
        model.state.value.videos
          .map { it.id }
      assertEquals(599, ids.size)
      assertEquals(ids.distinct(), ids)
    }

  @Test
  fun nearEnd_listChangedSinceRequest_dropsThePage() =
    test {
      fake.videos = videos(650)
      val model = model()
      library.hold = CompletableDeferred()
      model.nearEnd()
      runCurrent()

      fake.videos = videos(10)
      libraryChanged()
      library.hold?.complete(Unit)
      runCurrent()

      assertEquals(fake.videos, model.state.value.videos)
      assertEquals(10, model.state.value.total)
    }

  @Test
  fun nearEnd_duringReload_isIgnoredAndPagingContinuesAfter() =
    test {
      fake.videos = videos(650)
      val model = model()
      library.hold = CompletableDeferred()
      libraryChanged()
      library.started.clear()

      model.nearEnd()
      runCurrent()
      assertTrue(library.started.none { it == 300 })

      library.hold?.complete(Unit)
      runCurrent()
      model.nearEnd()
      runCurrent()

      assertEquals(600, model.state.value.videos.size)
    }

  @Test
  fun nearEnd_pageFails_nextNearEndRetries() =
    test {
      fake.videos = videos(650)
      val model = model()
      library.failure = IllegalStateException("store")
      model.nearEnd()
      runCurrent()
      assertEquals(300, model.state.value.videos.size)

      library.failure = null
      model.nearEnd()
      runCurrent()

      assertEquals(600, model.state.value.videos.size)
    }

  @Test
  fun changes_burst_reloadsOnce() =
    test {
      fake.videos = videos(5)
      val model = model()
      fake.requests.clear()

      repeat(5) { fake.change() }
      advanceTimeBy(ChangeSettle + 1.milliseconds)
      runCurrent()

      assertEquals(1, fake.requests.size)
      assertEquals(5, model.state.value.videos.size)
    }

  @Test
  fun changes_reloadFails_keepsTheGrid() =
    test {
      fake.videos = videos(5)
      val model = model()

      library.failure = IllegalStateException("store")
      libraryChanged()

      assertEquals(VideoGridContent.Videos, model.state.value.content)
      assertEquals(fake.videos, model.state.value.videos)
    }

  @Test
  fun changes_totalShrinks_showsTheSmallerList() =
    test {
      fake.videos = videos(650)
      val model = model()
      model.nearEnd()
      runCurrent()

      fake.videos = videos(100)
      libraryChanged()

      assertEquals(100, model.state.value.videos.size)
      assertEquals(100, model.state.value.total)
    }

  @Test
  fun changes_whileAVideoIsOpening_keepsOpening() =
    test {
      fake.videos = videos(3)
      val held = HeldAddTape(AddTapeOutcome.Added(added))
      val model = model(held)
      model.open(DeviceVideoId("v0"))
      runCurrent()

      fake.videos = videos(4)
      libraryChanged()

      assertEquals(DeviceVideoId("v0"), model.state.value.opening)
      assertEquals(4, model.state.value.videos.size)
    }

  @Test
  fun resume_whileFirstLoadRuns_doesNotReload() =
    test {
      fake.videos = videos(5)
      library.hold = CompletableDeferred()
      val model = model()

      model.resume()
      library.hold?.complete(Unit)
      runCurrent()

      assertEquals(listOf(0), library.started)
      assertEquals(5, model.state.value.videos.size)
    }

  @Test
  fun resume_nothingChanged_doesNotReload() =
    test {
      fake.videos = videos(5)
      val model = model()

      model.resume()
      runCurrent()

      assertEquals(1, fake.requests.size)
    }

  @Test
  fun resume_afterLeaving_reloads() =
    test {
      fake.videos = videos(5)
      val model = model()

      model.leave()
      model.resume()
      runCurrent()

      assertEquals(2, fake.requests.size)
    }

  @Test
  fun tapes_addedAfterLoad_marksTheVideoOnShelf() =
    test {
      fake.videos = videos(3)
      val model = model()

      val tape = repository.addVideo(fake.videos[2].video, 1.minutes)
      runCurrent()

      assertEquals(mapOf(DeviceVideoId("v2") to tape.id), model.state.value.onShelf)
    }

  @Test
  fun browse_whileAdding_ignoresCellTaps() =
    test {
      fake.videos = videos(3)
      val held = HeldAddTape(AddTapeOutcome.Added(added))
      val model = model(held)

      model.add(VideoRef.Uri("content://picked"))
      runCurrent()
      assertTrue(model.state.value.adding)
      model.open(DeviceVideoId("v0"))
      held.gate.complete(Unit)
      runCurrent()

      assertEquals(listOf<VideoRef>(VideoRef.Uri("content://picked")), held.added)
      assertFalse(model.state.value.adding)
    }

  @Test
  fun browse_videoAlreadyATape_playsItAsFromShelf() =
    test {
      val model = model(FakeAddTape { AddTapeOutcome.Existing(added) })
      val events = eventsOf(model)

      model.add(VideoRef.Uri("content://videos/0"))
      runCurrent()

      assertEquals(listOf<Event>(Event.Play(added.id)), events)
    }

  @Test
  fun open_added_clearsOpening() =
    test {
      fake.videos = videos(3)
      val model = model()

      model.open(DeviceVideoId("v0"))
      runCurrent()

      assertNull(model.state.value.opening)
      assertFalse(model.state.value.adding)
    }

  @Test
  fun add_aGuestsShelfIsFull_opensTheShelfGate() =
    test {
      val model = model(FakeAddTape { AddTapeOutcome.ShelfFull })
      val events = eventsOf(model)

      model.add(VideoRef.Uri("content://videos/0"))
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGate(Gate.Shelf)), events)
      assertFalse(model.state.value.adding)
    }
}
