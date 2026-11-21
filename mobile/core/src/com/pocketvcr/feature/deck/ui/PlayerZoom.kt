package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.tape.ShapeCut
import com.pocketvcr.core.domain.tape.shapeCut
import kotlin.time.Duration.Companion.seconds

/** How long the on-screen display says what the ZOOM key did. */
internal val ZoomHold = 2.seconds

/** What the ZOOM key reads, on the picture and on the remote. */
internal enum class ZoomKey {
  Off,
  On,

  /** There is nothing to fill the tube with, so a press does nothing. */
  Dead,
}

/** The width of the picture over its height as its shape leaves it, before ZOOM: what the television stands tall or lies wide for. */
internal val PlayerModel.State.shapedAspect: Float
  get() = look.shape.crop?.aspect ?: pictureAspect

/**
 * Whether ZOOM has anything to do on the tube as it stands. It has not when the tape's videos
 * cannot be cut, which is the layout's own rule ([shapeCut]), and when the picture already has the
 * tube's shape: it is cropped to it, or no video of the tape is any other shape.
 */
internal val PlayerModel.State.zoomable: Boolean
  get() {
    val played = playing.map(sizes::get)
    if (shapeCut(tube, played) == ShapeCut.None) return false
    val shape = look.shape.crop
    if (shape != null) return shape != tube
    val known = played.filterNotNull()
    return if (known.isEmpty()) cropCut(pictureAspect, tube) != null else known.any { cropCut(it, tube) != null }
  }

internal val PlayerModel.State.zoomKey: ZoomKey
  get() =
    when {
      !zoomable -> ZoomKey.Dead
      zoom -> ZoomKey.On
      else -> ZoomKey.Off
    }

/**
 * What the deck crops the picture on screen to: the tube's ratio while ZOOM is on and has
 * something to cut, and nothing in fullscreen, where there is no tube to fill.
 */
internal val PlayerModel.State.screenCrop: PictureRatio?
  get() = tube.takeIf { zoom && zoomable && !fullscreen }

/** The crop the picture on screen has: the screen's while ZOOM is on, else its shape's. It is the one a finger slides. */
internal val PlayerModel.State.cropOnScreen: PictureRatio?
  get() = screenCrop ?: look.shape.crop
