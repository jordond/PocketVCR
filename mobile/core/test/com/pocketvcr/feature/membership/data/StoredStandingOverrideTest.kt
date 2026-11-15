package com.pocketvcr.feature.membership.data

import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.store.MemoryStoreFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class StoredStandingOverrideTest {
  private val stores = MemoryStoreFactory()
  private val member = Standing(hasCard = true)

  private fun TestScope.override(isDebugBuild: Boolean = true) =
    StoredStandingOverride(FakeAppInfo(isDebugBuild = isDebugBuild), stores, backgroundScope)

  @Test
  fun set_inADebugBuild_isTheStanding() =
    runTest(UnconfinedTestDispatcher()) {
      val override = override()

      override.set(member)

      assertEquals(member, override.standing.value)
    }

  @Test
  fun standing_inASecondLaunch_isWhatWasSet() =
    runTest(UnconfinedTestDispatcher()) {
      override().set(member)

      assertEquals(member, override().standing.value)
    }

  @Test
  fun set_inAReleaseBuild_doesNothing() =
    runTest(UnconfinedTestDispatcher()) {
      val override = override(isDebugBuild = false)

      override.set(member)

      assertNull(override.standing.value)
    }

  @Test
  fun standing_inAReleaseBuildWithOneStored_isNull() =
    runTest(UnconfinedTestDispatcher()) {
      override().set(member)

      assertNull(override(isDebugBuild = false).standing.value)
    }
}
