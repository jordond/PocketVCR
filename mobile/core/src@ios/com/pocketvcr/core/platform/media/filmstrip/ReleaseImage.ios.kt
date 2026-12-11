package com.pocketvcr.core.platform.media.filmstrip

import dev.jordond.filmstrip.media.PlatformImage

internal actual fun PlatformImage.release() = close()
