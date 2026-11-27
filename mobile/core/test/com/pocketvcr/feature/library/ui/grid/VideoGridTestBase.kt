package com.pocketvcr.feature.library.ui.grid

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.library.DeviceVideo
import com.pocketvcr.core.domain.library.DeviceVideoId
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.AddTape
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.FakeShelfNotices
import com.pocketvcr.core.domain.tape.FakeShelveVideo
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.TapeReuse
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.FakeVideoIdentity
import com.pocketvcr.core.platform.files.FakeVideoLibrary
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.time.Duration.Companion.minutes

/** Puts the video on the shelf as a tape of one, as the real use case does, and remembers what it was given. */
internal class StoringAddTape(
  private val repository: FakeTapeRepository,
) : AddTape {
  val added = mutableListOf<VideoRef>()

  override suspend fun invoke(
    video: VideoRef,
    reuse: TapeReuse,
  ): AddTapeOutcome {
    added += video
    return AddTapeOutcome.Added(repository.addVideo(video, 1.minutes, reuse = reuse))
  }
}

/** The grid's Model on fakes, with the real adding of picked videos and a queue a test scripts. */
@OptIn(ExperimentalCoroutinesApi::class)
internal abstract class VideoGridTestBase {
  protected val dispatcher = StandardTestDispatcher()
  protected val fake = FakeVideoLibrary()
  protected val repository = FakeTapeRepository()
  protected val identity = FakeVideoIdentity()
  protected val downloads = FakeVideoDownloads()
  protected val membership = FakeMembershipRepository(Standing(hasCard = true))
  protected val prober = FakeVideoProber(ProbeOutcome.Playable(VideoInfo(1.minutes, IntSize(1920, 1080), 30f)))
  protected val prepare = ScriptedPrepareParts(repository)
  protected val notices = FakeShelfNotices()
  protected val thumbnails = FakeDeviceThumbnails()
  protected val labels = FakeTapeLabels()
  protected val addTape = StoringAddTape(repository)
  protected val addParts =
    DefaultAddParts(repository, NewPartReader(prober, FakeRecordedDateReader(), downloads), identity, membership)

  init {
    fake.videos = videos(MostPicked + 3)
  }

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  protected fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  /**
   * [settled] is false for a Model as it is in the first composition, before anything it collects
   * has arrived. [queue] is the scripted one unless a test runs the Model on the real queue.
   */
  protected fun TestScope.model(
    adding: AddTape = addTape,
    settled: Boolean = true,
    shelf: TapeRepository = repository,
    queue: PrepareParts = prepare,
  ): VideoGridModel =
    VideoGridModel(
      DefaultVideoPager(fake),
      shelf,
      FakeShelveVideo(adding),
      thumbnails,
      identity,
      downloads,
      DefaultPickedTaping(
        DefaultAddPicked(adding, addParts, queue, repository),
        queue,
        notices,
        backgroundScope,
        tapeCounter(repository, backgroundScope),
      ),
      notices,
      DefaultLeftOffReader(prober, FakeRecordedDateReader(), downloads, FakeVideoThumbnailer()),
      membership,
      labels,
    ).also { if (settled) runCurrent() }

  protected fun TestScope.eventsOf(model: VideoGridModel): List<Event> {
    val events = mutableListOf<Event>()
    // The model's events are the ones not handled yet, all of them each time, so the list is the latest.
    backgroundScope.launch {
      model.events.collect { pending ->
        events.clear()
        events += pending
      }
    }
    return events
  }

  protected fun videos(count: Int) =
    List(
      count,
    ) { DeviceVideo(DeviceVideoId("v$it"), VideoRef.Uri("content://videos/$it"), 1.minutes, recordedAt = null) }

  protected fun id(index: Int) = DeviceVideoId("v$index")

  protected fun TestScope.pick(
    model: VideoGridModel,
    vararg indices: Int,
  ) {
    indices.forEach { model.toggle(id(it)) }
    runCurrent()
  }

  protected suspend fun shelfOf(count: Int): List<Tape> =
    List(count) { repository.addVideo(VideoRef.Uri("content://shelf/$it"), 1.minutes) }

  protected suspend fun tapeOfVideos(vararg indices: Int): Tape {
    val first = repository.addVideo(fake.videos[indices.first()].video, 1.minutes)
    addParts(first, indices.drop(1).map { fake.videos[it].video })
    return repository.current.single { it.id == first.id }
  }

  protected companion object {
    const val MostPicked = TapeLimits.MostVideos
  }
}
