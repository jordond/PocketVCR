package com.pocketvcr.core.platform.analytics

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.UsageCounts
import com.pocketvcr.core.domain.config.ConfigServer
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.app.AppLocale
import com.pocketvcr.core.platform.store.StoreBackup
import com.pocketvcr.core.platform.store.StoreFactory
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlin.time.Clock

/** What a platform brings to the pipeline: where the queue is kept, how a batch is sent, and what the device is. */
internal class AnalyticsParts(
  val segments: Segments,
  val sender: EventSender,
  val facts: DeviceFacts,
)

/** The parts on android and ios. Null on desktop and web, which count nothing. */
internal expect fun platformAnalyticsParts(server: ConfigServer): AnalyticsParts?

@BindingContainer
@ContributesTo(AppScope::class)
internal object AnalyticsModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideAnalyticsIds(
    stores: StoreFactory,
    backup: StoreBackup,
  ): AnalyticsIds = AnalyticsIds(stores, backup)

  @Suppress("LongParameterList")
  @Provides
  @SingleIn(AppScope::class)
  fun provideAnalyticsRun(
    scope: CoroutineScope,
    clock: Clock,
    settings: SettingsRepository,
    membership: MembershipRepository,
    foreground: AppForeground,
    appInfo: AppInfo,
    locale: AppLocale,
    ids: AnalyticsIds,
    server: ConfigServer,
    @IoDispatcher io: CoroutineDispatcher,
  ): AnalyticsRun {
    val parts = platformAnalyticsParts(server) ?: return NoAnalyticsRun
    return AnalyticsPipeline(
      scope = scope,
      // One thing at a time, so nothing in the pipeline is concurrent with itself, and on the
      // dispatcher for file work, since it reads and writes the queue.
      dispatcher = io.limitedParallelism(1),
      clock = clock,
      settings = settings,
      membership = membership,
      foreground = foreground,
      appInfo = appInfo,
      locale = locale,
      ids = ids,
      segments = parts.segments,
      sender = parts.sender,
      facts = parts.facts,
    )
  }

  @Provides
  fun provideAnalytics(run: AnalyticsRun): Analytics = run

  @Provides
  fun provideUsageCounts(run: AnalyticsRun): UsageCounts = run
}
