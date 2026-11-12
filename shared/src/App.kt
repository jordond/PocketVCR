package app.bekindrewind

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import app.bekindrewind.di.appGraph
import app.bekindrewind.feature.library.navigation.ShelfRoute
import app.bekindrewind.ui.navigation.AppNavigation
import app.bekindrewind.ui.theme.Theme
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import org.jetbrains.compose.reload.DevelopmentEntryPoint

@Composable
@Preview
@DevelopmentEntryPoint
fun App() {
  val graph = remember { appGraph() }
  val navigations = remember(graph) { graph.navigations.toList() }

  CompositionLocalProvider(LocalMetroViewModelFactory provides graph.metroViewModelFactory) {
    Theme {
      AppNavigation(navigations = navigations, startRoute = ShelfRoute)
    }
  }
}
