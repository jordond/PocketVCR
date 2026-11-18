package com.pocketvcr.ui.components.taping

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** How long one video's picture takes to fly from its cell to the sleeve. */
val TapingFlightLength: Duration = 480.milliseconds

/** The grid cell a video's picture leaves, in root coordinates, and the picture itself. */
@Immutable
data class FlightCell(
  val bounds: Rect,
  val picture: ImageBitmap?,
)

/** [cell]'s picture on its way, [progress] of the way from 0 to 1. */
@Immutable
data class TapingFlight(
  val cell: FlightCell,
  val progress: Float,
)

/**
 * The videos whose pictures fly in after the first, which the stage's own flight carries: the one
 * at [index] flies while it is the video being made ready. Null when there is no cell for it: a
 * video from the system picker, or one whose cell is off the screen.
 */
fun List<FlightCell?>.flightAt(index: Int): FlightCell? = if (index >= 1) getOrNull(index) else null
