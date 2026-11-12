package app.bekindrewind.di

import app.bekindrewind.core.di.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.createGraph
import dev.zacsweers.metrox.viewmodel.ViewModelGraph

@SingleIn(AppScope::class)
@DependencyGraph(AppScope::class)
internal interface AppGraph : ViewModelGraph

private val sharedAppGraph: AppGraph by lazy { createGraph<AppGraph>() }

internal fun appGraph(): AppGraph = sharedAppGraph
