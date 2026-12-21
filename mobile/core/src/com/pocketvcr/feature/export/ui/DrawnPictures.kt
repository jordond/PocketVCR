package com.pocketvcr.feature.export.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Follows the preview pictures the screen draws, so a replaced one is closed only once nothing can draw it. A frame can
 * hold a picture longer than the Model's state does, and the screen can be about to draw a state the Model has left, so
 * both are told here. Calls [onChange] when a picture may have become free.
 */
internal class DrawnPictures(
  private val onChange: () -> Unit,
) {
  private val drawn = mutableListOf<ImageBitmap>()
  private var round = 0

  fun begin(picture: ImageBitmap) {
    drawn += picture
  }

  fun end(picture: ImageBitmap) {
    drawn -= picture
    onChange()
  }

  /**
   * The screen now shows the state whose [ExportModel.State.pictureRound] is [round].
   */
  fun applied(round: Int) {
    if (round == this.round) return
    this.round = round
    onChange()
  }

  /**
   * Whether [picture], which the state has been without since [round], is out of the screen's reach.
   */
  fun isFree(
    picture: ImageBitmap,
    round: Int,
  ): Boolean = this.round >= round && picture !in drawn
}

/**
 * Null where the pictures are nobody's to close, as in a preview.
 */
internal val LocalDrawnPictures: ProvidableCompositionLocal<DrawnPictures?> = staticCompositionLocalOf { null }

/**
 * Keeps [picture] open for as long as the caller draws it.
 */
@Composable
internal fun DrawnPictureEffect(picture: ImageBitmap?) {
  val pictures = LocalDrawnPictures.current
  DisposableEffect(pictures, picture) {
    if (picture != null) pictures?.begin(picture)
    onDispose { if (picture != null) pictures?.end(picture) }
  }
}
