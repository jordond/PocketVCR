package com.pocketvcr.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * The density for the print on a thing of a fixed size, such as a sticker or a box: the screen's,
 * with the system's text size held to [maxTextScale] times. Past that the words would not fit the
 * thing however far they are shrunk, and would be cut.
 */
@Composable
internal fun rememberPrintDensity(maxTextScale: Float): Density {
  val density = LocalDensity.current
  return remember(density, maxTextScale) {
    Density(density.density, density.fontScale.coerceAtMost(maxTextScale))
  }
}
