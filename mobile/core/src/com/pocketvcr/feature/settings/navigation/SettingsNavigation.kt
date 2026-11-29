package com.pocketvcr.feature.settings.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.feature.settings.ui.SettingsScreen
import com.pocketvcr.feature.settings.ui.appicon.AppIconScreen
import com.pocketvcr.feature.settings.ui.deckstyle.DeckStyleScreen
import com.pocketvcr.feature.settings.ui.internal.InternalSettingsScreen
import com.pocketvcr.feature.settings.ui.licences.LicencesScreen
import com.pocketvcr.navigation.AppIconRoute
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.DeckStyleRoute
import com.pocketvcr.navigation.FeatureNavigation
import com.pocketvcr.navigation.InternalSettingsRoute
import com.pocketvcr.navigation.LicencesRoute
import com.pocketvcr.navigation.SettingsRoute
import com.pocketvcr.navigation.SplitPaneMetadata
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@ContributesIntoSet(AppScope::class)
@Inject
internal class SettingsNavigation : FeatureNavigation {
  override val serializersModule: SerializersModule =
    SerializersModule {
      polymorphic(NavKey::class) {
        subclass(SettingsRoute::class)
        subclass(LicencesRoute::class)
        subclass(AppIconRoute::class)
        subclass(DeckStyleRoute::class)
        subclass(InternalSettingsRoute::class)
      }
    }

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    entry<SettingsRoute>(metadata = SplitPaneMetadata.master()) {
      SettingsScreen(navigator)
    }
    entry<LicencesRoute>(metadata = SplitPaneMetadata.detail(LicencesRoute)) {
      LicencesScreen(navigator)
    }
    entry<AppIconRoute> {
      AppIconScreen(navigator)
    }
    entry<DeckStyleRoute> {
      DeckStyleScreen(navigator)
    }
    entry<InternalSettingsRoute> {
      InternalSettingsScreen(navigator)
    }
  }
}
