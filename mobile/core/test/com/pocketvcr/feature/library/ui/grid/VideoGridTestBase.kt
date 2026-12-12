package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.data.library.LibraryVideos
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.tape.FakeShelfNotices
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideoMatch
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.crash.CannotPlayReports
import com.pocketvcr.core.domain.library.DefaultVideoPager
import com.pocketvcr.core.domain.tape.add.AddTape
import com.pocketvcr.core.domain.tape.add.DefaultAddParts
import com.pocketvcr.core.domain.tape.add.DefaultAddPicked
import com.pocketvcr.core.domain.tape.add.DefaultLeftOffReader
import com.pocketvcr.core.domain.tape.add.DefaultPickedTaping
import com.pocketvcr.core.domain.tape.add.FakeShelveVideo
import com.pocketvcr.core.domain.tape.add.NewPartReader
import com.pocketvcr.core.domain.tape.add.tapeCounter
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.domain.tape.sleeve.FakeTapeLabels
import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.crash.FailureDetails
import com.pocketvcr.core.platform.crash.FakeCrashReporter
import com.pocketvcr.core.platform.crash.FakeCrashReports
import com.pocketvcr.core.platform.library.FakeVideoLibrary
import com.pocketvcr.core.platform.library.VideoLibrary
import com.pocketvcr.core.platform.media.FakeTapePlayer
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.FakeVideoThumbnailer
import com.pocketvcr.core.platform.media.TapePlayerFactory
import com.pocketvcr.core.platform.media.metadata.FakeRecordedDateReader
import com.pocketvcr.core.platform.media.pictures.FakeDeviceThumbnails
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.core.platform.video.FakeVideoIdentity
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.playable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.time.Duration.Companion.minutes

internal class StoringAddTape(
  private val repository: FakeTapeRepository,
) : AddTape {
  val added = mutableListOf<VideoRef>()

  val labels = mutableListOf<NewLabel?>()

  override suspend fun invoke(
    video: VideoRef,
    reuse: TapeReuse,
    label: NewLabel?,
  ): AddTapeOutcome {
    added += video
    labels += label
    return AddTapeOutcome.Added(repository.add(NewPart(video, 1.minutes, null), reuse = reuse, label = label))
  }
}

internal abstract class VideoGridTestBase(
  standing: Standing = Standing(hasCard = true),
  onDevice: Int = 15,
) : ModelTest() {
  protected val fake = FakeVideoLibrary()
  protected val repository = FakeTapeRepository()
  protected val identity = FakeVideoIdentity()
  protected val downloads = FakeVideoDownloads()
  protected val membership = FakeMembershipRepository(standing)
  protected val prober = FakeVideoProber(playable(1.minutes))
  protected val prepare = ScriptedPrepareParts(repository)
  protected val notices = FakeShelfNotices()
  protected val thumbnails = FakeDeviceThumbnails()
  protected val labels = FakeTapeLabels()
  protected val settings = FakeSettingsRepository()
  protected val addTape = StoringAddTape(repository)
  protected val players = mutableListOf<FakeTapePlayer>()

  // Every preview player made fails its loads with it.
  protected var loadError: MediaError? = null
  protected val reporter = FakeCrashReporter()
  protected val crashReports = FakeCrashReports()
  protected val addParts =
    DefaultAddParts(repository, NewPartReader(prober, FakeRecordedDateReader(), downloads), identity)

  init {
    fake.videos = videos(onDevice)
  }

  protected open val library: VideoLibrary get() = fake

  protected open val adding: AddTape get() = addTape

  /**
   * Builds the Model as in the first composition, before anything it collects has arrived, when
   * [settled] is false.
   */
  protected fun TestScope.model(
    adding: AddTape = this@VideoGridTestBase.adding,
    settled: Boolean = true,
    shelf: TapeRepository = repository,
    queue: PrepareParts = prepare,
    addTo: TapeId? = null,
  ): VideoGridModel =
    VideoGridModel(
      addTo,
      DefaultVideoPager(library),
      shelf,
      FakeShelveVideo(adding),
      LibraryVideos(thumbnails, downloads),
      VideoMatch(identity),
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
      settings,
      TapePlayerFactory {
        FakeTapePlayer(duration = 1.minutes).also { it.loadError = loadError }.also(players::add)
      },
      prober,
      FakeRecordedDateReader(),
      CannotPlayReports(reporter, FailureDetails(), crashReports, Dispatchers.Unconfined),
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

  /**
   * Taps [video] and tapes it from the preview sheet, as a tap alone did before the sheet.
   */
  protected fun TestScope.tap(
    model: VideoGridModel,
    video: DeviceVideoId,
  ) {
    model.open(video)
    runCurrent()
    model.tapePreview()
  }

  /**
   * Confirms the picks and, without a tape to add to, tapes them from the preview sheet.
   */
  protected fun TestScope.confirmAndTape(model: VideoGridModel) {
    model.confirm()
    runCurrent()
    model.tapePreview()
  }

  /**
   * Hands the grid what the system picker brought and tapes it from the preview sheet when one opens.
   */
  protected fun TestScope.browseAndTape(
    model: VideoGridModel,
    videos: List<VideoRef>,
    fromShelf: Boolean = false,
  ) {
    model.browsed(videos, fromShelf)
    runCurrent()
    model.tapePreview()
  }

  protected fun TestScope.pick(
    model: VideoGridModel,
    vararg indices: Int,
  ) {
    indices.forEach { model.toggle(id(it)) }
    runCurrent()
  }

  protected suspend fun tapeOfVideos(vararg indices: Int): Tape {
    val first = repository.addVideo(fake.videos[indices.first()].video, 1.minutes)
    addParts(first, indices.drop(1).map { fake.videos[it].video })
    return repository.current.single { it.id == first.id }
  }

  protected companion object {
  }
}
