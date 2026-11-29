package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.look.PictureRatio

internal enum class SlideAxis {
  Horizontal,
  Vertical,
}

@Immutable
internal data class PictureSlide(
  val axis: SlideAxis,
  /**
   * Aspect ratio of the picture as drawn (width over height).
   */
  val aspect: Float,
)

// A crop that keeps more of the video than this cuts too little to slide.
private const val WholeShare = 0.995f

internal fun cropCut(
  size: IntSize,
  crop: PictureRatio,
): Pair<SlideAxis, Float>? {
  if (size.width <= 0 || size.height <= 0) return null
  return cropCut(size.width.toFloat() / size.height, crop)
}

internal fun cropCut(
  video: Float,
  crop: PictureRatio,
): Pair<SlideAxis, Float>? {
  val cut =
    if (video > crop.aspect) {
      SlideAxis.Horizontal to crop.aspect / video
    } else {
      SlideAxis.Vertical to video / crop.aspect
    }
  return cut.takeIf { it.second < WholeShare }
}

/**
 * The crop is the one on screen, so the picture slides under ZOOM as under a shape.
 */
internal val PlayerModel.State.slide: PictureSlide?
  get() {
    val crop = cropOnScreen ?: return null
    val size = tape.playing.getOrNull(deck.part)?.let(tape.sizes::get) ?: return null
    return cropCut(size, crop)?.let { PictureSlide(it.first, crop.aspect) }
  }
