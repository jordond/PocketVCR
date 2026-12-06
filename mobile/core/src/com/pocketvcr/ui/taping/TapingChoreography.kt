package com.pocketvcr.ui.taping

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.ui.drawing.centeredRect
import com.pocketvcr.ui.sequence.SpringCurve
import com.pocketvcr.ui.sequence.easeBoth
import com.pocketvcr.ui.sequence.easeIn
import com.pocketvcr.ui.sequence.easeOut
import com.pocketvcr.ui.sequence.mix
import com.pocketvcr.ui.sequence.segment
import com.pocketvcr.ui.sleeve.OriginKind
import com.pocketvcr.ui.takeover.CaseLidOpen
import com.pocketvcr.ui.takeover.CassetteFrame
import com.pocketvcr.ui.takeover.CassettePose

private val StageStarts = TapingStage.entries.map { it.start.inWholeMilliseconds.toFloat() }
private val StageLengths = TapingStage.entries.map { it.length.inWholeMilliseconds.toFloat() }

private val RollingStart = StageStarts[TapingStage.Rolling.ordinal]
private val SleevingStart = StageStarts[TapingStage.Sleeving.ordinal]
private val ShelvingStart = StageStarts[TapingStage.Shelving.ordinal]
private val LandedStart = StageStarts[TapingStage.Landed.ordinal]

private const val ArrivalScale = 0.6f

// A card of the stack, in shares of the stage's width, and how far each is set off and turned from the one before.
private const val StackCardWidth = 0.52f
private const val StackCardAspect = 4f / 3f
private const val StackSpread = 0.26f
private const val StackMostSpread = 0.7f
private const val StackTurn = 7f
private const val StackMostTurn = 20f
private const val DiveScale = 0.3f
private const val DiveAboveCenter = 0.2f
private const val DiveFadeFrom = 0.7f
private const val SleeveInLength = 150f

/**
 * How long the cassette takes to pop in at the start of [TapingStage.Rolling]. The beats begin after it.
 */
internal const val TapingShellPopMillis = 450L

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
private const val ShellPopLength = TapingShellPopMillis.toFloat()
private const val WindStart = 850f
private const val WindEnd = 1700f
private const val NameStart = 1150f
private const val NameEnd = 1650f
private const val StarPopLength = 350f
private const val StarShrinkLength = 150f
private const val TurnLength = 500f
private const val SlideLength = 350f

private val StarStarts = floatArrayOf(1250f, 1450f)

// The members' case fills the sleeving step: it opens as the tape swings in over the tray and turns on end, the tape
// drops onto the posts, and the lid shuts over it.
internal const val CaseSwingLength = 500f
internal const val CaseDropLength = 150f
internal const val CaseShutLength = 300f
private const val CaseOpenLength = 250f
private val CaseSwingEnd = SleevingStart + CaseSwingLength
private val CaseDropEnd = CaseSwingEnd + CaseDropLength

// The lid is edge on at a quarter turn: from there to shut it is drawn over the tape.
private const val LidEdgeOn = 90f

internal const val TapingStarCount = 2

/**
 * Holds where one video's card is drawn: its [center] and [size] in the overlay's pixels and its turn in degrees.
 */
@Immutable
internal data class CardFrame(
  val center: Offset,
  val size: Size,
  val rotation: Float,
  val alpha: Float,
)

/**
 * Places the sleeve, or the members' case when the geometry is cased.
 */
@Immutable
internal data class TapingSleeveFrame(
  val topLeft: Offset,
  val scale: Float,
  val alpha: Float,
)

@Immutable
internal data class TapingLidFrame(
  /**
   * Runs from 0, shut, to [CaseLidOpen].
   */
  val angle: Float,
  /**
   * Means the lid is drawn over the tape, from a quarter turn open to shut.
   */
  val covers: Boolean,
)

/**
 * Runs every curve on the time since the run began, so what one step ends on is what the next begins on. Progress
 * outside 0..1 is clamped. With [reducedMotion] nothing travels or springs: the sleeve and the cassette fade in at rest
 * with the yellow ground and fade out with it.
 */
