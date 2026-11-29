package com.pocketvcr.ui.taping

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.ui.drawing.centeredRect
import com.pocketvcr.ui.sequence.SpringCurve
import com.pocketvcr.ui.sequence.easeBoth
import com.pocketvcr.ui.sequence.mix
import com.pocketvcr.ui.sequence.segment
import com.pocketvcr.ui.sleeve.OriginKind
import com.pocketvcr.ui.takeover.CassetteFrame
import com.pocketvcr.ui.takeover.CassettePose

private val StageStarts = TapingStage.entries.map { it.start.inWholeMilliseconds.toFloat() }
private val StageLengths = TapingStage.entries.map { it.length.inWholeMilliseconds.toFloat() }

private val RollingStart = StageStarts[TapingStage.Rolling.ordinal]
private val SleevingStart = StageStarts[TapingStage.Sleeving.ordinal]
private val ShelvingStart = StageStarts[TapingStage.Shelving.ordinal]
private val LandedStart = StageStarts[TapingStage.Landed.ordinal]

private const val ArrivalScale = 0.6f

private const val FittedFadeLength = 200f
private const val YellowInEnd = 300f
private const val YellowOutLead = 50f
private const val YellowOutLength = 400f
private const val PictureLiftEnd = 150f
private const val FlightStart = 60f
private const val FlightEnd = 480f
private const val SleevePopStart = 200f
private const val HeadlineInEnd = 500f
private const val HeadlineOutLead = 100f
private const val HeadlineOutLength = 200f
private const val ShellPopLength = 450f
private const val WindStart = 850f
private const val WindEnd = 1700f
private const val NameStart = 1150f
private const val NameEnd = 1650f
private const val StarPopLength = 350f
private const val StarShrinkLength = 150f
private const val TurnLength = 500f
private const val SlideLength = 350f

private val StarStarts = floatArrayOf(1250f, 1450f)

internal const val TapingStarCount = 2

@Immutable
internal data class TapingSleeveFrame(
  val topLeft: Offset,
  val scale: Float,
  val alpha: Float,
)

/**
 * Runs every curve on the time since the run began, so what one step ends on is what the next begins on. Progress
 * outside 0..1 is clamped. With [reducedMotion] nothing travels or springs: the sleeve and the cassette fade in at rest
 * with the yellow ground and fade out with it.
 */
