package com.pocketvcr.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.contains
import androidx.navigation3.runtime.get
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.navigation.LocalSplitPane
import com.pocketvcr.navigation.PaneSide
import com.pocketvcr.navigation.Route
import com.pocketvcr.navigation.SplitPane
import com.pocketvcr.navigation.SplitPaneMetadata

/**
 * Shows the last two entries side by side while [enabled], which is while the window has room for two panes,
 * when they are a master and one of its details. The routes and the back stack are as they are with one pane,
 * so a window that shrinks shows the detail over the master as a phone does, and going back from the two
 * panes leaves both, which is why they are one step back.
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

/**
 * Is keyed by its master, so changing what the end pane shows is not a change of scene.
 */
internal data class SplitPaneScene(
  val master: NavEntry<NavKey>,
  val detail: NavEntry<NavKey>,
  val route: Route,
  override val previousEntries: List<NavEntry<NavKey>>,
) : Scene<NavKey> {
  override val key: Any = master.contentKey
  override val entries: List<NavEntry<NavKey>> = listOf(master, detail)
  override val content: @Composable () -> Unit = {
    val startWidth = Theme.sizes.paneWidth + Theme.spacing.screenSide + Theme.sizes.paneSpacer / 2
    GroundSurface(Ground.Paper, Modifier.fillMaxSize()) {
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
