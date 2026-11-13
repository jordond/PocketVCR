package app.bekindrewind.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.bekindrewind.feature.intro.navigation.IntroRoute
import app.bekindrewind.feature.library.navigation.ShelfRoute
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.milliseconds

private class StartingNavigation(
  private val answer: suspend () -> NavKey?,
) : FeatureNavigation {
  constructor(route: NavKey?) : this({ route })

  override val serializersModule: SerializersModule = EmptySerializersModule()

  override suspend fun startRoute(): NavKey? = answer()

  override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) = Unit
}

class StartRouteTest {
  @Test
  fun startRoute_oneNavigationAnswers_usesIt() =
    runTest {
      val navigations = listOf(StartingNavigation(null), StartingNavigation(IntroRoute))

      assertEquals(IntroRoute, navigations.chooseStartRoute(ShelfRoute))
    }

  @Test
  fun startRoute_noneAnswers_usesTheFallback() =
    runTest {
      val navigations = listOf(StartingNavigation(null), StartingNavigation(null))

      assertEquals(ShelfRoute, navigations.chooseStartRoute(ShelfRoute))
    }

  @Test
  fun startRoute_navigationThrows_usesTheFallback() =
    runTest {
      val navigations = listOf(StartingNavigation({ error("The store could not be read") }))

      assertEquals(ShelfRoute, navigations.chooseStartRoute(ShelfRoute))
    }

  @Test
  fun startRoute_firstThrowsSecondAnswers_usesTheSecond() =
    runTest {
      val navigations =
        listOf(StartingNavigation({ error("The store could not be read") }), StartingNavigation(IntroRoute))

      assertEquals(IntroRoute, navigations.chooseStartRoute(ShelfRoute))
    }

  @Test
  fun startRoute_navigationNeverAnswers_usesTheFallbackAfterTheTimeout() =
    runTest {
      val navigations = listOf(StartingNavigation({ awaitCancellation() }))

      val chosen = async { navigations.chooseStartRoute(ShelfRoute) }
      advanceTimeBy(StartRouteTimeout - 1.milliseconds)
      runCurrent()
      assertFalse(chosen.isCompleted)
      advanceTimeBy(2.milliseconds)
      runCurrent()

      assertEquals(ShelfRoute, chosen.await())
    }
}
