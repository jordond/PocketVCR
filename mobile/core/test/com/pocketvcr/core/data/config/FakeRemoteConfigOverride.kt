package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.config.RemoteConfig
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeRemoteConfigOverride(
  override val available: Boolean = true,
) : RemoteConfigOverride {
  override val config = MutableStateFlow<RemoteConfig?>(null)

  override fun set(config: RemoteConfig?) {
    if (available) this.config.value = config
  }
}
