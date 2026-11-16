package com.pocketvcr.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketvcr.ui.locals.WindowClass
import com.pocketvcr.ui.locals.WindowWidth

@Immutable
data class Spacing(
  val xxs: Dp = 4.dp,
  val xs: Dp = 8.dp,
  val sm: Dp = 12.dp,
  val md: Dp = 16.dp,
  val lg: Dp = 20.dp,
  val xl: Dp = 24.dp,
  val xxl: Dp = 32.dp,
  val huge: Dp = 48.dp,
  val screenSide: Dp = lg,
  val sleeveGap: Dp = 18.dp,
)

internal val DefaultSpacing = Spacing()

/** The spacing for a window of this class: the side margin grows with a large window's width. */
internal fun Spacing.forWindow(window: WindowClass): Spacing =
  when {
    !window.large -> this
    window.width == WindowWidth.Expanded -> copy(screenSide = xxl)
    else -> copy(screenSide = xl)
  }
