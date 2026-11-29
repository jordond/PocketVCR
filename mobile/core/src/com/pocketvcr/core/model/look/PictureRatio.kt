package com.pocketvcr.core.model.look

import androidx.compose.runtime.Immutable

@Immutable
internal data class PictureRatio(
  val width: Int,
  val height: Int,
) {
  val aspect: Float get() = width.toFloat() / height
}

/**
 * Gives the television's tube lying wide and standing tall. ZOOM crops what is played to the one the set is
 * in. They are the screen's ratios and not picture shapes: [PictureShape]'s names are stored, and no copy is
 * ever cut to the screen.
 */
internal val WideTube = PictureRatio(4, 3)

internal val TallTube = PictureRatio(3, 4)
