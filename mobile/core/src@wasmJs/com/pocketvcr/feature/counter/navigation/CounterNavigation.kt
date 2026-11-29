package com.pocketvcr.feature.counter.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.feature.counter.ui.CounterScreen
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.CounterRoute
import com.pocketvcr.navigation.FeatureNavigation
import com.pocketvcr.navigation.ScreenMotion
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@ContributesIntoSet(AppScope::class)
@Inject
internal class CounterNavigation : FeatureNavigation {
  override val serializersModule: SerializersModule =
    SerializersModule {
      polymorphic(NavKey::class) {
        subclass(CounterRoute::class)
      }
    }

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    entry<CounterRoute>(metadata = ScreenMotion.None.metadata) {
      CounterScreen(navigator)
    }
  }
}