internal class TapingChoreography(
  val geometry: TapingGeometry,
  val reducedMotion: Boolean,
) {
  private val sleevePop = SpringCurve(Motion.Pop, RollingStart - SleevePopStart)
  private val shellPop = SpringCurve(Motion.Pop, ShellPopLength)
  private val starPop = SpringCurve(Motion.Pop, StarPopLength)

  fun yellowAlpha(
    stage: TapingStage,
    progress: Float,
  ): Float {
    val t = millis(stage, progress)
    if (reducedMotion) return stillAlpha(t)
    val clearing = ShelvingStart - YellowOutLead
    return segment(t, 0f, YellowInEnd) * (1f - segment(t, clearing, clearing + YellowOutLength))
  }

  fun headlineAlpha(
    stage: TapingStage,
    progress: Float,
  ): Float {
    val t = millis(stage, progress)
    if (reducedMotion) return stillAlpha(t)
    val leaving = ShelvingStart - HeadlineOutLead
    return segment(t, SleevePopStart, HeadlineInEnd) * (1f - segment(t, leaving, leaving + HeadlineOutLength))
  }

  /**
   * Leaves the sleeve where it stepped to when there is no slot to land on.
   */
  fun sleeve(
    stage: TapingStage,
    progress: Float,
  ): TapingSleeveFrame {
    val t = millis(stage, progress)
    if (reducedMotion) {
      return TapingSleeveFrame(geometry.centred, StageSleeveScale, stillAlpha(t))
    }
    return when {
      t < SleevingStart -> {
        val scale = StageSleeveScale * mix(ArrivalScale, 1f, sleevePop.at(segment(t, SleevePopStart, RollingStart)))
        TapingSleeveFrame(
          topLeft = geometry.sleeveTopLeft(geometry.stageCenter, scale),
          scale = scale,
          alpha = if (t >= SleevePopStart) 1f else 0f,
        )
      }
      t < ShelvingStart -> {
        val stepped = easeBoth(segment(t, SleevingStart, SleevingStart + TurnLength))
        TapingSleeveFrame(lerp(geometry.centred, geometry.aside, stepped), StageSleeveScale, alpha = 1f)
      }
      else -> {
        val shelved = shelved(t)
        val landing = geometry.landing
        TapingSleeveFrame(
          topLeft = if (landing != null) lerp(geometry.aside, landing.sleeve.topLeft, shelved) else geometry.aside,
          scale = if (landing != null) mix(StageSleeveScale, geometry.landingScale, shelved) else StageSleeveScale,
          alpha = landedAlpha(stage, t),
        )
      }
    }
  }

  fun cassette(
    stage: TapingStage,
    progress: Float,
  ): CassetteFrame {
    val t = millis(stage, progress)
    val rest = geometry.restPose
    if (reducedMotion) return CassetteFrame(rest, stillAlpha(t), lift = 1f, seated = false)
    val turnEnd = SleevingStart + TurnLength
    return when {
      t < SleevingStart -> {
        val popped = mix(ArrivalScale, 1f, shellPop.at(segment(t, RollingStart, RollingStart + ShellPopLength)))
        CassetteFrame(
          pose = rest.copy(scale = rest.scale * popped),
          alpha = if (t >= RollingStart) 1f else 0f,
          lift = 1f,
          seated = false,
        )
      }
      t < turnEnd -> {
        val pulled = geometry.sleevedPose(geometry.aside, StageSleeveScale, pull = 1f)
        val turn = segment(t, SleevingStart, turnEnd)
        val eased = easeBoth(turn)
        CassetteFrame(
          pose =
            CassettePose(
              center =
                Offset(
                  x = mix(rest.center.x, pulled.center.x, Motion.EaseOut.transform(turn)),
                  y = mix(rest.center.y, pulled.center.y, eased),
                ),
              scale = mix(rest.scale, pulled.scale, eased),
              rotation = mix(rest.rotation, pulled.rotation, eased),
            ),
          alpha = 1f,
          lift = 1f,
          seated = false,
        )
      }
      t < ShelvingStart -> {
        val pull = 1f - easeBoth(segment(t, turnEnd, turnEnd + SlideLength))
        val pose = geometry.sleevedPose(geometry.aside, StageSleeveScale, pull)
        CassetteFrame(pose, alpha = 1f, lift = pull, seated = false)
      }
      else -> {
        val sleeved = geometry.sleevedPose(geometry.aside, StageSleeveScale, pull = 0f)
        val landed = geometry.landingPose
        val shelved = shelved(t)
        CassetteFrame(
          pose =
            if (landed != null) {
              CassettePose(
                center = lerp(sleeved.center, landed.center, shelved),
                scale = mix(sleeved.scale, landed.scale, shelved),
                rotation = landed.rotation,
              )
            } else {
              sleeved
            },
          alpha = landedAlpha(stage, t),
          lift = 0f,
          seated = false,
        )
      }
    }
  }

  /**
   * Flies the picture from its cell to the sleeve's window, or grows it from the window's middle with no cell. Once the
   * sleeve is printed its own window shows the picture, and this one is gone.
   */
  fun picture(
    stage: TapingStage,
    progress: Float,
  ): PictureFrame {
    val t = millis(stage, progress)
    val sleeve = sleeve(stage, progress)
    val window = geometry.windowAt(sleeve.topLeft, sleeve.scale)
    if (reducedMotion || t >= RollingStart) return PictureFrame(window, 0f)
    val cell = geometry.cell
    val flown = Motion.EaseOut.transform(segment(t, FlightStart, FlightEnd))
    return if (cell != null) {
      PictureFrame(lerp(cell, window, flown), 1f)
    } else {
      val printed = geometry.windowAt(geometry.centred, StageSleeveScale)
      val seed = centeredRect(printed.center, printed.width * ArrivalScale, printed.height * ArrivalScale)
      PictureFrame(lerp(seed, window, flown), segment(t, 0f, PictureLiftEnd))
    }
  }

  /**
   * Flies a later video's picture [from] its cell, in the overlay's pixels. With reduced motion it only fades in the
   * window.
   */
  fun flight(
    from: Rect,
    progress: Float,
  ): PictureFrame {
    val window = geometry.windowAt(geometry.centred, StageSleeveScale)
    val landed = progress.coerceIn(0f, 1f)
    if (reducedMotion) return PictureFrame(window, 1f - landed)
    return PictureFrame(lerp(from, window, Motion.EaseOut.transform(landed)), 1f - landed)
  }

  fun pictureLift(
    stage: TapingStage,
    progress: Float,
  ): Float = if (reducedMotion) 0f else segment(millis(stage, progress), 0f, PictureLiftEnd)

  fun wound(
    stage: TapingStage,
    progress: Float,
  ): Float = if (reducedMotion) 1f else Motion.EaseOut.transform(segment(millis(stage, progress), WindStart, WindEnd))

  fun nameReveal(
    stage: TapingStage,
    progress: Float,
  ): Float = segment(millis(stage, progress), NameStart, NameEnd)

  fun starScale(
    index: Int,
    stage: TapingStage,
    progress: Float,
  ): Float {
    val t = millis(stage, progress)
    val start = StarStarts[index]
    val popped =
      if (reducedMotion) {
        if (t >= start) 1f else 0f
      } else {
        starPop.at(segment(t, start, start + StarPopLength))
      }
    return popped * (1f - segment(t, SleevingStart, SleevingStart + StarShrinkLength))
  }

  /**
   * Fades the sleeve onto a spine or a card the shelf fades in under it. A sleeve on the shelf is drawn there instead.
   */
  val fadesOnShelf: Boolean
    get() = !reducedMotion && geometry.landing?.kind == OriginKind.Fitted

  private fun landedAlpha(
    stage: TapingStage,
    t: Float,
  ): Float =
    when {
      !stage.onShelf(reducedMotion) -> 1f
      fadesOnShelf -> 1f - segment(t, LandedStart, LandedStart + FittedFadeLength)
      else -> 0f
    }

  private fun shelved(t: Float): Float = easeBoth(segment(t, ShelvingStart, LandedStart))

  private fun stillAlpha(t: Float): Float = segment(t, 0f, YellowInEnd) * (1f - segment(t, ShelvingStart, LandedStart))
}

// No hold is counted.
private fun millis(
  stage: TapingStage,
  progress: Float,
): Float = StageStarts[stage.ordinal] + progress.coerceIn(0f, 1f) * StageLengths[stage.ordinal]
