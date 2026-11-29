package com.pocketvcr.app

import com.pocketvcr.core.data.analytics.AnalyticsIds
import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.analytics.FakeAnalyticsRun
import com.pocketvcr.core.data.analytics.FakeUsageCounts
import com.pocketvcr.core.data.config.FakeRemoteConfigRepository
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.membership.FakeStandingOverride
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.domain.analytics.AppOpenedTracker
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.domain.tape.prepare.FakePrepareParts
import com.pocketvcr.core.domain.tape.shelf.ShelfUpkeep
import com.pocketvcr.core.model.membership.StandingPreset
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.settings.SoundSet
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.crash.FakeCrashReporter
import com.pocketvcr.core.platform.launch.LaunchSwitches
import com.pocketvcr.core.platform.sound.FakeSoundEffects
import com.pocketvcr.core.platform.sound.SoundCall
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import com.pocketvcr.core.platform.storage.RecordedBackup
import com.pocketvcr.testing.SetClock
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class AppStartupTest {
  private val built = mutableListOf<String>()
  private val membership = FakeMembershipRepository()
  private val standingOverride = FakeStandingOverride()
  private val remoteConfig = FakeRemoteConfigRepository()
  private val analyticsRun = FakeAnalyticsRun()
  private val shelfUpkeep = RecordedShelfUpkeep()
  private val sounds = FakeSoundEffects()
  private val settings = FakeSettingsRepository(AppSettings())

  // 2026-11-28 in UTC.
  private val clock = SetClock(Instant.parse("2026-11-28T12:00:00Z"))

  private fun <T> built(
    name: String,
    service: () -> T,
  ): Lazy<T> =
    lazy {
      built += name
      service()
    }

  private fun TestScope.startup() =
    AppStartup(
      crashReporter = built("crashReporter") { FakeCrashReporter() },
      membership = built("membership") { membership },
      analyticsRun = built("analyticsRun") { analyticsRun },
      reviewPrompter = built("reviewPrompter") { FakeReviewPrompter() },
      standingOverride = built("standingOverride") { standingOverride },
      remoteConfig = built("remoteConfig") { remoteConfig },
      appOpened =
        built("appOpened") {
          AppOpenedTracker(
            backgroundScope,
            FakeAppForeground(),
            FakeAnalytics(),
            FakeUsageCounts(available = false),
            AnalyticsIds(MemoryPersistedFactory(), RecordedBackup()),
            FakeRemoteConfigRepository(),
            FakeTapeRepository(),
            settings,
            clock,
          )
        },
      prepareParts = built("prepareParts") { FakePrepareParts() },
      shelfUpkeep = built("shelfUpkeep") { shelfUpkeep },
      soundEffects = built("soundEffects") { sounds },
      settings = built("settings") { settings },
      clock = clock,
      timeZone = TimeZone.UTC,
    )

  private fun TestScope.started(switches: LaunchSwitches = LaunchSwitches()) {
    val startup = startup()
    backgroundScope.launch { startup.start(switches) }
    runCurrent()
  }

  @Test
  fun start_buildsEachService_inTheOrderItStarts() =
    runTest {
      started()

      assertEquals(
        listOf(
          "crashReporter",
          "membership",
          "analyticsRun",
          "reviewPrompter",
          "remoteConfig",
          "appOpened",
          "prepareParts",
          "shelfUpkeep",
          "soundEffects",
          "settings",
        ),
        built,
      )
      assertEquals(1, membership.starts)
      assertEquals(1, remoteConfig.starts)
      assertEquals(1, analyticsRun.starts)
      assertEquals(1, shelfUpkeep.starts)
      assertEquals(listOf(SoundCall.Prepared, SoundCall.Used(SoundSet.Rental)), sounds.calls)
    }

  @Test
  fun start_leavesTheStandingAlone_unlessEverythingIsOwned() =
    runTest {
      started()

      assertNull(standingOverride.standing.value)
    }

  @Test
  fun start_withEverythingOwned_setsTheOwnerFromTheInjectedClock() =
    runTest {
      started(LaunchSwitches(ownsEverything = true))

      assertEquals(StandingPreset.Owner.standing(LocalDate(2026, 11, 28)), standingOverride.standing.value)
      assertTrue(
        built.indexOf("standingOverride") in built.indexOf("reviewPrompter")..built.indexOf("appOpened"),
        "built in this order: $built",
      )
    }

  @Test
  fun theDecksSounds_followTheChosenSet_onlyWhenItChanges() =
    runTest {
      started()

      settings.update { it.copy(soundSet = SoundSet.Rental) }
      runCurrent()
      settings.update { it.copy(soundSet = SoundSet.Combo) }
      runCurrent()

      assertEquals(
        listOf(SoundCall.Prepared, SoundCall.Used(SoundSet.Rental), SoundCall.Used(SoundSet.Combo)),
        sounds.calls,
      )
    }

  private class RecordedShelfUpkeep : ShelfUpkeep {
    var starts = 0

    override fun start() {
      starts++
    }
  }
}
