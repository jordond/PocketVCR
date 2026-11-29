package com.pocketvcr.feature.trim.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.feature.trim.ui.TrimScreen
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.FeatureNavigation
import com.pocketvcr.navigation.TrimRoute
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@ContributesIntoSet(AppScope::class)
@Inject
internal class TrimNavigation : FeatureNavigation {
  override val serializersModule: SerializersModule =
    SerializersModule {
      polymorphic(NavKey::class) {
        subclass(TrimRoute::class)
      }
    }

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    entry<TrimRoute> { route ->
      TrimScreen(tape = route.tape, part = route.part, at = route.at, origin = route.from, navigator = navigator)
    }
  }
}
