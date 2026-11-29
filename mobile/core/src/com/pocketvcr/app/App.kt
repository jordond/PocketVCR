package com.pocketvcr.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.LifecycleStartEffect
import com.pocketvcr.app.di.appGraph
import com.pocketvcr.core.platform.launch.LaunchSwitches
import com.pocketvcr.core.platform.review.RatingDialogEffect
import com.pocketvcr.designsystem.motion.LocalMotionFrozen
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.motion.MotionClockProvider
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.window.rememberWindowClass
import com.pocketvcr.navigation.Route
import com.pocketvcr.navigation.ShelfRoute
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.hardware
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
) = AppRoot(switches, modifier)

/**
 * Opens on [startRoute] unless [featuresChooseStart] lets a feature choose first, as the intro does on a first
 * launch. The web app opens on its counter with no intro, inside its [frame]. Phones and desktop open on the
 * shelf with none.
 */
@Composable
internal fun AppRoot(
  switches: LaunchSwitches,
  modifier: Modifier = Modifier,
  startRoute: Route = ShelfRoute,
  featuresChooseStart: Boolean = true,
  frame: AppFrame = NoFrame,
) {
  val graph = remember { appGraph() }
  val navigations = remember(graph) { graph.navigations.toList() }

  val reducedMotion by graph.reducedMotion.enabled.collectAsState()
  val settings by graph.settings.settings.collectAsState()
  LaunchedEffect(graph) { graph.appStartup.start(switches) }

  LifecycleStartEffect(graph) {
    graph.appShown.shown()
    onStopOrDispose { graph.appShown.hidden() }
  }
  // Asked from the root, so a request made as the export screen leaves still reaches the store.
  RatingDialogEffect(graph.reviewPrompter.requests, graph.reviewPrompter::onAsked)

  CompositionLocalProvider(
    LocalMetroViewModelFactory provides graph.metroViewModelFactory,
    LocalReducedMotion provides reducedMotion,
    LocalMotionFrozen provides switches.automation,
    LocalHardwareSet provides settings.deckStyle.hardware,
  ) {
    MotionClockProvider {
      Theme(window = rememberWindowClass()) {
        AppNavigation(
          navigations = navigations,
          startRoute = startRoute,
          modifier = modifier,
          featuresChooseStart = featuresChooseStart,
          frame = frame,
          analytics = graph.analytics,
        )
      }
    }
  }
}
