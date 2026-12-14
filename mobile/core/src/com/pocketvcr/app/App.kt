package com.pocketvcr.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.LifecycleStartEffect
import com.pocketvcr.app.di.appGraph
import com.pocketvcr.core.platform.launch.LaunchSwitches
import com.pocketvcr.core.platform.review.RatingDialogEffect
import com.pocketvcr.designsystem.motion.LocalMotionFrozen
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.motion.MotionClockProvider
import com.pocketvcr.designsystem.theme.LocalHoliday
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.window.rememberWindowClass
import com.pocketvcr.navigation.Route
import com.pocketvcr.navigation.ShelfRoute
import com.pocketvcr.ui.hardware.LocalHardwareSet
import com.pocketvcr.ui.hardware.hardware
import com.pocketvcr.ui.locals.LocalLaunchReady
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import org.jetbrains.compose.reload.DevelopmentEntryPoint

@Composable
@Preview
@DevelopmentEntryPoint
fun App() {
  App(LaunchSwitches())
}

/**
 * Calls [onLaunchReady] once, when the first screen has its content to show.
 */
@Composable
fun App(
  switches: LaunchSwitches,
  modifier: Modifier = Modifier,
  onLaunchReady: () -> Unit = {},
) = AppRoot(switches, modifier, onLaunchReady = onLaunchReady)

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
  onLaunchReady: () -> Unit = {},
) {
  val graph = remember { appGraph() }
  val navigations = remember(graph) { graph.navigations.toList() }

  val reducedMotion by graph.reducedMotion.enabled.collectAsState()
  val settings by graph.settings.settings.collectAsState()
  // Told before the first frame and read at once, so an automation run never draws the theme or lists the
  // Holidays group, not even in a screen's first state.
  val holidayTheme = remember(graph) { graph.holidayTheme.apply { setAutomation(switches.automation) } }
  val holiday by holidayTheme.shown.collectAsState()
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
    LocalHoliday provides (holiday && !switches.automation),
    LocalLaunchReady provides onceReady(onLaunchReady),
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

@Composable
private fun onceReady(onLaunchReady: () -> Unit): () -> Unit {
  val latest by rememberUpdatedState(onLaunchReady)
  return remember {
    var called = false
    {
      if (!called) {
        called = true
        latest()
      }
    }
  }
}
