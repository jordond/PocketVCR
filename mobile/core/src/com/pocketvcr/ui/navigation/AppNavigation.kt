package com.pocketvcr.ui.navigation

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.feature.membership.ui.gate.GateHost
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.locals.LocalAnalytics
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.locals.LocalWindowClass
import com.pocketvcr.ui.navigation.ScreenTransitions.back
import com.pocketvcr.ui.navigation.ScreenTransitions.forward
import com.pocketvcr.ui.theme.Ground
import kotlinx.serialization.modules.SerializersModule

/**
 * The navigation host. Each entry has its own ViewModel store, so a screen's Model lives exactly
 * as long as its place on the back stack.
 */
@Composable
internal fun AppNavigation(
  navigations: List<FeatureNavigation>,
  startRoute: NavKey,
  modifier: Modifier = Modifier,
  featuresChooseStart: Boolean = true,
  frame: AppFrame = NoFrame,
) {
  val start by produceState<NavKey?>(null, navigations, startRoute, featuresChooseStart) {
    value = if (featuresChooseStart) navigations.chooseStartRoute(startRoute) else startRoute
  }
  val known = start
  if (known == null) {
    // The shelf's ground, which the Android window and splash screen are too, so the launch shows
    // one colour until the first screen draws.
    Ground(Ground.Aisle, modifier.fillMaxSize()) {}
    return
  }
  NavigationHost(navigations, known, frame, modifier)
}

@Composable
private fun NavigationHost(
  navigations: List<FeatureNavigation>,
  startRoute: NavKey,
  frame: AppFrame,
  modifier: Modifier,
) {
  val config =
    remember(navigations) {
      SavedStateConfiguration { serializersModule = navigations.serializersModule() }
    }
  val backStack = rememberNavBackStack(config, startRoute)
  val navigator = remember(backStack, navigations) { DefaultAppNavigator(backStack, navigations) }
  val reducedMotion = LocalReducedMotion.current
  val twoPane = LocalWindowClass.current.twoPane
  val scenes = remember(twoPane) { listOf(SplitPaneStrategy(twoPane)) }
  LaunchedEffect(navigator, twoPane) { navigator.windowChanged(twoPane) }
  val analytics = LocalAnalytics.current
  // The screen on top, by its kind alone. A route that is not counted leaves the last one standing.
  val screen = screenOf(backStack.lastOrNull())
  LaunchedEffect(screen) { screen?.let { analytics.track(AnalyticsEvent.ScreenView(it)) } }

  CompositionLocalProvider(LocalAppNavigator provides navigator) {
    // An entry that is in the scene before and the scene after, as Settings is when the window
    // gains or loses its second pane, travels to its new bounds in this scope.
    SharedTransitionLayout(modifier) {
      frame(backStack.lastOrNull()) {
        GateHost(screen = screen) {
          NavDisplay(
            backStack = backStack,
            modifier = Modifier.fillMaxSize(),
            onBack = navigator::back,
            transitionSpec = { forward(reducedMotion) },
            popTransitionSpec = { back(reducedMotion) },
            predictivePopTransitionSpec = { back(reducedMotion) },
            entryDecorators =
              listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
              ),
            sceneStrategies = scenes,
            sharedTransitionScope = this,
            entryProvider = navigator.entries,
          )
        }
      }
      TapingHost(navigator.taping)
    }
  }
}

internal fun Collection<FeatureNavigation>.serializersModule(): SerializersModule =
  SerializersModule { forEach { include(it.serializersModule) } }
