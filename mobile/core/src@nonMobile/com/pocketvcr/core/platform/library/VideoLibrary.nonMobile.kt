package com.pocketvcr.core.platform.library

import kotlinx.coroutines.CoroutineDispatcher

internal actual fun platformVideoLibrary(io: CoroutineDispatcher): VideoLibrary = NoVideoLibrary
