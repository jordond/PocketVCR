package com.pocketvcr.core.platform.media.pictures

import kotlinx.coroutines.CoroutineDispatcher

internal actual fun platformDeviceThumbnails(io: CoroutineDispatcher): DeviceThumbnails = NoDeviceThumbnails
