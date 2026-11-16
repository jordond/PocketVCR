package com.pocketvcr.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import com.pocketvcr.ui.locals.LocalWindowClass
import com.pocketvcr.ui.locals.WindowClass

object Theme {
  val ground: Ground
    @ReadOnlyComposable @Composable
    get() = LocalGround.current

  val colors: Colors
    @ReadOnlyComposable @Composable
    get() = LocalColors.current

  val typography: Typography
    @ReadOnlyComposable @Composable
    get() = LocalTypography.current

  val shapes: Shapes
    @ReadOnlyComposable @Composable
    get() = LocalShapes.current

  val spacing: Spacing
    @ReadOnlyComposable @Composable
    get() = LocalSpacing.current

  val sizes: Sizes
    @ReadOnlyComposable @Composable
    get() = LocalSizes.current

  val borders: Borders
    @ReadOnlyComposable @Composable
    get() = LocalBorders.current

  val elevation: Elevation
    @ReadOnlyComposable @Composable
    get() = LocalElevation.current
}

/**
 * [window] is the class of the window the content is laid out in. The side margin and the
 * widest dialog follow it, and a preview passes one to show the layout of a window it is not in.
 */
@Composable
fun Theme(
  ground: Ground = Ground.Paper,
  window: WindowClass = LocalWindowClass.current,
  shapes: Shapes = DefaultShapes,
  spacing: Spacing = DefaultSpacing.forWindow(window),
  sizes: Sizes = DefaultSizes.forWindow(window),
  borders: Borders = DefaultBorders,
  elevation: Elevation = DefaultElevation,
  content: @Composable () -> Unit,
) {
  val colors = ground.colors
  val typography = provideTypography()

  CompositionLocalProvider(
    LocalWindowClass provides window,
    LocalGround provides ground,
    LocalColors provides colors,
    LocalTypography provides typography,
    LocalShapes provides shapes,
    LocalSpacing provides spacing,
    LocalSizes provides sizes,
    LocalBorders provides borders,
    LocalElevation provides elevation,
    LocalContentColor provides colors.content,
    LocalIndication provides remember(colors) { PressFill(colors.surface) },
    LocalTextStyle provides typography.body,
    content = content,
  )
}
