package com.pocketvcr.core.domain.analytics

import com.pocketvcr.core.data.analytics.AnalyticsIds
import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.analytics.FakeUsageCounts
import com.pocketvcr.core.data.config.FakeRemoteConfigRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.CountBucket
import com.pocketvcr.core.model.analytics.DaysBucket
import com.pocketvcr.core.model.config.Assignment
import com.pocketvcr.core.model.config.ExperimentKey
import com.pocketvcr.core.model.config.ExperimentVariant
import com.pocketvcr.core.model.config.RemoteConfig
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import com.pocketvcr.core.platform.storage.RecordedBackup
import com.pocketvcr.testing.SetClock
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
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
  private val ids = AnalyticsIds(MemoryPersistedFactory(), backup)
  private val settings = FakeSettingsRepository(AppSettings(usageCountsNoticeShown = true))
  private val clock = SetClock(Instant.fromEpochMilliseconds(1_795_000_000_000))

  private fun TestScope.started(counts: FakeUsageCounts = usageCounts) =
    AppOpenedTracker(backgroundScope, foreground, analytics, counts, ids, config, tapes, settings, clock)
      .also {
        it.start()
        runCurrent()
      }

  private val opened get() = analytics.all<AnalyticsEvent.AppOpened>()

  @Test
  fun arriving_theFirstTime_isAColdStartAndEachReturnAWarmOne() =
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
  fun appOpened_carriesTheArmsTheShelfAndTheDaysSinceTheFirstOpenAsBuckets() =
    runTest {
      config.config.value =
        RemoteConfig(experiments = listOf(Assignment(ExperimentKey("shelf-button"), ExperimentVariant("flyer"))))
      tapes.addVideo(VideoRef.File("a.mp4"), 1.minutes)
      tapes.addVideo(VideoRef.File("b.mp4"), 1.minutes)
      started()

      foreground.arrive()
      runCurrent()
      clock.now += 3.days
      foreground.leave()
      foreground.arrive()
      runCurrent()

      assertEquals(
        listOf(
          AnalyticsEvent.AppOpened(
            cold = true,
            DaysBucket.Today,
            mapOf(ExperimentKey("shelf-button") to ExperimentVariant("flyer")),
            CountBucket.Few,
          ),
          AnalyticsEvent.AppOpened(
            cold = false,
            DaysBucket.UnderAWeek,
            mapOf(ExperimentKey("shelf-button") to ExperimentVariant("flyer")),
            CountBucket.Few,
          ),
        ),
        opened,
      )
    }

  @Test
  fun appOpened_beforeTheNotice_isDayNoughtAndWritesNothing() =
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
