package com.pocketvcr.navigation

import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.Scene

/**
 * A route registers one with `entry<Route>(metadata = ...)`, and a route that names none is [Push]. The
 * screen being arrived at decides a forward move and the screen being left decides a back move, so a screen
 * leaves the way it came.
 */
internal enum class ScreenMotion {
  // Slides in from the end edge while the screen under it slides part of the way out. Back reverses both.
  Push,

  // Comes up from the bottom edge over a screen that stays still, and goes back down.
  SlideUp,

  // Fades in over a screen that stays still, and cuts back. The screen draws its own way in and out, as the player
  // does with the takeover.
  None,
  ;

  val metadata: Map<String, Any> get() = metadata { put(ScreenMotionKey, this@ScreenMotion) }
}

private data object ScreenMotionKey : NavMetadataKey<ScreenMotion>

internal val Scene<*>.motion: ScreenMotion get() = metadata[ScreenMotionKey] ?: ScreenMotion.Push
