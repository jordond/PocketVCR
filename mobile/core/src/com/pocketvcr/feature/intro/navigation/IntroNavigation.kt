package com.pocketvcr.feature.intro.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.feature.intro.ui.IntroScreen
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
internal class IntroNavigation(
  private val settings: SettingsRepository,
) : FeatureNavigation {
  override val serializersModule: SerializersModule =
    SerializersModule {
      polymorphic(NavKey::class) {
        subclass(IntroRoute::class)
      }
    }

  override suspend fun startRoute(): NavKey? = if (settings.stored().introSeen) null else IntroRoute(splash = true)

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    entry<IntroRoute>(metadata = ScreenMotion.SlideUp.metadata) { route ->
      IntroScreen(splash = route.splash)
    }
  }
}
