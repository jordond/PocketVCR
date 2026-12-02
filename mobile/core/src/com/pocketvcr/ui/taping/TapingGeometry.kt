package com.pocketvcr.ui.taping

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.pocketvcr.ui.sleeve.CassetteOnEndDegrees
import com.pocketvcr.ui.sleeve.SleeveLayout
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.takeover.CassetteAspect
import com.pocketvcr.ui.takeover.CassettePose
import com.pocketvcr.ui.takeover.overlayCassetteWidth
import com.pocketvcr.ui.takeover.overlayStageWidth
import com.pocketvcr.ui.takeover.sleevedPose

/**
 * Scales against the sleeve on the shelf.
 */
internal const val StageSleeveScale: Float = 1.4f
private const val StageSleeveCenterX = 0.5f
private const val StageSleeveCenterY = 0.365f
private const val RestCenterY = 0.77f
private const val RestScale = 0.9f

// Where the cassette rests in an add of several, clear of the progress card, so its label can be seen filling.
private const val RaisedRestCenterY = 0.61f

// Fractions of the sleeve's width and height, until the sleeve has measured its own.
private val DefaultWindowInSleeve = Rect(0.087f, 0.129f, 0.913f, 0.454f)

/**
 * Holds the overlay's own pixels. [window] is from the sleeve's top left. A video from the system picker has no
 * [cell]. [landing] is null until the shelf has laid it out. [stageTop] is the highest the sleeve may stand, under the
 * headline, and 0 until the headline has been laid out. [raised] rests the cassette higher, for an add of several.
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
  val raised: Boolean = false,
) {
  // The same cassette the takeover lays out, so a pose here is a pose there.
  val cassetteWidth: Float = overlayCassetteWidth(container.width, cassetteMax)
  val cassetteHeight: Float = cassetteWidth * CassetteAspect

  val stageWidth: Float = overlayStageWidth(container.width, cassetteMax)

  /**
   * Gives the window pixel at [x], a share of the way across the stage.
   */
  fun acrossStage(x: Float): Float = container.width / 2f + (x - StageSleeveCenterX) * stageWidth

  private val stageSleeve: Size = sleeve.sleeve.size * StageSleeveScale

  // A tall phone puts the headline lower than its share of the height allows for, so the sleeve stands just under it.
  val stageCenter: Offset =
    Offset(
      container.width * StageSleeveCenterX,
      maxOf(container.height * StageSleeveCenterY, stageTop + stageSleeve.height / 2f),
    )

  val centred: Offset = stageCenter - Offset(stageSleeve.width, stageSleeve.height) / 2f

  val aside: Offset =
    Offset(
      x = (container.width - stageSleeve.width - sleeve.cassette.width * StageSleeveScale) / 2f,
      y = stageCenter.y - stageSleeve.height / 2f,
    )

  val restPose: CassettePose =
    CassettePose(
      Offset(container.width / 2f, container.height * if (raised) RaisedRestCenterY else RestCenterY),
      RestScale,
    )

  /**
   * Stays 1 unless the shelf was laid out anew.
   */
  val landingScale: Float =
    landing?.takeIf { sleeve.sleeve.width > 0f }?.let { it.sleeve.width / sleeve.sleeve.width } ?: 1f

  val landingPose: CassettePose? = landing?.takeIf { cassetteWidth > 0f }?.sleevedPose(cassetteWidth)

  fun sleeveTopLeft(
    center: Offset,
    scale: Float,
  ): Offset = center - Offset(sleeve.sleeve.width, sleeve.sleeve.height) * (scale / 2f)

  fun windowAt(
    topLeft: Offset,
    scale: Float,
  ): Rect = Rect(topLeft + window.topLeft * scale, window.size * scale)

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
     * Converts root coordinates into the overlay's own, which start at [rootOffset].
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
      raised: Boolean = false,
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
        raised = raised,
      )
  }
}
