package com.pocketvcr.feature.config.data

import com.pocketvcr.core.domain.config.ConfigServer
import com.pocketvcr.core.domain.config.RemoteConfigSource

internal actual fun platformRemoteConfigSource(server: ConfigServer): RemoteConfigSource = NoRemoteConfigSource
