package app.bekindrewind.ui.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.feature.deck.navigation.PlayerRoute
import app.bekindrewind.feature.gallery.navigation.KitGalleryRoute
import app.bekindrewind.feature.library.navigation.ShelfRoute
import app.bekindrewind.feature.settings.navigation.SettingsRoute
import kotlin.test.Test
import kotlin.test.assertEquals

private val Video = VideoRef.File("tape.mp4")
private val OtherVideo = VideoRef.Uri("content://videos/2")

class DefaultAppNavigatorTest {
  private val backStack = NavBackStack<NavKey>(ShelfRoute)
  private val navigator = DefaultAppNavigator(backStack)

  @Test
  fun toPlayer_fromTheShelf_pushesThePlayerForThatVideo() {
    navigator.toPlayer(Video)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Video)), backStack.toList())
  }

  @Test
  fun toPlayer_whileAPlayerIsOnTop_keepsTheTapeThatIsInTheDeck() {
    navigator.toPlayer(Video)
    navigator.toPlayer(OtherVideo)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Video)), backStack.toList())
  }

  @Test
  fun toKitGallery_twice_pushesItOnce() {
    navigator.toKitGallery()
    navigator.toKitGallery()

    assertEquals(listOf(ShelfRoute, KitGalleryRoute), backStack.toList())
  }

  @Test
  fun toSettings_twice_pushesItOnce() {
    navigator.toSettings()
    navigator.toSettings()

    assertEquals(listOf(ShelfRoute, SettingsRoute), backStack.toList())
  }

  @Test
  fun back_fromThePlayer_returnsToTheShelf() {
    navigator.toPlayer(Video)
    navigator.back()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
  }

  @Test
  fun back_atTheRoot_keepsTheRoot() {
    navigator.back()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
  }
}
