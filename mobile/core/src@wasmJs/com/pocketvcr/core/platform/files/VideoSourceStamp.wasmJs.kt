package com.pocketvcr.core.platform.files

import kotlinx.coroutines.CoroutineDispatcher

internal actual fun platformVideoSourceStamp(io: CoroutineDispatcher): VideoSourceStamp = VideoSourceStamp { Unstamped }
