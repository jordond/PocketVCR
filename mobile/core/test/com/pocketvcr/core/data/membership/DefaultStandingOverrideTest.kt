package com.pocketvcr.core.data.membership

import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DefaultStandingOverrideTest {
  private val persisted = MemoryPersistedFactory()
  private val member = Standing(hasCard = true)

  private fun TestScope.override(isDebugBuild: Boolean = true) =
    DefaultStandingOverride(FakeAppInfo(isDebugBuild = isDebugBuild), persisted, backgroundScope)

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
