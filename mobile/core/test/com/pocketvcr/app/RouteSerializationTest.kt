package com.pocketvcr.app

import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.feature.export.navigation.ExportNavigation
import com.pocketvcr.feature.intro.navigation.IntroNavigation
import com.pocketvcr.feature.library.navigation.LibraryNavigation
import com.pocketvcr.feature.membership.navigation.MembershipNavigation
import com.pocketvcr.feature.player.navigation.PlayerNavigation
import com.pocketvcr.feature.settings.navigation.SettingsNavigation
import com.pocketvcr.feature.trim.navigation.TrimNavigation
import com.pocketvcr.navigation.AppIconRoute
import com.pocketvcr.navigation.CardRoute
import com.pocketvcr.navigation.CategoryRoute
import com.pocketvcr.navigation.CounterRoute
import com.pocketvcr.navigation.DeckStyleRoute
import com.pocketvcr.navigation.ExportRoute
import com.pocketvcr.navigation.InternalSettingsRoute
import com.pocketvcr.navigation.IntroRoute
import com.pocketvcr.navigation.JoinedRoute
import com.pocketvcr.navigation.LabelMakerRoute
import com.pocketvcr.navigation.LicencesRoute
import com.pocketvcr.navigation.OwnStoreRoute
import com.pocketvcr.navigation.PackRoute
import com.pocketvcr.navigation.PlayerEntry
import com.pocketvcr.navigation.PlayerRoute
import com.pocketvcr.navigation.SettingsRoute
import com.pocketvcr.navigation.ShelfRoute
import com.pocketvcr.navigation.StoreRoute
import com.pocketvcr.navigation.TapeContentsRoute
import com.pocketvcr.navigation.TrimOrigin
import com.pocketvcr.navigation.TrimRoute
import com.pocketvcr.navigation.VideoGridRoute
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

/**
 * The back stack is saved through the features' serializers modules, so every route must be in one.
 */
class RouteSerializationTest {
  private val json =
    Json {
      serializersModule =
        listOf(
          PlayerNavigation(),
          LibraryNavigation(),
          SettingsNavigation(),
          MembershipNavigation(),
          IntroNavigation(FakeSettingsRepository()),
          ExportNavigation(),
          TrimNavigation(),
        ).serializersModule()
    }
  private val backStack = ListSerializer(PolymorphicSerializer(NavKey::class))

  @Test
  fun backStack_withEveryRoute_survivesARoundTrip() {
    val routes =
      listOf(
        ShelfRoute,
        VideoGridRoute(),
        TapeContentsRoute(TapeId("a")),
        SettingsRoute,
        LicencesRoute,
        AppIconRoute,
        DeckStyleRoute,
        InternalSettingsRoute,
        IntroRoute(),
        IntroRoute(splash = true),
        StoreRoute,
        CardRoute,
        CategoryRoute(PackKind.Sleeves),
        PackRoute(Pack.RecRoom),
        OwnStoreRoute,
        JoinedRoute(StoreItem.Card),
        JoinedRoute(StoreItem.OwnTheStore),
        JoinedRoute(StoreItem.OfPack(Pack.Betamax)),
        PlayerRoute(TapeId("tape-1")),
        PlayerRoute(TapeId("tape-3"), PlayerEntry.AtPart(PartId("part-2"))),
        LabelMakerRoute(TapeId("tape-1")),
        ExportRoute(TapeId("tape-1")),
        TrimRoute(TapeId("tape-1"), PartId("part-1")),
        TrimRoute(TapeId("tape-2"), PartId("part-2"), at = 1500.milliseconds, from = TrimOrigin.Player),
      )

    val restored = json.decodeFromString(backStack, json.encodeToString(backStack, routes))

    assertEquals(routes, restored)
  }

  /**
   * The counter's navigation is the web app's alone, so its module is not in common code. Registers the route as that
   * module does and holds the name it is saved under.
   */
  @Test
  fun backStack_withTheCounter_survivesARoundTripUnderItsPinnedName() {
    val web =
      Json {
        serializersModule = SerializersModule { polymorphic(NavKey::class) { subclass(CounterRoute::class) } }
      }
    val routes = listOf<NavKey>(CounterRoute)

    val saved = web.encodeToString(backStack, routes)

    assertContains(saved, "\"com.pocketvcr.feature.counter.navigation.CounterRoute\"")
    assertEquals(routes, web.decodeFromString(backStack, saved))
  }
}
