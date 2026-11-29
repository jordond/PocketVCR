package com.pocketvcr.navigation

import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.modules.SerializersModule

/**
 * An implementation is contributed into the graph's set with `@ContributesIntoSet(AppScope::class)`.
 */
@Immutable
internal interface FeatureNavigation {
  /**
   * Registers every route of the feature as a subclass of [NavKey]. Off the JVM the back stack cannot be
   * saved or restored for a route that is missing here.
   */
  val serializersModule: SerializersModule

  /**
   * Gives where the app opens when this feature has a say, which it can only know by reading something. The
   * first feature to answer wins.
   */
  suspend fun startRoute(): Route? = null

  fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator)
}
