package com.pocketvcr.core.platform.media.filmstrip

import dev.jordond.filmstrip.media.PlatformImage

/**
 * Lets go of a frame whose picture may still be drawn. Android's picture is the frame's own bitmap, and a screen
 * animating out draws it after its model is cleared, so there the garbage collector frees it.
 */
internal expect fun PlatformImage.release()
