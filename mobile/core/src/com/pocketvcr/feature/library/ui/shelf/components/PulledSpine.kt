package com.pocketvcr.feature.library.ui.shelf.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import com.pocketvcr.core.model.tape.TapeId

/**
 * Holds [spine] in root coordinates as laid out, and [tiltDegrees] about the spine's bottom right corner
 * (the tape that leans).
 */
@Immutable
internal data class PulledSpine(
  val tape: TapeId,
  val spine: Rect,
  val tiltDegrees: Float = 0f,
  // Played, so on the shelf's return it is shown at rest, with no pull.
  val settled: Boolean = false,
)
