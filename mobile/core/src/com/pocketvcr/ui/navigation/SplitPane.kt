package com.pocketvcr.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.contains
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Theme

enum class PaneSide { Start, End }

/**
 * The pane a screen is in when it shares the window with another. [detail] is the route in
 * the end pane, so the screen in the start pane can mark the row that opened it.
 */
@Immutable
data class SplitPane(
  val side: PaneSide,
  val detail: NavKey,
)

/** Null for a screen that has the window to itself. */
val LocalSplitPane: ProvidableCompositionLocal<SplitPane?> = compositionLocalOf { null }

/** The side margins of a screen's column: the window's on a side at the window's edge, and half the spacer between two panes. */
@Composable
fun Modifier.paneSides(): Modifier {
  val edge = Theme.spacing.screenSide
  val between = Theme.sizes.paneSpacer / 2
  return when (LocalSplitPane.current?.side) {
    PaneSide.Start -> padding(start = edge, end = between)
    PaneSide.End -> padding(start = between, end = edge)
    null -> padding(horizontal = edge)
  }
}

/** What an entry says about itself for [SplitPaneStrategy]. */
object SplitPaneMetadata {
  private object Master : NavMetadataKey<Boolean>

  private object Detail : NavMetadataKey<NavKey>

  /** The entry takes the start pane when the entry after it is one of its details. */
  fun master(): Map<String, Any> = metadata { put(Master, true) }

  /** The entry of [route] takes the end pane beside a master. */
  fun detail(route: NavKey): Map<String, Any> = metadata { put(Detail, route) }

  internal fun isMaster(entry: NavEntry<*>): Boolean = Master in entry.metadata

  internal fun detailRoute(entry: NavEntry<*>): NavKey? = entry.metadata[Detail]
}

/**
 * Shows the last two entries side by side while [enabled], which is while the window has room for
 * two panes, when they are a master and one of its details. The routes and the back stack are what
 * they are with one pane, so a window that shrinks shows the detail over the master as a phone
 * does, and going back from the two panes leaves both, which is why they are one step back.
 */
internal data class SplitPaneStrategy(
  val enabled: Boolean,
) : SceneStrategy<NavKey> {
  override fun SceneStrategyScope<NavKey>.calculateScene(entries: List<NavEntry<NavKey>>): Scene<NavKey>? {
    if (!enabled) return null
    val detail = entries.lastOrNull() ?: return null
    val master = entries.getOrNull(entries.lastIndex - 1) ?: return null
    val route = SplitPaneMetadata.detailRoute(detail) ?: return null
    if (!SplitPaneMetadata.isMaster(master)) return null
    return SplitPaneScene(master, detail, route, previousEntries = entries.dropLast(2))
  }
}

/** The scene is known by its master, so changing what the end pane shows is not a change of scene. */
internal data class SplitPaneScene(
  val master: NavEntry<NavKey>,
  val detail: NavEntry<NavKey>,
  val route: NavKey,
  override val previousEntries: List<NavEntry<NavKey>>,
) : Scene<NavKey> {
  override val key: Any = master.contentKey
  override val entries: List<NavEntry<NavKey>> = listOf(master, detail)
  override val content: @Composable () -> Unit = {
    val startWidth = Theme.sizes.paneWidth + Theme.spacing.screenSide + Theme.sizes.paneSpacer / 2
    Ground(Ground.Paper, Modifier.fillMaxSize()) {
      // The panes share the window's side insets, which each screen would otherwise take whole.
      Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        Box(Modifier.width(startWidth).fillMaxHeight()) {
          CompositionLocalProvider(LocalSplitPane provides SplitPane(PaneSide.Start, route)) { master.Content() }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
          CompositionLocalProvider(LocalSplitPane provides SplitPane(PaneSide.End, route)) { detail.Content() }
        }
      }
    }
  }
}
