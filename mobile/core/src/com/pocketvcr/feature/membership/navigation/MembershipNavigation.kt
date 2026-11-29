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
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.CardRoute
import com.pocketvcr.navigation.CategoryRoute
import com.pocketvcr.navigation.FeatureNavigation
import com.pocketvcr.navigation.JoinedRoute
import com.pocketvcr.navigation.OwnStoreRoute
import com.pocketvcr.navigation.PackRoute
import com.pocketvcr.navigation.ScreenMotion
import com.pocketvcr.navigation.StoreRoute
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
      StoreScreen(navigator)
    }
    entry<CardRoute> {
      CardScreen(navigator)
    }
    entry<CategoryRoute> { route ->
      CategoryScreen(route.kind, navigator)
    }
    entry<PackRoute> { route ->
      PackScreen(route.pack, navigator)
    }
    entry<OwnStoreRoute> {
      OwnStoreScreen(navigator)
    }
    entry<JoinedRoute>(metadata = ScreenMotion.SlideUp.metadata) { route ->
      JoinedScreen(route.item, navigator)
    }
  }
}
