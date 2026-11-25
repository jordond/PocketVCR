package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.crash.CrashConfig
import com.pocketvcr.core.domain.crash.CrashReporter
import com.pocketvcr.core.domain.crash.CrashReports
import com.pocketvcr.core.domain.crash.MediaFailure
import com.pocketvcr.core.domain.store.AppUserId
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/**
 * The one reporter of the process. It is an object rather than a graph-made instance because it
 * starts at launch, before the graph exists.
 */
internal expect fun platformCrashReporter(): CrashReporter

@BindingContainer
@ContributesTo(AppScope::class)
internal object CrashReporterModule {
  @Provides
  fun provideCrashReporter(): CrashReporter = platformCrashReporter()

  @Provides
  fun provideCrashReports(): CrashReports = CrashLaunch
}

/** Desktop and web send no reports. */
internal object NoCrashReporter : CrashReporter {
  override fun start(config: CrashConfig) = Unit

  override fun stop() = Unit

  override fun setUser(id: AppUserId?) = Unit

  override fun captureFailure(failure: MediaFailure) = Unit

  override fun sendTest() = Unit
}
