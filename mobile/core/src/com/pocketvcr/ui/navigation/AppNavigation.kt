package com.pocketvcr.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.pocketvcr.feature.membership.ui.gate.GateHost
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.locals.LocalAppNavigator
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
) {
  val start by produceState<NavKey?>(null, navigations, startRoute) { value = navigations.chooseStartRoute(startRoute) }
  val known = start
  if (known == null) {
    Ground(Ground.Paper, modifier.fillMaxSize()) {}
    return
  }
  NavigationHost(navigations, known, modifier)
}

@Composable
private fun NavigationHost(
  navigations: List<FeatureNavigation>,
  startRoute: NavKey,
  modifier: Modifier,
) {
  val config =
    remember(navigations) {
      SavedStateConfiguration { serializersModule = navigations.serializersModule() }
    }
  val backStack = rememberNavBackStack(config, startRoute)
  val navigator = remember(backStack, navigations) { DefaultAppNavigator(backStack, navigations) }

  CompositionLocalProvider(LocalAppNavigator provides navigator) {
    Box(modifier) {
      GateHost {
        NavDisplay(
          backStack = backStack,
          modifier = Modifier.fillMaxSize(),
          onBack = navigator::back,
          entryDecorators =
            listOf(
              rememberSaveableStateHolderNavEntryDecorator(),
              rememberViewModelStoreNavEntryDecorator(),
            ),
          entryProvider = navigator.entries,
        )
      }
      TapingHost(navigator.taping)
    }
  }
}

internal fun Collection<FeatureNavigation>.serializersModule(): SerializersModule =
  SerializersModule { forEach { include(it.serializersModule) } }
