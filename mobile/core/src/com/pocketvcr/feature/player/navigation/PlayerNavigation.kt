package com.pocketvcr.feature.player.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.feature.player.ui.PlayerScreen
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.FeatureNavigation
import com.pocketvcr.navigation.PlayerRoute
import com.pocketvcr.navigation.ScreenMotion
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@ContributesIntoSet(AppScope::class)
@Inject
internal class PlayerNavigation : FeatureNavigation {
  override val serializersModule: SerializersModule =
    SerializersModule {
      polymorphic(NavKey::class) {
        subclass(PlayerRoute::class)
      }
    }

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    // The takeover is the only transition into and out of the player.
    entry<PlayerRoute>(metadata = ScreenMotion.None.metadata) { route ->
      PlayerScreen(tape = route.tape, entry = route.entry, navigator = navigator)
    }
  }
}
