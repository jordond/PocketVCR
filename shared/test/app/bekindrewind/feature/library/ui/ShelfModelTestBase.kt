package app.bekindrewind.feature.library.ui

import androidx.compose.ui.unit.IntSize
import app.bekindrewind.core.domain.export.FakeExportSession
import app.bekindrewind.core.domain.library.LibraryAccess
import app.bekindrewind.core.domain.settings.FakeSettingsRepository
import app.bekindrewind.core.domain.tape.FakeTapeRepository
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.FakeVideoAccess
import app.bekindrewind.core.platform.files.FakeVideoDownloads
import app.bekindrewind.core.platform.files.FakeVideoIdentity
import app.bekindrewind.core.platform.files.FakeVideoLibrary
import app.bekindrewind.core.platform.media.FakeLabelPictures
import app.bekindrewind.core.platform.media.FakeRecordedDateReader
import app.bekindrewind.core.platform.media.FakeVideoProber
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.feature.library.domain.DefaultAddTape
import app.bekindrewind.feature.library.ui.ShelfModel.Event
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

@OptIn(ExperimentalCoroutinesApi::class)
internal abstract class ShelfModelTestBase {
  internal val video = VideoRef.File("holiday.mp4")
  internal val otherVideo = VideoRef.Uri("content://videos/2")
  internal val length = 3.minutes
  internal val playable =
    ProbeOutcome.Playable(VideoInfo(duration = length, displaySize = IntSize(1920, 1080), frameRate = 30f))

  internal val dispatcher = StandardTestDispatcher()
  internal val repository = FakeTapeRepository()
  internal val prober = FakeVideoProber(playable)
  internal val labels = FakeLabelPictures()
  internal val exports = FakeExportSession()
  internal val access = FakeVideoAccess()
  internal val settings = FakeSettingsRepository()
  internal val reader = FakeRecordedDateReader()
  internal val library = FakeVideoLibrary(access = LibraryAccess.PickerOnly)
  internal val addTape = DefaultAddTape(repository, prober, reader, FakeVideoIdentity(), FakeVideoDownloads())

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  internal fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  internal fun TestScope.model(): ShelfModel =
    ShelfModel(repository, addTape, labels, access, settings, exports, reader, library).also {
      runCurrent()
    }

  internal fun TestScope.eventsOf(model: ShelfModel): List<Event> {
    val events = mutableListOf<Event>()
    backgroundScope.launch { model.events.collect { events += it } }
    return events
  }
}
