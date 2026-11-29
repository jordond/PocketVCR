package com.pocketvcr.ui.taping

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal val TapingFlightLength: Duration = 480.milliseconds

@Immutable
internal data class FlightCell(
  val bounds: Rect,
  val picture: ImageBitmap?,
)

@Immutable
internal data class TapingFlight(
  val cell: FlightCell,
  val progress: Float,
)

/**
 * Gives null for the first video, which the stage's own flight carries, and where there is no cell: a video from the
 * system picker, or one whose cell is off the screen.
 */
internal fun List<FlightCell?>.flightAt(index: Int): FlightCell? = if (index >= 1) getOrNull(index) else null
