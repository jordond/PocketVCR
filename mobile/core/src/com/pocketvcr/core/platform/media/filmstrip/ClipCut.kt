package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.tape.CropCentre
import com.pocketvcr.core.model.tape.NoZoom
import com.pocketvcr.core.model.tape.play.cutUnits
import dev.jordond.filmstrip.effect.EffectSpec
import dev.jordond.filmstrip.effects.geometry.Crop
import dev.jordond.filmstrip.effects.geometry.CropRect
import dev.jordond.filmstrip.geometry.Anchor
import dev.jordond.filmstrip.geometry.AspectRatio
import dev.jordond.filmstrip.geometry.NormalizedRect

/**
 * Cuts a video to [ratio] at clip scope, ahead of its date stamp, so the stamp lands on the kept picture.
 * With [size], given only when a tape's parts differ in size, the cut is a centred region of even whole
 * pixels in the exact ratio, with no clip scaled. Without it the clip is cut by aspect.
 *
 * The region works around filmstrip's ffmpeg backend refusing a join of clip-scope crops at different
 * sizes (`StampAndFrameRenderedTest`). filmstrip 0.6.0 still refused it (run 2026-11-20). The fix is
 * filmstrip `d80848dc9`, not yet in a release. Once a release joins them, cut every clip by aspect and
 * delete `cutRegion`, `CutRegion` (with `toRect` and `CutSlack`), `ShapeCut.Exact` and `cutUnits`,
 * `Cutting.how` and [size]. In the tests delete the `cutRegion` tests of `FrameSizeTest`,
 * `create_croppedShapeOnPartsOfDifferentSizes`, `create_croppedShapeWithOnePartOfNoKnownSize`,
 * `mixes(known = false)` and `tapeScopeCrop_...`, and re-express `TapeLayoutTest`'s two `CropRect`
 * assertions on the frame size. `PlayedSize` and `ResolvedPart.size` stay: they size the frame.
 */
internal fun clipCut(
  ratio: PictureRatio?,
  size: IntSize? = null,
  at: Float = CropCentre,
): List<EffectSpec> {
  if (ratio == null) return emptyList()
  // Only one way has anything left over, and filmstrip reads the anchor along that way alone.
  val cut =
    size?.let { cutRegion(it, ratio, at) }
      ?: return listOf(Crop(AspectRatio(ratio.width, ratio.height), anchor = Anchor(at, at)))
  return listOf(CropRect(cut.toRect(size)))
}

/**
 * Cuts a zoomed video of [size] at clip scope: to [ratio], or with none to the video's own shape. Null
 * when the picture is too small to cut closer, and the video is then cut as one not zoomed is.
 */
internal fun zoomCut(
  ratio: PictureRatio?,
  size: IntSize,
  zoom: Float,
  at: Float,
  across: Float,
): List<EffectSpec>? {
  val cut = if (ratio != null) cutRegion(size, ratio, at, across, zoom) else zoomRegion(size, zoom, at, across)
  return cut?.let { listOf(CropRect(it.toRect(size))) }
}

internal class CutRegion(
  val left: Int,
  val top: Int,
  val size: IntSize,
) {
  /**
   * Filmstrip truncates each fraction to pixels, so a quarter pixel of slack lands on the whole size.
   */
  fun toRect(of: IntSize): NormalizedRect =
    NormalizedRect(
      left = left.toFloat() / of.width,
      top = top.toFloat() / of.height,
      right = minOf(1f, (left + size.width + CutSlack) / of.width),
      bottom = minOf(1f, (top + size.height + CutSlack) / of.height),
    )
}

private const val CutSlack = 0.25f

/**
 * Cuts the biggest region of [size] exactly in [ratio], in even whole pixels, at [at] of what is left
 * over (0 left or top, 1 right or bottom), or null when the picture is too small. Each side is a whole
 * multiple of twice the ratio's, so a canvas of the ratio around the region is the region itself and
 * the tape's frame is the same whichever clip comes first.
 *
 * A [zoom] above 1 cuts a region that many times smaller, of at least one unit. [at] places the cut the
 * way the ratio leaves some of the picture over, and [across] the other way, which only a zoom leaves
 * room along. A picture already in the ratio takes [at] from left to right.
 */
internal fun cutRegion(
  size: IntSize,
  ratio: PictureRatio,
  at: Float = CropCentre,
  across: Float = CropCentre,
  zoom: Float = NoZoom,
): CutRegion? {
  val whole = cutUnits(size, ratio)
  if (whole < 1) return null
  val units = if (zoom > NoZoom) (whole / zoom).toLong().coerceAtLeast(1) else whole
  val width = 2L * ratio.width * units
  val height = 2L * ratio.height * units
  val wider = size.width.toLong() * ratio.height
  val taller = size.height.toLong() * ratio.width
  val zoomed = zoom > NoZoom
  // Not zoomed, whole pixels leave a little over the other way too, and that stays centred.
  val other = if (zoomed) across else CropCentre
  val alongWidth =
    when {
      wider > taller -> at
      taller > wider -> other
      else -> if (zoomed) at else CropCentre
    }
  return CutRegion(
    left = ((size.width - width) * alongWidth).toInt() / 2 * 2,
    top = ((size.height - height) * (if (taller > wider) at else other)).toInt() / 2 * 2,
    size = IntSize(width.toInt(), height.toInt()),
  )
}

/**
 * Cuts a region of [size] in the picture's own shape, [zoom] times smaller, in even whole pixels: [at]
 * of the way from left to right and [across] from top to bottom. Null when the picture is too small.
 */
internal fun zoomRegion(
  size: IntSize,
  zoom: Float,
  at: Float = CropCentre,
  across: Float = CropCentre,
): CutRegion? {
  val width = (size.width / zoom).toInt() / 2 * 2
  val height = (size.height / zoom).toInt() / 2 * 2
  if (width < 2 || height < 2) return null
  return CutRegion(
    left = ((size.width - width) * at).toInt() / 2 * 2,
    top = ((size.height - height) * across).toInt() / 2 * 2,
    size = IntSize(width, height),
  )
}
