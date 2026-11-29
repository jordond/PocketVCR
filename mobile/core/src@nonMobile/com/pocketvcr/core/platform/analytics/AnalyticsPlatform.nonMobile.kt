package com.pocketvcr.core.platform.analytics

import com.pocketvcr.core.model.app.ServerAddress

internal actual fun platformAnalytics(serverAddress: suspend () -> ServerAddress?): AnalyticsPlatform? = null
