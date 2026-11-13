package app.bekindrewind.feature.intro.navigation

import app.bekindrewind.core.domain.settings.AppSettings
import app.bekindrewind.core.domain.settings.FakeSettingsRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IntroNavigationTest {
  @Test
  fun startRoute_introNotSeen_returnsIntroRoute() =
    runTest {
      val navigation = IntroNavigation(FakeSettingsRepository(AppSettings(introSeen = false)))

      assertEquals(IntroRoute, navigation.startRoute())
    }

  @Test
  fun startRoute_introSeen_returnsNull() =
    runTest {
      val navigation = IntroNavigation(FakeSettingsRepository(AppSettings(introSeen = true)))

      assertNull(navigation.startRoute())
    }

  @Test
  fun startRoute_storedSeenButDefaultsShown_returnsNull() =
    runTest {
      val repository = FakeSettingsRepository(AppSettings(introSeen = false))
      repository.unread = AppSettings(introSeen = true)

      assertNull(IntroNavigation(repository).startRoute())
    }
}
