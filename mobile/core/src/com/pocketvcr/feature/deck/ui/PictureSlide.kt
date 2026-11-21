package com.pocketvcr.feature.deck.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.tape.CropCentre
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The way a cropped picture has some of its video left over, which is the way a finger slides it. */
internal enum class SlideAxis {
  Horizontal,
  Vertical,
}

/** The picture on screen can be slid along [axis]. It is drawn at [aspect], its width over its height. */
@Immutable
internal data class Slide(
  val axis: SlideAxis,
  val aspect: Float,
)

/** A crop that keeps more of the video than this cuts too little to slide. */
private const val WholeShare = 0.995f

/**
 * The way a crop to [crop] cuts a [size] video, and the share of the video it keeps along that way.
 * Null when the video is already the crop's shape, or has no size.
 */
internal fun cropCut(
  size: IntSize,
  crop: PictureRatio,
): Pair<SlideAxis, Float>? {
  if (size.width <= 0 || size.height <= 0) return null
  return cropCut(size.width.toFloat() / size.height, crop)
}

/** [cropCut] of a video whose width over its height is [video]. */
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
 * How the video under the counter can be slid, or null when its crop leaves nothing over or there
 * is no crop. The crop is the one on screen, so the picture slides under ZOOM as under a shape.
 */
internal val PlayerModel.State.slide: Slide?
  get() {
    val crop = cropOnScreen ?: return null
    val size = playing.getOrNull(part)?.let(sizes::get) ?: return null
    return cropCut(size, crop)?.let { Slide(it.first, crop.aspect) }
  }

/**
 * Where each video's crop is cut from, as a finger slides the picture on the television.
 * The deck is told of every move and the shelf once, when the finger lifts.
 */
internal class PictureSlides(
  private val appScope: CoroutineScope,
  private val repository: TapeRepository,
  private val deck: Deck,
  private val state: StateFlow<PlayerModel.State>,
  private val tape: () -> TapeId?,
) {
  private val at = mutableMapOf<PartId, Float>()
  private var moved: PartId? = null

  /** Takes each part's stored place once. After that the place is this class's, as the look is the Model's. */
  fun follow(parts: List<TapePart>) {
    parts.forEach { if (it.id !in at) at[it.id] = it.cropAt }
  }

  /**
   * [by] is how far the finger moved, as a share of the picture's length along the way it slides.
   * The picture follows the finger, so the crop moves the other way over the video.
   */
  fun slide(by: Float) {
    val current = state.value
    val crop = current.cropOnScreen ?: return
    val part = current.playing.getOrNull(current.part) ?: return
    val kept = current.sizes[part]?.let { cropCut(it, crop) }?.second ?: return
    val from = at[part] ?: CropCentre
    val to = (from - by * kept / (1f - kept)).coerceIn(0f, 1f)
    if (to == from) return
    if (moved != part) settle()
    at[part] = to
    moved = part
    deck.setCropAt(part, to)
  }

  /** Stores the place of the video that was slid. */
  fun settle() {
    val part = moved ?: return
    moved = null
    val id = tape() ?: return
    val to = at[part] ?: return
    appScope.launch { repository.setCropAt(id, part, to) }
  }
}
