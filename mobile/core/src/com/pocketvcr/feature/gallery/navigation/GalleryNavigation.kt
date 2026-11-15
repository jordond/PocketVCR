package com.pocketvcr.feature.gallery.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.membership.StandingOverride
import com.pocketvcr.feature.gallery.ui.KitGalleryScreen
import com.pocketvcr.feature.gallery.ui.StandingSwitch
import com.pocketvcr.ui.navigation.AppNavigator
import com.pocketvcr.ui.navigation.FeatureNavigation
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import kotlin.time.Clock

@ContributesIntoSet(AppScope::class)
@Inject
internal class GalleryNavigation(
  private val standing: StandingOverride,
  private val clock: Clock,
  private val zone: () -> TimeZone,
) : FeatureNavigation {
  override val serializersModule: SerializersModule =
    SerializersModule {
      polymorphic(NavKey::class) {
        subclass(KitGalleryRoute::class)
      }
    }

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    entry<KitGalleryRoute> {
      KitGalleryScreen(
        onClose = navigator::back,
        standing = { StandingSwitch(standing, today = { clock.now().toLocalDateTime(zone()).date }) },
      )
    }
  }
}
