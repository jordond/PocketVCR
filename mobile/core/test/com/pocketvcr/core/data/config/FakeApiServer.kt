package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.app.ServerAddress
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeApiServer(
  override val available: Boolean = true,
) : ApiServer {
  override val chosen = MutableStateFlow<ServerAddress?>(null)

  override suspend fun address(): ServerAddress = chosen.value ?: ServerAddress.Production

  override suspend fun choose(address: ServerAddress?) {
    if (available) chosen.value = address
  }
}
