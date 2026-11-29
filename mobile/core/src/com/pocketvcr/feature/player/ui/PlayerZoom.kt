package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.tape.play.ShapeCut
import com.pocketvcr.core.model.tape.play.shapeCut
import kotlin.time.Duration.Companion.seconds

internal val ZoomHold = 2.seconds

internal enum class PlayerZoomKey {
  Off,
  On,

  Dead,
}

/**
 * Aspect ratio of the picture as its shape crops it, before ZOOM (width over height). The television stands tall or
 * lies wide to suit it.
 */
internal val PlayerModel.State.shapedAspect: Float
  get() = look.shape.crop?.aspect ?: tape.pictureAspect

private val PlayerModel.State.zoomable: Boolean
  get() {
    val tube = chrome.tube
    val played = tape.playing.map(tape.sizes::get)
    if (shapeCut(tube, played) == ShapeCut.None) return false
    val shape = look.shape.crop
    if (shape != null) return shape != tube
    val known = played.filterNotNull()
    return if (known.isEmpty()) cropCut(tape.pictureAspect, tube) != null else known.any { cropCut(it, tube) != null }
  }

internal val PlayerModel.State.zoomKey: PlayerZoomKey
  get() =
    when {
      !zoomable -> PlayerZoomKey.Dead
      chrome.zoom -> PlayerZoomKey.On
      else -> PlayerZoomKey.Off
    }

internal val PlayerModel.State.screenCrop: PictureRatio?
  get() = chrome.tube.takeIf { chrome.zoom && zoomable && !chrome.fullscreen }

internal val PlayerModel.State.cropOnScreen: PictureRatio?
  get() = screenCrop ?: look.shape.crop
