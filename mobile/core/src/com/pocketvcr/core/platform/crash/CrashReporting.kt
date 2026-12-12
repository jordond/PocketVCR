package com.pocketvcr.core.platform.crash

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.crash.CrashConfig
import com.pocketvcr.core.model.crash.MediaFailure
import com.pocketvcr.core.model.store.AppUserId
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/**
 * An object, not graph-made, because it starts at launch before the graph exists.
 */
internal expect fun platformCrashReporter(): CrashReporter

@BindingContainer
@ContributesTo(AppScope::class)
internal object CrashReporterBindings {
  /**
   * The reporter takes from it and Filmstrip fills it.
   */
  @Provides
  @SingleIn(AppScope::class)
  fun provideFailureDetails(): FailureDetails = FailureDetails()

  @Provides
  fun provideCrashReporter(details: FailureDetails): CrashReporter =
    DetailedCrashReporter(platformCrashReporter(), details)

  @Provides
  fun provideCrashReports(): CrashReports = CrashLaunch
}

internal object NoCrashReporter : CrashReporter {
  override fun start(config: CrashConfig) = Unit

  override fun stop() = Unit

  override fun setUser(id: AppUserId?) = Unit

  override fun captureFailure(failure: MediaFailure) = Unit

  override fun captureReport(failure: MediaFailure) = Unit

  override fun sendTest() = Unit
}
