package app.bekindrewind.ui.navigation

import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.feature.deck.navigation.DeckNavigation
import app.bekindrewind.feature.deck.navigation.PlayerRoute
import app.bekindrewind.feature.gallery.navigation.GalleryNavigation
import app.bekindrewind.feature.gallery.navigation.KitGalleryRoute
import app.bekindrewind.feature.library.navigation.LibraryNavigation
import app.bekindrewind.feature.library.navigation.ShelfRoute
import app.bekindrewind.feature.settings.navigation.SettingsNavigation
import app.bekindrewind.feature.settings.navigation.SettingsRoute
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
        listOf(DeckNavigation(), LibraryNavigation(), GalleryNavigation(), SettingsNavigation()).serializersModule()
    }
  private val backStack = ListSerializer(PolymorphicSerializer(NavKey::class))

  @Test
  fun backStack_withEveryRoute_survivesARoundTrip() {
    val routes =
      listOf(
        ShelfRoute,
        KitGalleryRoute,
        SettingsRoute,
        PlayerRoute(VideoRef.File("/videos/tape.mp4")),
        PlayerRoute(VideoRef.Uri("content://videos/2")),
        PlayerRoute(VideoRef.Kept("a.mp4")),
        PlayerRoute(VideoRef.Asset("ED7AC36B-A150-4C38-BB8C-B6D696F4F2ED/L0/001")),
      )

    val restored = json.decodeFromString(backStack, json.encodeToString(backStack, routes))

    assertEquals(routes, restored)
  }
}
