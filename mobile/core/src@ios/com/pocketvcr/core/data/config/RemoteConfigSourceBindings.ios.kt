package com.pocketvcr.core.data.config

import io.ktor.client.engine.darwin.Darwin

internal actual fun platformRemoteConfigSource(server: ApiServer): RemoteConfigSource =
  HttpRemoteConfigSource(server) { Darwin.create() }
