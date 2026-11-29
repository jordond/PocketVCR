package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class DefaultBillingEnvironmentChoiceTest {
  private val persisted = MemoryPersistedFactory()

  private fun choice(
    isDebugBuild: Boolean = true,
    platform: AppPlatform = AppPlatform.Android,
  ) = DefaultBillingEnvironmentChoice(FakeAppInfo(platform = platform, isDebugBuild = isDebugBuild), persisted)

  @Test
  fun store_withNoneChosen_isTheTestStore() =
    runTest {
      assertEquals(BillingEnvironment.Test, choice().environment.first())
    }

  @Test
  fun store_inASecondLaunch_isWhatWasChosen() =
    runTest {
      choice().choose(BillingEnvironment.Platform)

      assertEquals(BillingEnvironment.Platform, choice().environment.first())
    }

  @Test
  fun choose_inAReleaseBuild_doesNothing() =
    runTest {
      val choice = choice(isDebugBuild = false)

      choice.choose(BillingEnvironment.Platform)

      assertFalse(choice.available)
      assertEquals(BillingEnvironment.Test, choice.environment.first())
    }

  @Test
  fun available_whereNothingIsSold_isFalse() {
    assertFalse(choice(platform = AppPlatform.Desktop).available)
    assertFalse(choice(platform = AppPlatform.Web).available)
  }
}
