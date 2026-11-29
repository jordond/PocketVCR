package com.pocketvcr.feature.library.ui.shelf.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin

/**
 * Puts the face's point at [origin] (fractions of its laid out size) at [pivot], then scales it by
 * [scale], turns it [turn] degrees about its upright axis and tilts it [tilt] degrees in the screen's
 * plane, all about that point.
 */
@Immutable
internal data class FacePose(
  val pivot: Offset,
  val origin: TransformOrigin,
  val scale: Float,
  val turn: Float,
  val tilt: Float,
)

/**
 * Draws each face while it turns less than a quarter from the screen. [camera] is in pixels.
 */
@Immutable
internal data class CasePose(
  val spine: FacePose,
  val front: FacePose,
  val camera: Float,
)
