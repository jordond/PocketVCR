package com.pocketvcr.feature.config.data

import com.pocketvcr.core.domain.config.ConfigServer
import com.pocketvcr.core.domain.config.RemoteConfigSource
import io.ktor.client.engine.okhttp.OkHttp

internal actual fun platformRemoteConfigSource(server: ConfigServer): RemoteConfigSource =
  HttpRemoteConfigSource(server) { OkHttp.create() }
