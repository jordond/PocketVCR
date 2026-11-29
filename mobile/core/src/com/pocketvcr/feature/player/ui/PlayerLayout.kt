package com.pocketvcr.feature.player.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.DpSize
import com.pocketvcr.designsystem.window.WindowClass
import com.pocketvcr.designsystem.window.WindowPosture
import com.pocketvcr.ui.hardware.television.TelevisionMeasure
import com.pocketvcr.ui.hardware.television.TelevisionStance

internal enum class PlayerLayout {
  Fullscreen,

  Tabletop,

  TwoPane,

  Medium,

  Landscape,

  Portrait,
}

/**
 * Follows the window and never the device. A medium window wider than tall gets the phone's layout for a screen on its
 * side, since a deck spanning it leaves no room for the television over it. An expanded window taller than wide gets
 * the television over the deck. Half open with the fold standing up it keeps the two panes, one either side of the
 * fold.
 */
internal fun playerLayout(
  fullscreen: Boolean,
  window: WindowClass,
  widerThanTall: Boolean,
): PlayerLayout =
  when {
    fullscreen -> PlayerLayout.Fullscreen
    window.posture == WindowPosture.Tabletop && window.fold != null -> PlayerLayout.Tabletop
    window.twoPane && (widerThanTall || window.posture == WindowPosture.Book) -> PlayerLayout.TwoPane
    window.large && !widerThanTall -> PlayerLayout.Medium
    widerThanTall -> PlayerLayout.Landscape
    else -> PlayerLayout.Portrait
  }

/**
 * Stands tall only where the picture is upright, the layout has the television over the deck, and the picture comes out
 * larger in the tall tube than in the wide one. [aspect] is the picture's width over its height, before ZOOM. Beside
 * the deck, height limits the television, so standing it up gains almost nothing.
 */
internal fun stanceFor(
  aspect: Float,
  layout: PlayerLayout,
  room: DpSize,
  television: TelevisionMeasure,
): TelevisionStance {
  val stacked = layout == PlayerLayout.Portrait || layout == PlayerLayout.Medium
  if (aspect >= 1f || !stacked) return TelevisionStance.Wide
  val tall = television.tube(room, TelevisionStance.Tall).pictureArea(aspect)
  val wide = television.tube(room, TelevisionStance.Wide).pictureArea(aspect)
  return if (tall > wide) TelevisionStance.Tall else TelevisionStance.Wide
}

private fun Size.pictureArea(aspect: Float): Float {
  val width = minOf(width, height * aspect)
  return width * width / aspect
}
