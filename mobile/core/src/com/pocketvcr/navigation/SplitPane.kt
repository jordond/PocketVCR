package com.pocketvcr.navigation

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.contains
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata

internal enum class PaneSide { Start, End }

/**
 * Places a screen that shares the window with another. [detail] is the route in the end pane, so the screen
 * in the start pane can mark the row that opened it.
 */
@Immutable
internal data class SplitPane(
  val side: PaneSide,
  val detail: Route,
)

/**
 * Null for a screen that has the window to itself.
 */
internal val LocalSplitPane: ProvidableCompositionLocal<SplitPane?> = compositionLocalOf { null }

internal object SplitPaneMetadata {
  private object Master : NavMetadataKey<Boolean>

  private object Detail : NavMetadataKey<Route>

  fun master(): Map<String, Any> = metadata { put(Master, true) }

  fun detail(route: Route): Map<String, Any> = metadata { put(Detail, route) }

  internal fun isMaster(entry: NavEntry<*>): Boolean = Master in entry.metadata

  internal fun detailRoute(entry: NavEntry<*>): Route? = entry.metadata[Detail]
}
