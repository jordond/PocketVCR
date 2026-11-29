package com.pocketvcr.core.platform.background

import kotlinx.coroutines.CoroutineScope

internal actual fun platformCover(scope: CoroutineScope): PlatformCover = NoPlatformCover
