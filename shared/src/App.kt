package app.bekindrewind

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.bekindrewind.core.platform.launch.LaunchSwitches
import app.bekindrewind.di.appGraph
import app.bekindrewind.feature.library.navigation.ShelfRoute
import app.bekindrewind.ui.ktx.MotionClockProvider
import app.bekindrewind.ui.locals.LocalMotionFrozen
import app.bekindrewind.ui.locals.LocalReducedMotion
import app.bekindrewind.ui.navigation.AppNavigation
import app.bekindrewind.ui.theme.Theme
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
