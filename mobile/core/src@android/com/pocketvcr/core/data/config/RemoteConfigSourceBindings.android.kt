package com.pocketvcr.core.data.config

import io.ktor.client.engine.okhttp.OkHttp

internal actual fun platformRemoteConfigSource(server: ApiServer): RemoteConfigSource =
  HttpRemoteConfigSource(server) { OkHttp.create() }
