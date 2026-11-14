package com.pocketvcr.ui.navigation

import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.feature.deck.navigation.DeckNavigation
import com.pocketvcr.feature.deck.navigation.PlayerRoute
import com.pocketvcr.feature.gallery.navigation.GalleryNavigation
import com.pocketvcr.feature.gallery.navigation.KitGalleryRoute
import com.pocketvcr.feature.intro.navigation.IntroNavigation
import com.pocketvcr.feature.intro.navigation.IntroRoute
import com.pocketvcr.feature.library.navigation.LabelMakerRoute
import com.pocketvcr.feature.library.navigation.LibraryNavigation
import com.pocketvcr.feature.library.navigation.ShelfRoute
import com.pocketvcr.feature.library.navigation.VideoGridRoute
import com.pocketvcr.feature.settings.navigation.AppIconRoute
import com.pocketvcr.feature.settings.navigation.LicencesRoute
import com.pocketvcr.feature.settings.navigation.SettingsNavigation
import com.pocketvcr.feature.settings.navigation.SettingsRoute
import com.pocketvcr.ui.navigation.PlayerEntry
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
        AppIconRoute,
        IntroRoute,
        PlayerRoute(TapeId("tape-1")),
        PlayerRoute(TapeId("tape-2"), PlayerEntry.NewTape),
        LabelMakerRoute(TapeId("tape-1")),
      )

    val restored = json.decodeFromString(backStack, json.encodeToString(backStack, routes))

    assertEquals(routes, restored)
  }
}
