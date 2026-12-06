package com.pocketvcr.ui.taping

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.pocketvcr.ui.sequence.mix
import com.pocketvcr.ui.sleeve.CassetteOnEndDegrees
import com.pocketvcr.ui.sleeve.SleeveLayout
import com.pocketvcr.ui.sleeve.SleeveOrigin
import com.pocketvcr.ui.sleeve.clamshellTape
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
private val DefaultWindowInCase = Rect(0.17f, 0.17f, 0.88f, 0.45f)

// Where the tape is held over the tray's posts before it drops onto them: a share of the case's height above, and a
// little larger.
private const val CaseRaise = 36f / 272f
private const val CaseRaisedScale = 1.08f
private const val OpenCaseFill = 0.92f

/**
 * Holds the overlay's own pixels. [window] is from the top left of the [box] the tape comes in: the sleeve, or the
 * members' case when [cased]. A video from the system picker has no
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
  val cased: Boolean = false,
) {
  /**
   * Gives the sleeve, or the shut case when [cased], in the cell's pixels.
   */
  val box: Rect = if (cased) sleeve.case else sleeve.sleeve

  // The same cassette the takeover lays out, so a pose here is a pose there.
  val cassetteWidth: Float = overlayCassetteWidth(container.width, cassetteMax)
  val cassetteHeight: Float = cassetteWidth * CassetteAspect

  val stageWidth: Float = overlayStageWidth(container.width, cassetteMax)

  /**
   * Gives the window pixel at [x], a share of the way across the stage.
   */
  fun acrossStage(x: Float): Float = container.width / 2f + (x - StageSleeveCenterX) * stageWidth

  /**
   * Gives what the sleeve is scaled by on the stage. The case lies open in twice its width, so on a narrow window it
   * stands smaller, to fit open across [OpenCaseFill] of the width.
   */
  val stageScale: Float =
    if (cased && box.width > 0f && container.width > 0f) {
      minOf(StageSleeveScale, container.width * OpenCaseFill / (2f * box.width))
    } else {
      StageSleeveScale
    }

  private val stageSleeve: Size = box.size * stageScale

  // A tall phone puts the headline lower than its share of the height allows for, so the sleeve stands just under it.
  val stageCenter: Offset =
    Offset(
      container.width * StageSleeveCenterX,
      maxOf(container.height * StageSleeveCenterY, stageTop + stageSleeve.height / 2f),
    )

  val centred: Offset = stageCenter - Offset(stageSleeve.width, stageSleeve.height) / 2f

  /**
   * Sets the sleeve to one side, so it and the cassette pulled out of it are centred together. The case's hinge is at
   * the middle, so its lid and tray lie open either side.
   */
  val aside: Offset =
    Offset(
      x =
        if (cased) {
          container.width / 2f
        } else {
          (container.width - stageSleeve.width - sleeve.cassette.width * StageSleeveScale) / 2f
        },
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
    landing?.takeIf { box.width > 0f }?.let { it.sleeve.width / box.width } ?: 1f

  val landingPose: CassettePose? = landing?.takeIf { cassetteWidth > 0f }?.sleevedPose(cassetteWidth)

  fun sleeveTopLeft(
    center: Offset,
    scale: Float,
  ): Offset = center - Offset(box.width, box.height) * (scale / 2f)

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

  /**
   * Stands the cassette on end on the posts of a case whose top left is at [topLeft], scaled by [scale]. It is
   * [raised] from 0, on the posts, to 1, held above them and a little larger.
   */
  fun casedPose(
    topLeft: Offset,
    scale: Float,
    raised: Float = 0f,
  ): CassettePose {
    val tape = clamshellTape(Rect(Offset.Zero, box.size))
    val rise = box.height * CaseRaise * raised
    return CassettePose(
      center = topLeft + (tape.center - Offset(0f, rise)) * scale,
      scale =
        (if (cassetteWidth > 0f) tape.height * scale / cassetteWidth else scale) * mix(1f, CaseRaisedScale, raised),
      rotation = CassetteOnEndDegrees,
    )
  }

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
      cased: Boolean = false,
    ): TapingGeometry =
      TapingGeometry(
        container = container,
        sleeve = sleeve,
        window =
          window ?: (if (cased) DefaultWindowInCase else DefaultWindowInSleeve).let { share ->
            val box = if (cased) sleeve.case else sleeve.sleeve
            Rect(share.left * box.width, share.top * box.height, share.right * box.width, share.bottom * box.height)
          },
        cell = cell?.translate(-rootOffset),
        landing = landing?.translate(-rootOffset),
        stageTop = stageTop,
        cassetteMax = cassetteMax,
        raised = raised,
        cased = cased,
      )
  }
}
