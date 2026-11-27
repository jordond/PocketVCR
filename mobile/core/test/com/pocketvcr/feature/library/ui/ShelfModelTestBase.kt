package com.pocketvcr.feature.library.ui

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.SetClock
import com.pocketvcr.core.domain.analytics.FakeAnalytics
import com.pocketvcr.core.domain.analytics.FakeUsageCounts
import com.pocketvcr.core.domain.config.FakeRemoteConfigRepository
import com.pocketvcr.core.domain.config.FakeStoreDisplayRepository
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.tape.FakePrepareParts
import com.pocketvcr.core.domain.tape.FakeShelfNotices
import com.pocketvcr.core.domain.tape.FakeShelveVideo
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.FakeVideoAccess
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.FakeVideoIdentity
import com.pocketvcr.core.platform.files.FakeVideoLibrary
import com.pocketvcr.core.platform.media.FakeRecordedDateReader
import com.pocketvcr.core.platform.media.FakeTapeLabels
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.feature.config.domain.DefaultReadDisplay
import com.pocketvcr.feature.library.domain.DefaultAddTape
import com.pocketvcr.feature.library.domain.DefaultLibraryWatch
import com.pocketvcr.feature.library.domain.DefaultTapeAvailability
import com.pocketvcr.feature.library.domain.DefaultTapeRemovals
import com.pocketvcr.feature.library.domain.NewPartReader
import com.pocketvcr.feature.library.ui.ShelfModel.Event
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
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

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
  internal val labels = FakeTapeLabels()
  internal val exports = FakeExportSession()
  internal val access = FakeVideoAccess()
  internal val settings = FakeSettingsRepository()
  internal val reader = FakeRecordedDateReader()
  internal val library = FakeVideoLibrary(access = LibraryAccess.PickerOnly)
  internal val membership = FakeMembershipRepository(Standing(hasCard = true))
  internal val prepare = FakePrepareParts()
  internal val notices = FakeShelfNotices()
  internal val remoteConfig = FakeRemoteConfigRepository()
  internal val storeDisplay = FakeStoreDisplayRepository()
  internal val clock = SetClock(FixedClock.Now)

  /** Not available, as on desktop and web, so the shelf says no notice unless a test makes it so. */
  internal var usageCounts = FakeUsageCounts(available = false)
  internal val analytics = FakeAnalytics()
  internal val addTape =
    DefaultAddTape(repository, NewPartReader(prober, reader, FakeVideoDownloads()), FakeVideoIdentity(), membership)

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  internal fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  internal fun TestScope.model(membership: MembershipRepository = this@ShelfModelTestBase.membership): ShelfModel =
    ShelfModel(
      repository,
      FakeShelveVideo(addTape),
      labels,
      DefaultTapeAvailability(access),
      settings,
      exports,
      DefaultLibraryWatch(library),
      membership,
      prepare,
      notices,
      DefaultTapeRemovals(repository, backgroundScope),
      DefaultReadDisplay(remoteConfig, storeDisplay, membership, clock),
      storeDisplay,
      usageCounts,
      analytics,
    ).also {
      runCurrent()
    }

  internal fun TestScope.eventsOf(model: ShelfModel): List<Event> {
    val events = mutableListOf<Event>()
    backgroundScope.launch { model.events.collect { events += it } }
    return events
  }
}

internal object FixedClock : Clock {
  val Now: Instant = Instant.parse("2026-11-21T12:00:00Z")

  override fun now(): Instant = Now
}
