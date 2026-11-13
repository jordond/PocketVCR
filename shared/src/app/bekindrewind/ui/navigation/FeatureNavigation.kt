package app.bekindrewind.ui.navigation

import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.modules.SerializersModule

/**
 * What one feature adds to navigation. An implementation is contributed into the graph's set
 * with `@ContributesIntoSet(AppScope::class)`.
 */
@Immutable
interface FeatureNavigation {
  /**
   * Every route of the feature, registered as a subclass of [NavKey]. Off the JVM the back stack
   * cannot be saved or restored for a route that is missing here.
   */
  val serializersModule: SerializersModule

  /** Where the app opens when this feature has a say, which it can only know by reading something. The first feature to answer wins. */
  suspend fun startRoute(): NavKey? = null

  fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator)
}
