package com.pocketvcr.designsystem.kit.foundation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Past [maxTextScale] the words on a fixed-size thing would not fit however far they shrink, and would be cut.
 */
@Composable
internal fun rememberPrintDensity(maxTextScale: Float): Density {
  val density = LocalDensity.current
  return remember(density, maxTextScale) {
    Density(density.density, density.fontScale.coerceAtMost(maxTextScale))
  }
}
