package com.pocketvcr.app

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
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.pocketvcr.app.ScreenTransitions.back
import com.pocketvcr.app.ScreenTransitions.forward
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.window.LocalWindowClass
import com.pocketvcr.feature.membership.ui.gate.GateHost
import com.pocketvcr.navigation.FeatureNavigation
import com.pocketvcr.navigation.Route
import com.pocketvcr.navigation.ShelfRoute
import com.pocketvcr.navigation.chooseStartRoute
import com.pocketvcr.ui.locals.LocalLaunchReady
import com.pocketvcr.ui.locals.LocalPlayerOrigin
import com.pocketvcr.ui.locals.LocalTapingSession
import com.pocketvcr.ui.taping.TapingHost
import kotlinx.serialization.modules.SerializersModule

/**
 * Gives each entry its own ViewModel store, so a screen's Model lives exactly as long as its place on the
 * back stack.
 */
@Composable
internal fun AppNavigation(
  navigations: List<FeatureNavigation>,
  startRoute: Route,
  modifier: Modifier = Modifier,
  featuresChooseStart: Boolean = true,
  frame: AppFrame = NoFrame,
  analytics: Analytics = NoAnalytics,
) {
  val start by produceState<Route?>(null, navigations, startRoute, featuresChooseStart) {
    value = if (featuresChooseStart) navigations.chooseStartRoute(startRoute) else startRoute
  }
  val known = start
  if (known == null) {
    // The Android window and splash screen share this ground, so the launch shows one colour until the first
    // screen draws.
    GroundSurface(Ground.Aisle, modifier.fillMaxSize()) {}
    return
  }
  NavigationHost(navigations, known, frame, analytics, modifier)
}

@Composable
private fun NavigationHost(
  navigations: List<FeatureNavigation>,
  startRoute: Route,
  frame: AppFrame,
  analytics: Analytics,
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
  LaunchedEffect(navigator) { navigator.countScreenViews(analytics) }
  val screenOnTop = screenOf(backStack.lastOrNull() as? Route)
  // The shelf says when its tapes are read. Any other first screen, such as the intro or a restored stack,
  // has nothing to wait for.
  val launchReady = LocalLaunchReady.current
  LaunchedEffect(Unit) { if (backStack.lastOrNull() !is ShelfRoute) launchReady() }

  CompositionLocalProvider(
    LocalTapingSession provides navigator.taping,
    LocalPlayerOrigin provides navigator.playerOrigin,
  ) {
    // An entry in the scene before and after, as Settings is when the window gains or loses its second pane,
    // travels to its new bounds in this scope.
    SharedTransitionLayout(modifier) {
      frame {
        GateHost(navigator, screen = screenOnTop) {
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
