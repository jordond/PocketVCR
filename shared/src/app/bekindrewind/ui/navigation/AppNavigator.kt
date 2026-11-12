package app.bekindrewind.ui.navigation

import androidx.compose.runtime.Stable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.feature.deck.navigation.PlayerRoute
import app.bekindrewind.feature.gallery.navigation.KitGalleryRoute
import app.bekindrewind.feature.settings.navigation.SettingsRoute

@Stable
interface AppNavigator {
  fun back()

  fun toPlayer(video: VideoRef)

  fun toKitGallery()

  fun toSettings()
}

internal class DefaultAppNavigator(
  private val backStack: NavBackStack<NavKey>,
  navigations: Collection<FeatureNavigation> = emptyList(),
) : AppNavigator {
  val entries: (NavKey) -> NavEntry<NavKey> =
    entryProvider {
      navigations.forEach { navigation ->
        with(navigation) { registerEntries(this@DefaultAppNavigator) }
      }
    }

  /** Never pops the root: the display throws on an empty back stack. */
  override fun back() {
    if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
  }

  /** Only one tape is in the deck at a time, so a player is never opened over a player. */
  override fun toPlayer(video: VideoRef) {
    if (backStack.lastOrNull() is PlayerRoute) return
    backStack.add(PlayerRoute(video))
  }

  override fun toKitGallery() = push(KitGalleryRoute)

  override fun toSettings() = push(SettingsRoute)

  private fun push(route: NavKey) {
    if (backStack.lastOrNull() != route) backStack.add(route)
  }
}
