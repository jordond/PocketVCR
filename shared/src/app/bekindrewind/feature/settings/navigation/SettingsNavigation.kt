package app.bekindrewind.feature.settings.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.feature.settings.ui.SettingsScreen
import app.bekindrewind.feature.settings.ui.licences.LicencesScreen
import app.bekindrewind.ui.navigation.AppNavigator
import app.bekindrewind.ui.navigation.FeatureNavigation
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
      }
    }

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    entry<SettingsRoute> {
      SettingsScreen()
    }
    entry<LicencesRoute> {
      LicencesScreen()
    }
  }
}
