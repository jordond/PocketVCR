package com.pocketvcr.di

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.crash.CrashReporter
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.StandingOverride
import com.pocketvcr.core.domain.review.ReviewPrompter
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.tape.PrepareParts
import com.pocketvcr.core.domain.tape.ShelfUpkeep
import com.pocketvcr.core.platform.analytics.AnalyticsRun
import com.pocketvcr.core.platform.analytics.AppOpenedTracker
import com.pocketvcr.core.platform.app.AppShown
import com.pocketvcr.core.platform.motion.ReducedMotion
import com.pocketvcr.core.platform.sound.SoundEffects
import com.pocketvcr.ui.navigation.FeatureNavigation
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.createGraph
import dev.zacsweers.metrox.viewmodel.ViewModelGraph

@SingleIn(AppScope::class)
@DependencyGraph(AppScope::class)
internal interface AppGraph : ViewModelGraph {
  val navigations: Set<FeatureNavigation>
  val reducedMotion: ReducedMotion
  val soundEffects: SoundEffects
  val settings: SettingsRepository
  val membership: MembershipRepository
  val standingOverride: StandingOverride
  val prepareParts: PrepareParts
  val shelfUpkeep: ShelfUpkeep
  val appShown: AppShown
  val crashReporter: CrashReporter
  val analytics: Analytics
  val analyticsRun: AnalyticsRun
  val appOpened: AppOpenedTracker
  val reviewPrompter: ReviewPrompter
}

private val sharedAppGraph: AppGraph by lazy { createGraph<AppGraph>() }

internal fun appGraph(): AppGraph = sharedAppGraph
