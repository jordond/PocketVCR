package app.bekindrewind.di

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.platform.motion.ReducedMotion
import app.bekindrewind.core.platform.sound.SoundEffects
import app.bekindrewind.ui.navigation.FeatureNavigation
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
}

private val sharedAppGraph: AppGraph by lazy { createGraph<AppGraph>() }

internal fun appGraph(): AppGraph = sharedAppGraph
