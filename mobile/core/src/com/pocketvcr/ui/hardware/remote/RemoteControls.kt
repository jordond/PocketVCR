package com.pocketvcr.ui.hardware.remote

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.look.TapeSpeed

/**
 * [tracking] runs from -1 to 1 and [wear] from 0 to 1. [onIndexBack] winds to the start of this video, or of the one
 * before. [indexNumber] counts from 1: the video the deck is at, or winds to. [indexLive] is false on a tape of one,
 * whose index keys are dead, and [zoomLive] is false with nothing to fill the tube with, which makes the ZOOM key dead.
 * A null [onPutAway] leaves the remote without the put-away mark.
 */
@Immutable
internal data class RemoteControls(
  val tracking: Float,
  val wear: Float,
  val tapeSpeed: TapeSpeed,
  val onTracking: (Float) -> Unit,
  val onWear: (Float) -> Unit,
  val onTapeSpeed: (TapeSpeed) -> Unit,
  val onReset: () -> Unit,
  val onIndexBack: () -> Unit,
  val onIndexForward: () -> Unit,
  val indexNumber: Int,
  val indexLive: Boolean,
  val enabled: Boolean = true,
  val dateStamp: Boolean = true,
  val onDateStamp: (Boolean) -> Unit = {},
  val displayAlways: Boolean = false,
  val onDisplay: () -> Unit = {},
  val zoom: Boolean = false,
  val zoomLive: Boolean = true,
  val onZoom: () -> Unit = {},
  val onPutAway: (() -> Unit)? = null,
)

internal enum class RemoteControl {
  Tracking,
  Wear,
  Speed,
  Index,
  Stamp,
  Display,
  Zoom,
}
