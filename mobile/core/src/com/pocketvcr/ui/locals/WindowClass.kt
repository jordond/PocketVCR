package com.pocketvcr.ui.locals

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

enum class WindowWidth { Compact, Medium, Expanded }

/** How a foldable is held. [Tabletop] is half open with the fold lying across, [Book] with it standing up. */
enum class WindowPosture { Flat, Tabletop, Book }

/**
 * The class of the window the app is laid out in. It follows the window and never the
 * device or its orientation: a tablet app in split screen and a folded foldable are narrower
 * windows.
 *
 * [fold] is where a half-open fold crosses the window, in the window's own pixels, and is null in
 * a [WindowPosture.Flat] window.
 */
@Immutable
data class WindowClass(
  val width: WindowWidth = WindowWidth.Compact,
  val heightCompact: Boolean = false,
  val posture: WindowPosture = WindowPosture.Flat,
  val fold: Rect? = null,
) {
  /** Wide and tall enough for a layout of its own. Any other window gets the phone layouts. */
  val large: Boolean
    get() = width != WindowWidth.Compact && !heightCompact

  /** Room for two panes side by side. A phone on its side is wide and short, and has none. */
  val twoPane: Boolean
    get() = width == WindowWidth.Expanded && !heightCompact

  companion object {
    /** The class of a window [widthDp] by [heightDp], at the breakpoints of the platform guidance. */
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

/** The theme provides it, so a screen reads the same class the theme sized its margins for. */
val LocalWindowClass: ProvidableCompositionLocal<WindowClass> = staticCompositionLocalOf { WindowClass() }

/**
 * The class of the window the app is in now, which tracks rotation, split screen, folding and
 * resizing. Only Android reports a fold, so every other platform is [WindowPosture.Flat].
 */
@Composable
fun rememberWindowClass(): WindowClass {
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
