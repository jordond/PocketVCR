package com.pocketvcr.feature.library.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.feature.library.ui.ShelfScreen
import com.pocketvcr.feature.library.ui.grid.VideoGridScreen
import com.pocketvcr.feature.library.ui.label.LabelMakerScreen
import com.pocketvcr.ui.navigation.AppNavigator
import com.pocketvcr.ui.navigation.FeatureNavigation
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
      }
    }

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    entry<ShelfRoute> {
      ShelfScreen()
    }
    entry<VideoGridRoute> {
      VideoGridScreen()
    }
    entry<LabelMakerRoute> { route ->
      LabelMakerScreen(route.tape)
    }
  }
}
