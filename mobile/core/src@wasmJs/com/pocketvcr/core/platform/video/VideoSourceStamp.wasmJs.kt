package com.pocketvcr.core.platform.video

import kotlinx.coroutines.CoroutineDispatcher

internal actual fun platformVideoSourceStamp(io: CoroutineDispatcher): VideoSourceStamp = VideoSourceStamp { Unstamped }
