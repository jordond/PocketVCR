package com.pocketvcr.app.di

import com.pocketvcr.app.AppStartup
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.holiday.HolidayTheme
import com.pocketvcr.core.domain.review.ReviewPrompter
import com.pocketvcr.core.platform.app.AppShown
import com.pocketvcr.core.platform.motion.ReducedMotion
import com.pocketvcr.navigation.FeatureNavigation
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.createGraph
import dev.zacsweers.metrox.viewmodel.ViewModelGraph

@SingleIn(AppScope::class)
@DependencyGraph(AppScope::class)
internal interface AppGraph : ViewModelGraph {
  val navigations: Set<FeatureNavigation>
  val reducedMotion: ReducedMotion
  val settings: SettingsRepository
  val appShown: AppShown
  val analytics: Analytics
  val reviewPrompter: ReviewPrompter
  val appStartup: AppStartup
  val holidayTheme: HolidayTheme
}

private val sharedAppGraph: AppGraph by lazy { createGraph<AppGraph>() }

internal fun appGraph(): AppGraph = sharedAppGraph
