package com.pocketvcr.feature.settings.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.feature.settings.ui.SettingsScreen
import com.pocketvcr.feature.settings.ui.appicon.AppIconScreen
import com.pocketvcr.feature.settings.ui.deck.DeckScreen
import com.pocketvcr.feature.settings.ui.internal.InternalSettingsScreen
import com.pocketvcr.feature.settings.ui.licences.LicencesScreen
import com.pocketvcr.ui.navigation.AppNavigator
import com.pocketvcr.ui.navigation.FeatureNavigation
import com.pocketvcr.ui.navigation.SplitPaneMetadata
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
        subclass(DeckRoute::class)
        subclass(InternalSettingsRoute::class)
      }
    }

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    entry<SettingsRoute>(metadata = SplitPaneMetadata.master()) {
      SettingsScreen()
    }
    entry<LicencesRoute>(metadata = SplitPaneMetadata.detail(LicencesRoute)) {
      LicencesScreen()
    }
    entry<AppIconRoute> {
      AppIconScreen()
    }
    entry<DeckRoute> {
      DeckScreen()
    }
    entry<InternalSettingsRoute> {
      InternalSettingsScreen()
    }
  }
}
