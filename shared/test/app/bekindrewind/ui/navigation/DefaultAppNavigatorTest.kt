package app.bekindrewind.ui.navigation

import androidx.compose.ui.geometry.Rect
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.feature.deck.navigation.PlayerRoute
import app.bekindrewind.feature.gallery.navigation.KitGalleryRoute
import app.bekindrewind.feature.intro.navigation.IntroRoute
import app.bekindrewind.feature.library.navigation.LabelMakerRoute
import app.bekindrewind.feature.library.navigation.ShelfRoute
import app.bekindrewind.feature.library.navigation.VideoGridRoute
import app.bekindrewind.feature.settings.navigation.LicencesRoute
import app.bekindrewind.feature.settings.navigation.SettingsRoute
import app.bekindrewind.ui.navigation.PlayerEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val Tape = TapeId("tape-1")
private val OtherTape = TapeId("tape-2")

class DefaultAppNavigatorTest {
  private val backStack = NavBackStack<NavKey>(ShelfRoute)
  private val navigator = DefaultAppNavigator(backStack)

  @Test
  fun toPlayer_fromTheShelf_pushesThePlayerForThatTape() {
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Tape)), backStack.toList())
  }

  @Test
  fun toPlayer_whileAPlayerIsOnTop_keepsTheTapeThatIsInTheDeck() {
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)
    navigator.toPlayer(OtherTape, PlayerEntry.FromShelf)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Tape)), backStack.toList())
  }

  @Test
  fun toPlayer_fromVideoGrid_replacesGrid() {
    navigator.toVideoGrid()
    navigator.toPlayer(Tape, PlayerEntry.NewTape)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Tape, PlayerEntry.NewTape)), backStack.toList())
  }

  @Test
  fun toVideoGrid_twice_pushesItOnce() {
    navigator.toVideoGrid()
    navigator.toVideoGrid()

    assertEquals(listOf(ShelfRoute, VideoGridRoute), backStack.toList())
  }

  @Test
  fun toLabelMaker_fromThePlayer_pushesItForThatTape() {
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)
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
  fun leaveIntro_introIsRoot_replacesItWithShelf() {
    val introBackStack = NavBackStack<NavKey>(IntroRoute)

    DefaultAppNavigator(introBackStack).leaveIntro()

    assertEquals(listOf<NavKey>(ShelfRoute), introBackStack.toList())
  }

  @Test
  fun leaveIntro_introNotOnTop_doesNothing() {
    navigator.toSettings()
    navigator.leaveIntro()

    assertEquals(listOf(ShelfRoute, SettingsRoute), backStack.toList())
  }

  @Test
  fun leaveIntro_openedFromSettings_returnsToSettings() {
    navigator.toSettings()
    navigator.toIntro()
    navigator.leaveIntro()

    assertEquals(listOf(ShelfRoute, SettingsRoute), backStack.toList())
  }

  @Test
  fun toLicences_calledTwice_pushesOnce() {
    navigator.toSettings()
    navigator.toLicences()
    navigator.toLicences()

    assertEquals(listOf(ShelfRoute, SettingsRoute, LicencesRoute), backStack.toList())
  }

  @Test
  fun toIntro_fromSettings_pushesIntro() {
    navigator.toSettings()
    navigator.toIntro()

    assertEquals(listOf(ShelfRoute, SettingsRoute, IntroRoute), backStack.toList())
  }

  @Test
  fun back_fromThePlayer_returnsToTheShelf() {
    navigator.toPlayer(Tape, PlayerEntry.FromShelf)
    navigator.back()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
  }

  @Test
  fun takePlayerOrigin_afterToPlayer_handsTheOriginOverOnce() {
    val origin = Rect(1f, 2f, 3f, 4f)
    navigator.toPlayer(Tape, PlayerEntry.FromShelf, origin)

    assertEquals(origin, navigator.takePlayerOrigin())
    assertNull(navigator.takePlayerOrigin())
  }

  @Test
  fun toPlayer_forANewTape_keepsTheEntryOnTheRoute() {
    navigator.toPlayer(Tape, PlayerEntry.NewTape)

    assertEquals(listOf(ShelfRoute, PlayerRoute(Tape, PlayerEntry.NewTape)), backStack.toList())
    assertNull(navigator.takePlayerOrigin())
  }

  @Test
  fun back_atTheRoot_keepsTheRoot() {
    navigator.back()

    assertEquals(listOf<NavKey>(ShelfRoute), backStack.toList())
  }
}
