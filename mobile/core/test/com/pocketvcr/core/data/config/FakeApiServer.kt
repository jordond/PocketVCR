package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.app.ServerAddress
import kotlinx.coroutines.flow.MutableStateFlow

internal val BuiltInServer: ServerAddress = checkNotNull(ServerAddress.parse("https://api.example.com"))

internal class FakeApiServer(
  override val available: Boolean = true,
  override val builtIn: ServerAddress? = BuiltInServer,
) : ApiServer {
  override val chosen = MutableStateFlow<ServerAddress?>(null)

  override suspend fun address(): ServerAddress? = chosen.value ?: builtIn

  override suspend fun choose(address: ServerAddress?) {
    if (available) chosen.value = address
  }
}
