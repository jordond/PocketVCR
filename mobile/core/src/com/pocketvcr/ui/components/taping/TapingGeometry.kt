package com.pocketvcr.ui.components.taping

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.pocketvcr.ui.components.CassetteOnEndDegrees
import com.pocketvcr.ui.components.SleeveLayout
import com.pocketvcr.ui.components.SleeveOrigin
import com.pocketvcr.ui.components.takeover.CassetteAspect
import com.pocketvcr.ui.components.takeover.CassettePose
import com.pocketvcr.ui.components.takeover.overlayCassetteWidth
import com.pocketvcr.ui.components.takeover.overlayStageWidth
import com.pocketvcr.ui.components.takeover.sleevedPose

/** How much larger than on the shelf the sleeve is while the tape is made. */
internal const val StageSleeveScale: Float = 1.4f
private const val StageSleeveCenterX = 0.5f
private const val StageSleeveCenterY = 0.365f
private const val RestCenterY = 0.77f
private const val RestScale = 0.9f

/** The picture window of a sleeve as fractions of its width and height, until the sleeve has measured its own. */
private val DefaultWindowInSleeve = Rect(0.087f, 0.129f, 0.913f, 0.454f)

/**
 * Everything the taping choreography needs to know about the screen, in the overlay's own pixels:
 * its [container] size, the shelf's [sleeve] at the size it has on the shelf, the picture [window]
 * of that sleeve from the sleeve's top left, the grid [cell] the picture leaves, which a video from
 * the system picker does not have, and the sleeve on the shelf that the new one lands on
 * ([landing]), which is not known until the shelf has laid it out. [stageTop] is the highest the
 * sleeve may stand, under the headline, which is 0 until the headline has been laid out.
 */
@Immutable
internal data class TapingGeometry(
  val container: Size,
  val sleeve: SleeveLayout,
  val window: Rect,
  val cell: Rect?,
  val landing: SleeveOrigin?,
  val stageTop: Float = 0f,
  val cassetteMax: Float = Float.POSITIVE_INFINITY,
) {
  /** The same cassette the takeover lays out, so a pose here is a pose there. */
  val cassetteWidth: Float = overlayCassetteWidth(container.width, cassetteMax)
  val cassetteHeight: Float = cassetteWidth * CassetteAspect

  /** The width the decoration is set out on, centred in the window, which is all of a phone's. */
  val stageWidth: Float = overlayStageWidth(container.width, cassetteMax)

  /** Where a point [x] of the way across the stage is in the window. */
  fun acrossStage(x: Float): Float = container.width / 2f + (x - StageSleeveCenterX) * stageWidth

  private val stageSleeve: Size = sleeve.sleeve.size * StageSleeveScale

  /**
   * The centre of the sleeve while its tape is rolled under it. A tall phone puts the headline lower
   * than its share of the height allows for, so the sleeve then stands just under the headline.
   */
  val stageCenter: Offset =
    Offset(
      container.width * StageSleeveCenterX,
      maxOf(container.height * StageSleeveCenterY, stageTop + stageSleeve.height / 2f),
    )

  /** The top left of the sleeve at rest on [stageCenter]. */
  val centred: Offset = stageCenter - Offset(stageSleeve.width, stageSleeve.height) / 2f

  /** The top left of the sleeve once it has stepped aside, so that it and the tape pulled out of it are centred. */
  val aside: Offset =
    Offset(
      x = (container.width - stageSleeve.width - sleeve.cassette.width * StageSleeveScale) / 2f,
      y = stageCenter.y - stageSleeve.height / 2f,
    )

  val restPose: CassettePose = CassettePose(Offset(container.width / 2f, container.height * RestCenterY), RestScale)

  /** How large the sleeve on the shelf is against [sleeve], which is 1 unless the shelf was laid out anew. */
  val landingScale: Float =
    landing?.takeIf { sleeve.sleeve.width > 0f }?.let { it.sleeve.width / sleeve.sleeve.width } ?: 1f

  /** The cassette in its sleeve on the shelf, which is where the takeover picks it up. */
  val landingPose: CassettePose? = landing?.takeIf { cassetteWidth > 0f }?.sleevedPose(cassetteWidth)

  /** The top left of a sleeve of [scale] that is centred on [center]. */
  fun sleeveTopLeft(
    center: Offset,
    scale: Float,
  ): Offset = center - Offset(sleeve.sleeve.width, sleeve.sleeve.height) * (scale / 2f)

  /** The picture window of a sleeve of [scale] whose top left is at [topLeft]. */
  fun windowAt(
    topLeft: Offset,
    scale: Float,
  ): Rect = Rect(topLeft + window.topLeft * scale, window.size * scale)

  /** The cassette on end with [pull] of it pulled out of a sleeve of [scale] whose top left is at [topLeft]. */
  fun sleevedPose(
    topLeft: Offset,
    scale: Float,
    pull: Float,
  ): CassettePose =
    CassettePose(
      center = topLeft + sleeve.cassetteAt(pull).center * scale,
      scale = if (cassetteWidth > 0f) sleeve.cassette.height * scale / cassetteWidth else scale,
      rotation = CassetteOnEndDegrees,
    )

  companion object {
    /**
     * Converts the bounds the host reports in root coordinates into the overlay's own, which start
     * at [rootOffset]. [window] is the sleeve's picture window as the sleeve measured it.
     */
    fun of(
      container: Size,
      rootOffset: Offset,
      sleeve: SleeveLayout,
      window: Rect?,
      cell: Rect?,
      landing: SleeveOrigin?,
      stageTop: Float = 0f,
      cassetteMax: Float = Float.POSITIVE_INFINITY,
    ): TapingGeometry =
      TapingGeometry(
        container = container,
        sleeve = sleeve,
        window =
          window ?: Rect(
            DefaultWindowInSleeve.left * sleeve.sleeve.width,
            DefaultWindowInSleeve.top * sleeve.sleeve.height,
            DefaultWindowInSleeve.right * sleeve.sleeve.width,
            DefaultWindowInSleeve.bottom * sleeve.sleeve.height,
          ),
        cell = cell?.translate(-rootOffset),
        landing = landing?.translate(-rootOffset),
        stageTop = stageTop,
        cassetteMax = cassetteMax,
      )
  }
}
