package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.domain.app.AppPlatform
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.store.MemoryStoreFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class StoredBillingStoreChoiceTest {
  private val stores = MemoryStoreFactory()

  private fun choice(
    isDebugBuild: Boolean = true,
    platform: AppPlatform = AppPlatform.Android,
  ) = StoredBillingStoreChoice(FakeAppInfo(platform = platform, isDebugBuild = isDebugBuild), stores)

  @Test
  fun store_withNoneChosen_isTheTestStore() =
    runTest {
      assertEquals(BillingStore.Test, choice().store.first())
    }

  @Test
  fun store_inASecondLaunch_isWhatWasChosen() =
    runTest {
      choice().choose(BillingStore.Platform)

      assertEquals(BillingStore.Platform, choice().store.first())
    }

  @Test
  fun choose_inAReleaseBuild_doesNothing() =
    runTest {
      val choice = choice(isDebugBuild = false)

      choice.choose(BillingStore.Platform)

      assertFalse(choice.available)
      assertEquals(BillingStore.Test, choice.store.first())
    }

  @Test
  fun available_whereNothingIsSold_isFalse() {
    assertFalse(choice(platform = AppPlatform.Desktop).available)
    assertFalse(choice(platform = AppPlatform.Web).available)
  }
}
