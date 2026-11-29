package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pocketvcr.designsystem.theme.Theme

@Composable
internal fun rememberSleeveMeasures(): SleeveMeasures {
  val density = LocalDensity.current
  val shadow = Theme.elevation.md
  val cassetteInset = Theme.spacing.xs
  return remember(density, shadow, cassetteInset) {
    with(density) { SleeveMeasures(shadow = shadow.toPx(), cassetteInset = cassetteInset.toPx()) }
  }
}

@Composable
internal fun rememberSleeveShape(): Shape {
  val corners = Theme.shapes.xs
  return remember(corners) { SleeveShape(corners) }
}

@Immutable
private data class SleeveShape(
  val corners: Shape,
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val body = Path().apply { addOutline(corners.createOutline(size, layoutDirection, density)) }
    val notch =
      Path().apply {
        addOval(Rect(center = Offset(size.width, size.height / 2f), radius = size.width * SleeveNotchInSleeve))
      }
    return Outline.Generic(Path.combine(PathOperation.Difference, body, notch))
  }
}
