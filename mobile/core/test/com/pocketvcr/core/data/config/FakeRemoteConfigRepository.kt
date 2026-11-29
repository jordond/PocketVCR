package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.model.config.ConfigSync
import com.pocketvcr.core.model.config.RemoteConfig
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeRemoteConfigRepository(
  initial: RemoteConfig? = RemoteConfig(),
) : RemoteConfigRepository {
  override val config = MutableStateFlow(initial)
  override val sync = MutableStateFlow(ConfigSync())
  var starts = 0
  var refreshes = 0
  val serversUsed = mutableListOf<ServerAddress?>()

  override fun start() {
    starts++
  }

  override suspend fun refresh() {
    refreshes++
  }

  override suspend fun useServer(address: ServerAddress?) {
    serversUsed += address
  }
}
