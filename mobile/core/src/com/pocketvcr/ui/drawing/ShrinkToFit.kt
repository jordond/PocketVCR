package com.pocketvcr.ui.drawing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Draws [content]'s print at the size the drawing was made for, whatever the system's text size. A drawing that says
 * nothing to a screen reader prints as part of the picture, so larger text would only crowd it; the words around it
 * still follow the text size.
 */
@Composable
internal fun PrintedAtOneSize(content: @Composable () -> Unit) {
  val density = LocalDensity.current
  CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f), content = content)
}

/**
 * Lays the content out at its own size and scales it down, whole, where there is less room either way, so a small
 * place shows the same drawing smaller rather than squeezed.
 */
internal fun Modifier.shrinkToFit(): Modifier =
  layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    val across = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() / placeable.width else 1f
    val down = if (constraints.hasBoundedHeight) constraints.maxHeight.toFloat() / placeable.height else 1f
    val scale = min(1f, min(across, down))
    layout((placeable.width * scale).roundToInt(), (placeable.height * scale).roundToInt()) {
      placeable.placeWithLayer(0, 0) {
        scaleX = scale
        scaleY = scale
        transformOrigin = TransformOrigin(0f, 0f)
      }
    }
  }
