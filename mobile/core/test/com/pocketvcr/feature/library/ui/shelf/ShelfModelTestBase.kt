package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.analytics.FakeUsageCounts
import com.pocketvcr.core.data.config.FakeRemoteConfigRepository
import com.pocketvcr.core.data.config.FakeStoreDisplayRepository
import com.pocketvcr.core.data.config.StoreDisplayRepository
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.FakeShelfNotices
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideosOnOffer
import com.pocketvcr.core.domain.config.DefaultReadDisplay
import com.pocketvcr.core.domain.crash.CannotPlayReports
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.library.DefaultLibraryWatch
import com.pocketvcr.core.domain.tape.DefaultReplaceVideo
import com.pocketvcr.core.domain.tape.add.DefaultAddTape
import com.pocketvcr.core.domain.tape.add.FakeShelveVideo
import com.pocketvcr.core.domain.tape.add.NewPartReader
import com.pocketvcr.core.domain.tape.add.ShelveVideo
import com.pocketvcr.core.domain.tape.play.DefaultTapeAvailability
import com.pocketvcr.core.domain.tape.prepare.FakePrepareParts
import com.pocketvcr.core.domain.tape.shelf.DefaultTapeRemovals
import com.pocketvcr.core.domain.tape.shelf.TapeRemovals
import com.pocketvcr.core.domain.tape.sleeve.FakeTapeLabels
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.crash.FailureDetails
import com.pocketvcr.core.platform.crash.FakeCrashReporter
import com.pocketvcr.core.platform.crash.FakeCrashReports
import com.pocketvcr.core.platform.library.FakeVideoLibrary
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.copies.FakeTapeCopies
import com.pocketvcr.core.platform.media.metadata.FakeRecordedDateReader
import com.pocketvcr.core.platform.media.pictures.FakePartPictures
import com.pocketvcr.core.platform.video.FakeVideoAccess
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.core.platform.video.FakeVideoIdentity
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.SetClock
import com.pocketvcr.testing.playable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal abstract class ShelfModelTestBase : ModelTest() {
  internal val video = VideoRef.File("holiday.mp4")
  internal val otherVideo = VideoRef.Uri("content://videos/2")
  internal val length = 3.minutes
  internal val playable =
    playable(length)

  internal val repository = FakeTapeRepository()
  internal val reporter = FakeCrashReporter()
  internal val crashReports = FakeCrashReports()
  internal val prober = FakeVideoProber(playable)
  internal val labels = FakeTapeLabels()
  internal val exports = FakeExportSession()
  internal val access = FakeVideoAccess()
  internal val copies = FakeTapeCopies()
  internal val settings = FakeSettingsRepository()
  internal val reader = FakeRecordedDateReader()
  internal val library = FakeVideoLibrary(access = LibraryAccess.PickerOnly)
  internal val membership = FakeMembershipRepository(Standing(hasCard = true))
  internal val prepare = FakePrepareParts()
  internal val notices = FakeShelfNotices()
  internal val remoteConfig = FakeRemoteConfigRepository()
  internal val storeDisplay = FakeStoreDisplayRepository()
  internal val clock = SetClock(ShelfNow)

  /**
   * Is not available, as on desktop and web, so the shelf says no notice unless a test makes it so.
   */
  internal var usageCounts = FakeUsageCounts(available = false)
  internal val analytics = FakeAnalytics()
  internal val addTape =
    DefaultAddTape(
      repository,
      NewPartReader(prober, reader, FakeVideoDownloads()),
      FakeVideoIdentity(),
      membership,
      settings,
    )

  internal val partPictures = FakePartPictures()

  private fun TestScope.replaceVideo(tapes: TapeRepository) =
    DefaultReplaceVideo(
      tapes,
      NewPartReader(prober, reader, FakeVideoDownloads()),
      FakeVideoIdentity(),
      prepare,
      labels,
      partPictures,
      backgroundScope,
      VideosOnOffer(),
    )

  internal fun TestScope.model(
    membership: MembershipRepository = this@ShelfModelTestBase.membership,
    shelveVideo: ShelveVideo = FakeShelveVideo(addTape),
    settings: SettingsRepository = this@ShelfModelTestBase.settings,
    removals: TapeRemovals = DefaultTapeRemovals(repository, backgroundScope, VideosOnOffer()),
    storeDisplay: StoreDisplayRepository = this@ShelfModelTestBase.storeDisplay,
    tapes: TapeRepository = repository,
  ): ShelfModel {
    val watch = DefaultLibraryWatch(library)
    val readDisplay = DefaultReadDisplay(remoteConfig, storeDisplay, membership, clock)
    return ShelfModel(
      repository,
      settings,
      exports,
      membership,
      prepare,
      notices,
      removals,
      usageCounts,
      analytics,
      ShelfAdds(shelveVideo, watch, analytics),
      { scope -> LabelPictureCache(scope, labels) },
      { scope, sayFailed -> ShelfStorePresence(scope, sayFailed, readDisplay, storeDisplay, analytics) },
      { scope, tapes -> ShelfLosses(scope, tapes, DefaultTapeAvailability(access, copies), watch) },
      CannotPlayReports(reporter, FailureDetails(), crashReports, Dispatchers.Unconfined),
      replaceVideo(tapes),
    ).also {
      runCurrent()
    }
  }
}

internal val ShelfNow: Instant = Instant.parse("2026-11-21T12:00:00Z")
