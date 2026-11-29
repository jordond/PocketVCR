package com.pocketvcr.core.data.analytics

import com.pocketvcr.core.data.config.ApiServer
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.platform.analytics.platformAnalytics
import com.pocketvcr.core.platform.app.AppForeground
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.app.AppLocale
import com.pocketvcr.core.platform.storage.BackupExclusion
import com.pocketvcr.core.platform.storage.PersistedFactory
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlin.time.Clock

@BindingContainer
@ContributesTo(AppScope::class)
internal object AnalyticsBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideAnalyticsIds(
    persisted: PersistedFactory,
    backup: BackupExclusion,
  ): AnalyticsIds = AnalyticsIds(persisted, backup)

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
    server: ApiServer,
    @IoDispatcher io: CoroutineDispatcher,
  ): AnalyticsRun {
    // A build given no server counts nothing. A development build may still be pointed at one.
    if (!server.available && server.builtIn == null) return NoAnalyticsRun
    val platform = platformAnalytics(server::address) ?: return NoAnalyticsRun
    return AnalyticsPipeline(
      scope = scope,
      // Uses the file-work dispatcher, since the pipeline reads and writes the queue.
      dispatcher = io.limitedParallelism(1),
      clock = clock,
      settings = settings,
      membership = membership,
      foreground = foreground,
      appInfo = appInfo,
      locale = locale,
      ids = ids,
      segments = FileQueueSegments(platform.files, platform.cacheDirectory / UsageQueueDirectory),
      sender = platform.sender,
      facts = platform.facts,
    )
  }

  @Provides
  fun provideAnalytics(run: AnalyticsRun): Analytics = run

  @Provides
  fun provideUsageCounts(run: AnalyticsRun): UsageCounts = run
}
