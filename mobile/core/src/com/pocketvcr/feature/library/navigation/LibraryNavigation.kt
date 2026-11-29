package com.pocketvcr.feature.library.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.feature.library.ui.contents.TapeContentsScreen
import com.pocketvcr.feature.library.ui.grid.VideoGridScreen
import com.pocketvcr.feature.library.ui.label.LabelMakerScreen
import com.pocketvcr.feature.library.ui.shelf.ShelfScreen
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.FeatureNavigation
import com.pocketvcr.navigation.LabelMakerRoute
import com.pocketvcr.navigation.ScreenMotion
import com.pocketvcr.navigation.ShelfRoute
import com.pocketvcr.navigation.TapeContentsRoute
import com.pocketvcr.navigation.VideoGridRoute
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@ContributesIntoSet(AppScope::class)
@Inject
internal class LibraryNavigation : FeatureNavigation {
  override val serializersModule: SerializersModule =
    SerializersModule {
      polymorphic(NavKey::class) {
        subclass(ShelfRoute::class)
        subclass(LabelMakerRoute::class)
        subclass(VideoGridRoute::class)
        subclass(TapeContentsRoute::class)
      }
    }

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    entry<ShelfRoute> {
      ShelfScreen(navigator)
    }
    entry<VideoGridRoute>(metadata = ScreenMotion.SlideUp.metadata) { route ->
      VideoGridScreen(addTo = route.addTo, navigator = navigator)
    }
    entry<TapeContentsRoute> { route ->
      TapeContentsScreen(route.tape, navigator)
    }
    entry<LabelMakerRoute>(metadata = ScreenMotion.SlideUp.metadata) { route ->
      LabelMakerScreen(route.tape, navigator)
    }
  }
}
