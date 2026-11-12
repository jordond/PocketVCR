package app.bekindrewind.feature.deck.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.feature.deck.ui.PlayerScreen
import app.bekindrewind.ui.navigation.AppNavigator
import app.bekindrewind.ui.navigation.FeatureNavigation
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@ContributesIntoSet(AppScope::class)
@Inject
internal class DeckNavigation : FeatureNavigation {
  override val serializersModule: SerializersModule =
    SerializersModule {
      polymorphic(NavKey::class) {
        subclass(PlayerRoute::class)
      }
    }

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
    entry<PlayerRoute>(metadata = NoTransition) { route ->
      PlayerScreen(tape = route.tape, entry = route.entry)
    }
  }

  private companion object {
    private val Instantly = ContentTransform(EnterTransition.None, ExitTransition.None)

    /** The takeover is the only transition into and out of the player. */
    val NoTransition: Map<String, Any> =
      NavDisplay.transitionSpec { Instantly } +
        NavDisplay.popTransitionSpec { Instantly } +
        NavDisplay.predictivePopTransitionSpec { Instantly }
  }
}
