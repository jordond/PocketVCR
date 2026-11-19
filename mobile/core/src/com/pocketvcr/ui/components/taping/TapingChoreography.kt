package com.pocketvcr.ui.components.taping

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import com.pocketvcr.ui.components.OriginKind
import com.pocketvcr.ui.components.takeover.CassetteFrame
import com.pocketvcr.ui.components.takeover.CassettePose
import com.pocketvcr.ui.components.takeover.SpringCurve
import com.pocketvcr.ui.components.takeover.centeredRect
import com.pocketvcr.ui.components.takeover.easeBoth
import com.pocketvcr.ui.components.takeover.mix
import com.pocketvcr.ui.components.takeover.segment
import com.pocketvcr.ui.theme.Motion

private val StageStarts = TapingStage.entries.map { it.start.inWholeMilliseconds.toFloat() }
private val StageLengths = TapingStage.entries.map { it.length.inWholeMilliseconds.toFloat() }

private val RollingStart = StageStarts[TapingStage.Rolling.ordinal]
private val SleevingStart = StageStarts[TapingStage.Sleeving.ordinal]
private val ShelvingStart = StageStarts[TapingStage.Shelving.ordinal]
private val LandedStart = StageStarts[TapingStage.Landed.ordinal]

private const val ArrivalScale = 0.6f

/** How long the sleeve takes to fade onto a spine or a card that it has shrunk onto. */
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

/** Where the copy of the sleeve is: its top left, and its size against the sleeve on the shelf. */
@Immutable
internal data class TapingSleeveFrame(
  val topLeft: Offset,
  val scale: Float,
  val alpha: Float,
)

/**
 * All the timing and geometry of the taping as pure functions of the step and its progress.
 * Every curve is a function of the time since the run began, which a step and its progress stand
 * for, so what one step ends on is what the next begins on. Progress outside 0..1 is clamped.
 *
 * With [reducedMotion] nothing travels or springs: the sleeve and the cassette fade in at rest with
 * the yellow ground and fade out with it, over the shelf with the sleeve in its slot.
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
   * The sleeve pops in round the picture, steps aside for the tape, and once the tape is in it
   * shrinks onto its slot on the shelf. Without a slot to land on it stays where it stepped to.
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

  /**
   * The cassette pops in flat under the sleeve, turns on end beside the sleeve as its sleeve steps
   * aside, slides into it as its shadow closes, and rides in it to the shelf, where it ends as the
   * takeover's cassette starts.
   */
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
   * The picture in flight from its cell to the sleeve's window, which it then follows while the
   * sleeve springs. A picture with no cell grows from the middle of that window instead. Once the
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
   * A later video's picture flying from its [from] cell, in the overlay's pixels, to the sleeve's
   * window as it rests while tapes are rolled. It fades as it flies, and with reduced motion it
   * only fades in the window.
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

  /** How far the picture has lifted off the grid, from 0 to 1, which is how much of its shadow shows. */
  fun pictureLift(
    stage: TapingStage,
    progress: Float,
  ): Float = if (reducedMotion) 0f else segment(millis(stage, progress), 0f, PictureLiftEnd)

  /** How much of the tape has been wound into the cassette, from 0 to 1. */
  fun wound(
    stage: TapingStage,
    progress: Float,
  ): Float = if (reducedMotion) 1f else Motion.EaseOut.transform(segment(millis(stage, progress), WindStart, WindEnd))

  fun nameReveal(
    stage: TapingStage,
    progress: Float,
  ): Float = segment(millis(stage, progress), NameStart, NameEnd)

  /** The scale of star [index], which pops in while the tape is rolled and shrinks away as it is sleeved. */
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
   * Whether the sleeve and its tape are still drawn once they are on the shelf: they fade onto a
   * spine or a card that the shelf fades in under them. A sleeve on the shelf is drawn there.
   */
  val fadesOnShelf: Boolean
    get() = !reducedMotion && geometry.landing?.kind == OriginKind.Fitted

  /** The sleeve and its tape until the shelf draws them, or fading onto a spine or a card as it does. */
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

/** The time since the run began at [progress] of [stage], in milliseconds, with no hold counted. */
private fun millis(
  stage: TapingStage,
  progress: Float,
): Float = StageStarts[stage.ordinal] + progress.coerceIn(0f, 1f) * StageLengths[stage.ordinal]
