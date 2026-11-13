package app.bekindrewind.ui.navigation

import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.domain.settings.FakeSettingsRepository
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.feature.deck.navigation.DeckNavigation
import app.bekindrewind.feature.deck.navigation.PlayerRoute
import app.bekindrewind.feature.gallery.navigation.GalleryNavigation
import app.bekindrewind.feature.gallery.navigation.KitGalleryRoute
import app.bekindrewind.feature.intro.navigation.IntroNavigation
import app.bekindrewind.feature.intro.navigation.IntroRoute
import app.bekindrewind.feature.library.navigation.LabelMakerRoute
import app.bekindrewind.feature.library.navigation.LibraryNavigation
import app.bekindrewind.feature.library.navigation.ShelfRoute
import app.bekindrewind.feature.library.navigation.VideoGridRoute
import app.bekindrewind.feature.settings.navigation.LicencesRoute
import app.bekindrewind.feature.settings.navigation.SettingsNavigation
import app.bekindrewind.feature.settings.navigation.SettingsRoute
import app.bekindrewind.ui.navigation.PlayerEntry
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

/** The back stack is saved through the features' serializers modules, so every route must be in one. */
class RouteSerializationTest {
  private val json =
    Json {
      serializersModule =
        listOf(
          DeckNavigation(),
          LibraryNavigation(),
          GalleryNavigation(),
          SettingsNavigation(),
          IntroNavigation(FakeSettingsRepository()),
        ).serializersModule()
    }
  private val backStack = ListSerializer(PolymorphicSerializer(NavKey::class))

  @Test
  fun backStack_withEveryRoute_survivesARoundTrip() {
    val routes =
      listOf(
        ShelfRoute,
        VideoGridRoute,
        KitGalleryRoute,
        SettingsRoute,
        LicencesRoute,
        IntroRoute,
        PlayerRoute(TapeId("tape-1")),
        PlayerRoute(TapeId("tape-2"), PlayerEntry.NewTape),
        LabelMakerRoute(TapeId("tape-1")),
      )

    val restored = json.decodeFromString(backStack, json.encodeToString(backStack, routes))

    assertEquals(routes, restored)
  }
}
