package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.WideTube

@Immutable
internal data class PlayerChromeState(
  val pictureControls: Boolean = false,
  val remote: Boolean = false,
  val fullscreen: Boolean = false,
  val controlsVisible: Boolean = true,
  /**
   * Read from the settings once and the Model's from then on, as the look is, so two quick presses never meet a stored
   * value on its way back.
   */
  val zoom: Boolean = false,
  val zoomShown: Boolean = false,
  val tube: PictureRatio = WideTube,
)
