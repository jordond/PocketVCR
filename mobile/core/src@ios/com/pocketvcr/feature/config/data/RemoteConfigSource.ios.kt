package com.pocketvcr.feature.config.data

import com.pocketvcr.core.domain.config.ConfigServer
import com.pocketvcr.core.domain.config.RemoteConfigSource
import io.ktor.client.engine.darwin.Darwin

internal actual fun platformRemoteConfigSource(server: ConfigServer): RemoteConfigSource =
  HttpRemoteConfigSource(server) { Darwin.create() }
