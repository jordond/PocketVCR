package app.bekindrewind.ui.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.feature.deck.navigation.PlayerRoute
import app.bekindrewind.feature.gallery.navigation.KitGalleryRoute
import app.bekindrewind.feature.library.navigation.LabelMakerRoute
import app.bekindrewind.feature.library.navigation.ShelfRoute
import app.bekindrewind.feature.settings.navigation.SettingsRoute
import kotlin.test.Test
import kotlin.test.assertEquals

private val Tape = TapeId("tape-1")
private val OtherTape = TapeId("tape-2")

class DefaultAppNavigatorTest {
  private val backStack = NavBackStack<NavKey>(ShelfRoute)
  private val navigator = DefaultAppNavigator(backStack)

  @Test
  fun toPlayer_fromTheShelf_pushesThePlayerForThatTape() {
    navigator.toPlayer(Tape)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Tape)), backStack.toList())
  }

  @Test
  fun toPlayer_whileAPlayerIsOnTop_keepsTheTapeThatIsInTheDeck() {
    navigator.toPlayer(Tape)
    navigator.toPlayer(OtherTape)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Tape)), backStack.toList())
  }

  @Test
  fun toLabelMaker_fromThePlayer_pushesItForThatTape() {
    navigator.toPlayer(Tape)
    navigator.toLabelMaker(Tape)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Tape), LabelMakerRoute(Tape)), backStack.toList())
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
    navigator.toPlayer(Tape)
    navigator.back()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
  }

  @Test
  fun back_atTheRoot_keepsTheRoot() {
    navigator.back()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
  }
}
