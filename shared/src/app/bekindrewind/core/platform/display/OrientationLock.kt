package app.bekindrewind.core.platform.display

import androidx.compose.runtime.Composable

enum class ScreenOrientation {
  Portrait,
  Landscape,
}

/**
 * Holds the display in [orientation] for as long as it is not null, and hands it back to the
 * device's own rotation when it is null or the effect leaves. It does nothing on desktop and web.
 */
@Composable
expect fun LockOrientationEffect(orientation: ScreenOrientation?)
