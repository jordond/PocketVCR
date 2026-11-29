package com.pocketvcr.core.platform.display

import androidx.compose.runtime.Composable

internal enum class ScreenOrientation {
  Portrait,
  Landscape,
}

/**
 * Hands back to the device's rotation when [orientation] is null or the effect leaves. Does nothing on desktop and web.
 */
@Composable
internal expect fun LockOrientationEffect(orientation: ScreenOrientation?)