internal class TapingChoreography(
  val geometry: TapingGeometry,
  val reducedMotion: Boolean,
  /**
   * Says the videos of an add of several are gathered into a stack and wound on one at a time. The sleeve then waits
   * for [TapingStage.Sleeving], and no picture flies to its window.
   */
  val gathers: Boolean = false,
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
  ): TapingSleeveFrame = sleeveAt(stage, millis(stage, progress))

  private fun sleeveAt(
    stage: TapingStage,
    t: Float,
  ): TapingSleeveFrame {
    if (reducedMotion) {
      return TapingSleeveFrame(geometry.centred, geometry.stageScale, stillAlpha(t))
    }
    if (gathers && t < ShelvingStart) {
      val stepped = easeBoth(segment(t, SleevingStart, SleevingStart + TurnLength))
      return TapingSleeveFrame(
        topLeft = lerp(geometry.centred, geometry.aside, stepped),
        scale = geometry.stageScale,
        alpha = segment(t, SleevingStart, SleevingStart + SleeveInLength),
      )
    }
    return when {
      t < SleevingStart -> {
        val scale = geometry.stageScale * mix(ArrivalScale, 1f, sleevePop.at(segment(t, SleevePopStart, RollingStart)))
        TapingSleeveFrame(
          topLeft = geometry.sleeveTopLeft(geometry.stageCenter, scale),
          scale = scale,
          alpha = if (t >= SleevePopStart) 1f else 0f,
        )
      }
      t < ShelvingStart -> {
        val stepped = easeBoth(segment(t, SleevingStart, SleevingStart + TurnLength))
        TapingSleeveFrame(lerp(geometry.centred, geometry.aside, stepped), geometry.stageScale, alpha = 1f)
      }
      else -> {
        val shelved = shelved(t)
        val landing = geometry.landing
        TapingSleeveFrame(
          topLeft = if (landing != null) lerp(geometry.aside, landing.sleeve.topLeft, shelved) else geometry.aside,
          scale =
            if (landing !=
              null
            ) {
              mix(geometry.stageScale, geometry.landingScale, shelved)
            } else {
              geometry.stageScale
            },
          alpha = landedAlpha(stage, t),
        )
      }
    }
  }

  /**
   * Gives null when the tape comes in a sleeve. The case is shut until the sleeving step, and shut again by its end.
   */
  fun lid(
    stage: TapingStage,
    progress: Float,
  ): TapingLidFrame? {
    if (!geometry.cased) return null
    val t = millis(stage, progress)
    val angle =
      if (reducedMotion || t < SleevingStart || t >= ShelvingStart) {
        0f
      } else {
        val opened = easeOut(segment(t, SleevingStart, SleevingStart + CaseOpenLength))
        val shut = easeIn(segment(t, CaseDropEnd, CaseDropEnd + CaseShutLength))
        CaseLidOpen * opened * (1f - shut)
      }
    return TapingLidFrame(angle, covers = angle <= LidEdgeOn)
  }

  fun cassette(
    stage: TapingStage,
    progress: Float,
  ): CassetteFrame {
    val t = millis(stage, progress)
    val rest = geometry.restPose
    if (reducedMotion) return CassetteFrame(rest, stillAlpha(t), lift = 1f, seated = false)
    if (geometry.cased && t >= SleevingStart) return casedCassette(stage, t)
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
        val pulled = geometry.sleevedPose(geometry.aside, geometry.stageScale, pull = 1f)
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
        val pose = geometry.sleevedPose(geometry.aside, geometry.stageScale, pull)
        CassetteFrame(pose, alpha = 1f, lift = pull, seated = false)
      }
      else -> {
        val sleeved = geometry.sleevedPose(geometry.aside, geometry.stageScale, pull = 0f)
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

  // Swings the tape in over the open tray, turning it on end, and drops it onto the posts. It goes to the shelf in the
  // shut case.
  private fun casedCassette(
    stage: TapingStage,
    t: Float,
  ): CassetteFrame {
    val rest = geometry.restPose
    val case = sleeveAt(stage, t)
    if (t >= ShelvingStart) {
      return CassetteFrame(
        geometry.casedPose(case.topLeft, case.scale),
        alpha = landedAlpha(stage, t),
        lift = 0f,
        seated = false,
      )
    }
    if (t >= CaseSwingEnd) {
      val raised = 1f - easeBoth(segment(t, CaseSwingEnd, CaseDropEnd))
      return CassetteFrame(geometry.casedPose(case.topLeft, case.scale, raised), 1f, lift = raised, seated = false)
    }
    val held = geometry.casedPose(geometry.aside, geometry.stageScale, raised = 1f)
    val swing = segment(t, SleevingStart, CaseSwingEnd)
    val eased = easeBoth(swing)
    return CassetteFrame(
      pose =
        CassettePose(
          center =
            Offset(
              x = mix(rest.center.x, held.center.x, Motion.EaseOut.transform(swing)),
              y = mix(rest.center.y, held.center.y, eased),
            ),
          scale = mix(rest.scale, held.scale, eased),
          rotation = mix(rest.rotation, held.rotation, eased),
        ),
      alpha = 1f,
      lift = 1f,
      seated = false,
    )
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
    if (reducedMotion || gathers || t >= RollingStart) return PictureFrame(window, 0f)
    val cell = geometry.cell
    val flown = Motion.EaseOut.transform(segment(t, FlightStart, FlightEnd))
    return if (cell != null) {
      PictureFrame(lerp(cell, window, flown), 1f)
    } else {
      val printed = geometry.windowAt(geometry.centred, geometry.stageScale)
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
    val window = geometry.windowAt(geometry.centred, geometry.stageScale)
    val landed = progress.coerceIn(0f, 1f)
    if (reducedMotion) return PictureFrame(window, 1f - landed)
    return PictureFrame(lerp(from, window, Motion.EaseOut.transform(landed)), 1f - landed)
  }

  /**
   * Gives the place of video [index] of [count] in the stack: fanned about the middle of the stage, each card turned
   * a little more than the one before.
   */
  fun stacked(
    index: Int,
    count: Int,
  ): CardFrame {
    val width = geometry.stageWidth * StackCardWidth
    val height = width / StackCardAspect
    val fromMiddle = index - (count - 1) / 2f
    val spread = minOf(StackSpread, StackMostSpread / (count - 1).coerceAtLeast(1))
    val turn = minOf(StackTurn, StackMostTurn / (count - 1).coerceAtLeast(1))
    return CardFrame(
      center = geometry.stageCenter + Offset(fromMiddle * spread * width, 0f),
      size = Size(width, height),
      rotation = fromMiddle * turn,
      alpha = 1f,
    )
  }

  /**
   * Flies video [index] from its [cell], in the overlay's pixels, to its place in the stack over
   * [TapingStage.Printing]. With no cell, or with reduced motion, it fades in there.
   */
  fun gathered(
    index: Int,
    count: Int,
    cell: Rect?,
    stage: TapingStage,
    progress: Float,
  ): CardFrame {
    val t = millis(stage, progress)
    val place = stacked(index, count)
    if (t >= RollingStart) return place
    val landed = Motion.EaseOut.transform(segment(t, FlightStart, RollingStart))
    if (cell == null || reducedMotion) return place.copy(alpha = segment(t, 0f, RollingStart))
    return CardFrame(
      center = lerp(cell.center, place.center, landed),
      size = Size(mix(cell.width, place.size.width, landed), mix(cell.height, place.size.height, landed)),
      rotation = place.rotation * landed,
      alpha = 1f,
    )
  }

  /**
   * Winds video [index] on: its card leaves the stack for the cassette's label, shrinks, and is gone at the end of
   * its beat.
   */
  fun dived(
    index: Int,
    count: Int,
    beat: Float,
  ): CardFrame {
    val place = stacked(index, count)
    val rest = geometry.restPose
    val into = rest.center - Offset(0f, geometry.cassetteHeight * rest.scale * DiveAboveCenter)
    val moved = easeBoth(beat.coerceIn(0f, 1f))
    val scale = mix(1f, DiveScale, moved)
    return CardFrame(
      center = lerp(place.center, into, moved),
      size = place.size * scale,
      rotation = place.rotation * (1f - moved),
      alpha = 1f - segment(beat, DiveFadeFrom, 1f),
    )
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
