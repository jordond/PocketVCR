package com.pocketvcr

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.core.platform.launch.LaunchSwitches
import com.pocketvcr.di.appGraph
import com.pocketvcr.feature.library.navigation.ShelfRoute
import com.pocketvcr.ui.ktx.MotionClockProvider
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.navigation.AppNavigation
import com.pocketvcr.ui.theme.Theme
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import org.jetbrains.compose.reload.DevelopmentEntryPoint

@Composable
@Preview
@DevelopmentEntryPoint
fun App() {
  App(LaunchSwitches())
}

@Composable
fun App(
  switches: LaunchSwitches,
  modifier: Modifier = Modifier,
) {
  val graph = remember { appGraph() }
  val navigations = remember(graph) { graph.navigations.toList() }

  val reducedMotion by graph.reducedMotion.enabled.collectAsState()
  LaunchedEffect(graph) { graph.soundEffects.prepare() }

  CompositionLocalProvider(
    LocalMetroViewModelFactory provides graph.metroViewModelFactory,
    LocalReducedMotion provides reducedMotion,
    LocalMotionFrozen provides switches.automation,
  ) {
    MotionClockProvider {
      Theme {
        AppNavigation(navigations = navigations, startRoute = ShelfRoute, modifier = modifier)
      }
    }
  }
}
