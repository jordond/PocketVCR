package com.pocketvcr.core.domain.analytics

import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.analytics.AnalyticsIds
import com.pocketvcr.core.data.analytics.UsageCounts
import com.pocketvcr.core.data.config.RemoteConfigRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.CountBucket
import com.pocketvcr.core.model.analytics.DaysBucket
import com.pocketvcr.core.platform.app.AppForeground
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Records `app_opened` each time the app comes to the front: the first showing since launch is a cold start and every
 * return a warm one. It carries the experiments' arms, the denominator of an experiment's results, and how many tapes
 * are on the shelf, as a bucket. Nothing is read where nothing is counted.
 */
@SingleIn(AppScope::class)
@Inject
internal class AppOpenedTracker(
  private val scope: CoroutineScope,
  private val foreground: AppForeground,
  private val analytics: Analytics,
  private val usageCounts: UsageCounts,
  private val ids: AnalyticsIds,
  private val config: RemoteConfigRepository,
  private val tapes: TapeRepository,
  private val settings: SettingsRepository,
  private val clock: Clock,
) {
  private var started = false

  fun start() {
    if (started || !usageCounts.available) return
    started = true
    scope.launch {
      var cold = true
      foreground.arrivals.filter { it > 0 }.collect {
        // Reads the stored settings, since at launch the in-memory ones are the defaults until the read finishes.
        val stored = settings.stored()
        if (stored.usageCounts) record(cold, noticed = stored.usageCountsNoticeShown)
        cold = false
      }
    }
  }

  private suspend fun record(
    cold: Boolean,
    noticed: Boolean,
  ) {
    val today = clock.now().toEpochMilliseconds() / 1.days.inWholeMilliseconds
    // Nothing is written before the notice has been shown, and an install that has not seen it is on its first day
    // anyway. The day is kept from the first open after it.
    val firstOpen = if (noticed) ids.firstOpenDay(today) else today
    analytics.track(
      AnalyticsEvent.AppOpened(
        cold = cold,
        daysSinceFirstOpen = DaysBucket.of((today - firstOpen).toInt()),
        arms =
          config.config.value
            ?.experiments
            .orEmpty()
            .associate { it.key to it.variant },
        tapesOnShelf = CountBucket.of(tapes.tapes.first().size),
      ),
    )
  }
}
