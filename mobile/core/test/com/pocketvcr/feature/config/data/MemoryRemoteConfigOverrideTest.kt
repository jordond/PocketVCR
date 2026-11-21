package com.pocketvcr.feature.config.data

import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.platform.app.FakeAppInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

private val Forced = RemoteConfig(schema = 2)

class MemoryRemoteConfigOverrideTest {
  @Test
  fun set_inAReleaseBuild_isIgnored() {
    val override = MemoryRemoteConfigOverride(FakeAppInfo(isDebugBuild = false))

    override.set(Forced)

    assertFalse(override.available)
    assertNull(override.config.value)
  }

  @Test
  fun set_inADevelopmentBuild_isUsedUntilCleared() {
    val override = MemoryRemoteConfigOverride(FakeAppInfo(isDebugBuild = true))

    override.set(Forced)
    assertEquals(Forced, override.config.value)

    override.set(null)
    assertNull(override.config.value)
  }
}
