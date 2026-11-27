package com.pocketvcr.core.platform.analytics

import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.CountBucket
import com.pocketvcr.core.domain.analytics.DaysBucket
import com.pocketvcr.core.domain.analytics.FakeAnalytics
import com.pocketvcr.core.domain.analytics.FakeUsageCounts
import com.pocketvcr.core.domain.config.Assignment
import com.pocketvcr.core.domain.config.FakeRemoteConfigRepository
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.store.MemoryStoreFactory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class AppOpenedTrackerTest {
  private val analytics = FakeAnalytics()
  private val foreground = FakeAppForeground()
  private val usageCounts = FakeUsageCounts()
  private val config = FakeRemoteConfigRepository()
  private val tapes = FakeTapeRepository()
  private val backup = RecordedBackup()
  private val ids = AnalyticsIds(MemoryStoreFactory(), backup)
  private val settings = FakeSettingsRepository(AppSettings(usageCountsNoticeShown = true))
  private var now = Instant.fromEpochMilliseconds(1_795_000_000_000)
  private val clock =
    object : Clock {
      override fun now(): Instant = now
    }

  private fun TestScope.started(counts: FakeUsageCounts = usageCounts) =
    AppOpenedTracker(backgroundScope, foreground, analytics, counts, ids, config, tapes, settings, clock)
      .also {
        it.start()
        runCurrent()
      }

  private val opened get() = analytics.all<AnalyticsEvent.AppOpened>()

  @Test
  fun arriving_theFirstTime_isAColdStart_andEachReturnAWarmOne() =
    runTest {
      started()
      assertTrue(opened.isEmpty())

      foreground.arrive()
      runCurrent()
      foreground.leave()
      foreground.arrive()
      runCurrent()

      assertEquals(listOf(true, false), opened.map { it.cold })
    }

  @Test
  fun appOpened_carriesTheArms_theShelfAndTheDaysSinceTheFirstOpen_asBuckets() =
    runTest {
      config.config.value = RemoteConfig(experiments = listOf(Assignment("shelf-button", "flyer")))
      tapes.addVideo(VideoRef.File("a.mp4"), 1.minutes)
      tapes.addVideo(VideoRef.File("b.mp4"), 1.minutes)
      started()

      foreground.arrive()
      runCurrent()
      now += 3.days
      foreground.leave()
      foreground.arrive()
      runCurrent()

      assertEquals(
        listOf(
          AnalyticsEvent.AppOpened(cold = true, DaysBucket.Today, mapOf("shelf-button" to "flyer"), CountBucket.Few),
          AnalyticsEvent.AppOpened(
            cold = false,
            DaysBucket.UnderAWeek,
            mapOf("shelf-button" to "flyer"),
            CountBucket.Few,
          ),
        ),
        opened,
      )
    }

  @Test
  fun appOpened_beforeTheNotice_isDayNought_andWritesNothing() =
    runTest {
      settings.settings.value = AppSettings()
      started()

      foreground.arrive()
      runCurrent()

      assertEquals(DaysBucket.Today, opened.single().daysSinceFirstOpen)
      assertTrue(backup.excluded.isEmpty())
    }

  @Test
  fun arriving_withTheSwitchOff_recordsNothing() =
    runTest {
      settings.settings.value = AppSettings(usageCounts = false, usageCountsNoticeShown = true)
      started()

      foreground.arrive()
      runCurrent()

      assertTrue(opened.isEmpty())
    }

  @Test
  fun start_whereNothingIsCounted_watchesNothing() =
    runTest {
      started(FakeUsageCounts(available = false))

      foreground.arrive()
      runCurrent()

      assertTrue(opened.isEmpty())
    }
}
