package com.pocketvcr.feature.membership.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.feature.membership.ui.card.CardScreen
import com.pocketvcr.feature.membership.ui.category.CategoryScreen
import com.pocketvcr.feature.membership.ui.joined.JoinedScreen
import com.pocketvcr.feature.membership.ui.own.OwnStoreScreen
import com.pocketvcr.feature.membership.ui.pack.PackScreen
import com.pocketvcr.feature.membership.ui.store.StoreScreen
import com.pocketvcr.ui.navigation.AppNavigator
import com.pocketvcr.ui.navigation.FeatureNavigation
import com.pocketvcr.ui.navigation.ScreenMotion
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@ContributesIntoSet(AppScope::class)
@Inject
internal class MembershipNavigation : FeatureNavigation {
  override val serializersModule: SerializersModule =
    SerializersModule {
      polymorphic(NavKey::class) {
        subclass(StoreRoute::class)
        subclass(CardRoute::class)
        subclass(CategoryRoute::class)
        subclass(PackRoute::class)
        subclass(OwnStoreRoute::class)
        subclass(JoinedRoute::class)
      }
    }

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    entry<StoreRoute>(metadata = ScreenMotion.SlideUp.metadata) {
      StoreScreen()
    }
    entry<CardRoute> {
      CardScreen()
    }
    entry<CategoryRoute> { route ->
      CategoryScreen(route.kind)
    }
    entry<PackRoute> { route ->
      PackScreen(route.pack)
    }
    entry<OwnStoreRoute> {
      OwnStoreScreen()
    }
    entry<JoinedRoute>(metadata = ScreenMotion.SlideUp.metadata) { route ->
      JoinedScreen(route.item)
    }
  }
}
