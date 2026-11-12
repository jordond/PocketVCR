package app.bekindrewind.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import app.bekindrewind.ui.locals.LocalAppNavigator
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
  val config =
    remember(navigations) {
      SavedStateConfiguration { serializersModule = navigations.serializersModule() }
    }
  val backStack = rememberNavBackStack(config, startRoute)
  val navigator = remember(backStack, navigations) { DefaultAppNavigator(backStack, navigations) }

  CompositionLocalProvider(LocalAppNavigator provides navigator) {
    NavDisplay(
      backStack = backStack,
      modifier = modifier,
      onBack = navigator::back,
      entryDecorators =
        listOf(
          rememberSaveableStateHolderNavEntryDecorator(),
          rememberViewModelStoreNavEntryDecorator(),
        ),
      entryProvider = navigator.entries,
    )
  }
}

internal fun Collection<FeatureNavigation>.serializersModule(): SerializersModule =
  SerializersModule { forEach { include(it.serializersModule) } }
