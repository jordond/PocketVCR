package com.pocketvcr.designsystem.window

import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.window.core.layout.WindowSizeClass

internal enum class WindowWidth { Compact, Medium, Expanded }

/**
 * Tabletop is half open with the fold lying across, Book with it standing up.
 */
internal enum class WindowPosture { Flat, Tabletop, Book }

/**
 * Follows the window, never the device or its orientation: a tablet app in split screen is a narrower
 * window. [fold] is where a half-open fold crosses the window, in the window's pixels, and null when flat.
 */
@Immutable
internal data class WindowClass(
  val width: WindowWidth = WindowWidth.Compact,
  val heightCompact: Boolean = false,
  val posture: WindowPosture = WindowPosture.Flat,
  val fold: Rect? = null,
) {
  val large: Boolean
    get() = width != WindowWidth.Compact && !heightCompact

  val twoPane: Boolean
    get() = width == WindowWidth.Expanded && !heightCompact

  companion object {
    fun of(
      widthDp: Float,
      heightDp: Float,
      posture: WindowPosture = WindowPosture.Flat,
      fold: Rect? = null,
    ): WindowClass =
      WindowClass(
        width =
          when {
            widthDp >= WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND -> WindowWidth.Expanded
            widthDp >= WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND -> WindowWidth.Medium
            else -> WindowWidth.Compact
          },
        heightCompact = heightDp < WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND,
        posture = posture,
        fold = fold.takeIf { posture != WindowPosture.Flat },
      )
  }
}

/**
 * Read this rather than calling [rememberWindowClass], so a screen gets the class the theme sized its margins for.
 */
internal val LocalWindowClass: ProvidableCompositionLocal<WindowClass> = staticCompositionLocalOf { WindowClass() }

/**
 * Only Android reports a fold, so every other platform is Flat.
 */
@Composable
internal fun rememberWindowClass(): WindowClass {
  val size = LocalWindowInfo.current.containerDpSize
  val posture = currentWindowAdaptiveInfoV2().windowPosture
  return remember(size, posture) {
    val fold = posture.halfOpenFold()
    WindowClass.of(
      widthDp = size.width.value,
      heightDp = size.height.value,
      posture =
        when {
          fold == null -> WindowPosture.Flat
          fold.isVertical -> WindowPosture.Book
          else -> WindowPosture.Tabletop
        },
      fold = fold?.bounds,
    )
  }
}

private fun Posture.halfOpenFold() = hingeList.firstOrNull { !it.isFlat && it.isSeparating }
