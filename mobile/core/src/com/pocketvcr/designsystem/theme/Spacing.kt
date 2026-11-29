package com.pocketvcr.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.window.WindowClass
import com.pocketvcr.designsystem.window.WindowWidth

@Immutable
internal data class Spacing(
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

internal fun Spacing.forWindow(window: WindowClass): Spacing =
  when {
    !window.large -> this
    window.width == WindowWidth.Expanded -> copy(screenSide = xxl)
    else -> copy(screenSide = xl)
  }
