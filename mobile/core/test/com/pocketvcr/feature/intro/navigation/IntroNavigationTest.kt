package com.pocketvcr.feature.intro.navigation

import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IntroNavigationTest {
  @Test
  fun startRoute_introNotSeen_returnsIntroRoute() =
    runTest {
      val navigation = IntroNavigation(FakeSettingsRepository(AppSettings(introSeen = false)))

      assertEquals(IntroRoute(splash = true), navigation.startRoute())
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
