package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.config.RemoteConfig
import com.pocketvcr.core.platform.app.FakeAppInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

private val Forced = RemoteConfig(schema = 2)

class DefaultRemoteConfigOverrideTest {
  @Test
  fun set_inAReleaseBuild_isIgnored() {
    val override = DefaultRemoteConfigOverride(FakeAppInfo(isDebugBuild = false))

    override.set(Forced)

    assertFalse(override.available)
    assertNull(override.config.value)
  }

  @Test
  fun set_inADevelopmentBuild_isUsedUntilCleared() {
    val override = DefaultRemoteConfigOverride(FakeAppInfo(isDebugBuild = true))

    override.set(Forced)
    assertEquals(Forced, override.config.value)

    override.set(null)
    assertNull(override.config.value)
  }
}
