package app.bekindrewind.feature.intro.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.settings.SettingsRepository
import app.bekindrewind.feature.intro.ui.IntroScreen
import app.bekindrewind.ui.navigation.AppNavigator
import app.bekindrewind.ui.navigation.FeatureNavigation
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@ContributesIntoSet(AppScope::class)
@Inject
internal class IntroNavigation(
  private val settings: SettingsRepository,
) : FeatureNavigation {
  override val serializersModule: SerializersModule =
    SerializersModule {
      polymorphic(NavKey::class) {
        subclass(IntroRoute::class)
      }
    }

  override suspend fun startRoute(): NavKey? = if (settings.stored().introSeen) null else IntroRoute

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    entry<IntroRoute> {
      IntroScreen()
    }
  }
}
