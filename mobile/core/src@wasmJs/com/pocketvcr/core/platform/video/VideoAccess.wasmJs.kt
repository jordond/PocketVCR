package com.pocketvcr.core.platform.video

import kotlinx.coroutines.CoroutineDispatcher

internal actual fun platformVideoAccess(io: CoroutineDispatcher): VideoAccess = VideoAccess { }
